import { describe, expect, it } from 'vitest';
import { createVyoraApp, type VyoraEnv } from '../src/app.js';
import type { TokenVerifier } from '../src/auth.js';
import { InMemoryRateLimiter } from '../src/security.js';
import { IDLE_SESSION_TIMEOUT_MS, InMemorySessionLeaseStore } from '../src/sessionLease.js';
import { handleGatewayFetch } from '../src/worker.js';

const TEST_ENV: VyoraEnv = {
  FIREBASE_PROJECT_ID: 'test-project',
  ADMIN_EMAILS: 'owner1@example.com,owner2@example.com',
  CLOUDINARY_CLOUD_NAME: 'demo-cloud',
  CLOUDINARY_API_KEY: '123456',
  CLOUDINARY_API_SECRET: 'test-cloudinary-secret',
  IMAGEKIT_ID: 'demo-ik',
  IMAGEKIT_PUBLIC_KEY: 'public_test',
  IMAGEKIT_PRIVATE_KEY: 'private_test',
};

const fakeVerifier: TokenVerifier = async (token) => {
  if (token === 'admin-verified') {
    return { uid: 'u-admin', email: 'owner1@example.com', emailVerified: true, adminClaim: false };
  }
  if (token === 'admin-unverified') {
    return { uid: 'u-admin2', email: 'owner2@example.com', emailVerified: false, adminClaim: false };
  }
  if (token === 'normal-user') {
    return { uid: 'u-user', email: 'stranger@example.com', emailVerified: true, adminClaim: false };
  }
  throw new Error('Invalid token');
};

describe('vyora-backend portable API + security', () => {
  it('returns lightweight health status with 15-minute idle timeout', async () => {
    const app = createVyoraApp({ envProvider: () => TEST_ENV, tokenVerifier: fakeVerifier });
    const res = await app.request('/health');
    expect(res.status).toBe(200);
    const json = (await res.json()) as { status: string; idleTimeoutMinutes: number };
    expect(json.status).toBe('ok');
    expect(json.idleTimeoutMinutes).toBe(15);
  });

  it('tracks 15-minute per-user session leases and expires inactive users', () => {
    const store = new InMemorySessionLeaseStore();
    store.touch('u1', 1000);
    expect(store.activeCount(1000 + 60_000)).toBe(1);
    expect(store.activeCount(1000 + IDLE_SESSION_TIMEOUT_MS + 1)).toBe(0);
  });

  it('blocks unauthenticated, unverified, and non-admin requests without leaking emails', async () => {
    const app = createVyoraApp({ envProvider: () => TEST_ENV, tokenVerifier: fakeVerifier });

    const r1 = await app.request('/v1/admin/overview');
    expect(r1.status).toBe(401);

    const r2 = await app.request('/v1/admin/overview', {
      headers: { Authorization: 'Bearer normal-user' },
    });
    expect(r2.status).toBe(403);
    const body2 = await r2.text();
    expect(body2).toContain('Access denied.');
    expect(body2).not.toContain('owner1@example.com');

    const r3 = await app.request('/v1/admin/overview', {
      headers: { Authorization: 'Bearer admin-unverified' },
    });
    expect(r3.status).toBe(403);
  });

  it('allows allowlisted verified admin to sign Cloudinary & ImageKit uploads', async () => {
    const app = createVyoraApp({ envProvider: () => TEST_ENV, tokenVerifier: fakeVerifier });

    const rCloud = await app.request('/v1/media/sign', {
      method: 'POST',
      headers: {
        Authorization: 'Bearer admin-verified',
        'Content-Type': 'application/json',
      },
      body: JSON.stringify({ provider: 'cloudinary', folder: 'vyora/test' }),
    });
    expect(rCloud.status).toBe(200);
    const cloudJson = (await rCloud.json()) as Record<string, unknown>;
    expect(cloudJson.provider).toBe('cloudinary');
    expect(cloudJson.signature).toMatch(/^[a-f0-9]{40}$/);
    expect(JSON.stringify(cloudJson)).not.toContain('test-cloudinary-secret');

    const rIk = await app.request('/v1/media/sign', {
      method: 'POST',
      headers: {
        Authorization: 'Bearer admin-verified',
        'Content-Type': 'application/json',
      },
      body: JSON.stringify({ provider: 'imagekit' }),
    });
    expect(rIk.status).toBe(200);
    const ikJson = (await rIk.json()) as Record<string, unknown>;
    expect(ikJson.provider).toBe('imagekit');
    expect(JSON.stringify(ikJson)).not.toContain('private_test');
  });

  it('enforces Idempotency-Key and records audit events on publish', async () => {
    const app = createVyoraApp({ envProvider: () => TEST_ENV, tokenVerifier: fakeVerifier });

    const missingKey = await app.request('/v1/admin/wallpapers/wp-1/publish', {
      method: 'POST',
      headers: {
        Authorization: 'Bearer admin-verified',
        'Content-Type': 'application/json',
      },
      body: JSON.stringify({ isPublished: true }),
    });
    expect(missingKey.status).toBe(400);

    const first = await app.request('/v1/admin/wallpapers/wp-1/publish', {
      method: 'POST',
      headers: {
        Authorization: 'Bearer admin-verified',
        'Content-Type': 'application/json',
        'Idempotency-Key': 'idem-123',
      },
      body: JSON.stringify({ isPublished: true, reason: 'Approved' }),
    });
    expect(first.status).toBe(200);

    const replay = await app.request('/v1/admin/wallpapers/wp-1/publish', {
      method: 'POST',
      headers: {
        Authorization: 'Bearer admin-verified',
        'Content-Type': 'application/json',
        'Idempotency-Key': 'idem-123',
      },
      body: JSON.stringify({ isPublished: true, reason: 'Approved' }),
    });
    const replayJson = (await replay.json()) as { replayed?: boolean };
    expect(replayJson.replayed).toBe(true);

    const auditRes = await app.request('/v1/admin/audit', {
      headers: { Authorization: 'Bearer admin-verified' },
    });
    const auditJson = (await auditRes.json()) as { events: Array<{ action: string }> };
    expect(auditJson.events[0]?.action).toBe('wallpaper.publish');
  });

  it('enforces rate limiting with 429 and Retry-After', () => {
    const limiter = new InMemoryRateLimiter();
    for (let i = 0; i < 20; i++) {
      expect(limiter.check('sensitive:1.2.3.4', { windowMs: 60_000, maxRequests: 20 }, 1000).allowed).toBe(true);
    }
    const blocked = limiter.check('sensitive:1.2.3.4', { windowMs: 60_000, maxRequests: 20 }, 1000);
    expect(blocked.allowed).toBe(false);
    expect(blocked.retryAfterSec).toBeGreaterThan(0);
  });

  it('fails closed (503) when media secrets are missing', async () => {
    const app = createVyoraApp({
      envProvider: () => ({ ADMIN_EMAILS: 'owner1@example.com' }),
      tokenVerifier: fakeVerifier,
    });
    const res = await app.request('/v1/media/sign', {
      method: 'POST',
      headers: {
        Authorization: 'Bearer admin-verified',
        'Content-Type': 'application/json',
      },
      body: JSON.stringify({ provider: 'cloudinary' }),
    });
    expect(res.status).toBe(503);
  });

  it('exposes /health/live and /health/ready without leaking secrets', async () => {
    const app = createVyoraApp({ envProvider: () => TEST_ENV });
    const live = await app.request('/health/live');
    expect(live.status).toBe(200);
    expect(await live.json()).toEqual({ status: 'live', service: 'vyora-backend' });

    const ready = await app.request('/health/ready');
    expect(ready.status).toBe(200);
    const body = await ready.json();
    expect(body.status).toBe('ready');
    expect(JSON.stringify(body)).not.toContain('owner1@example.com');
  });

  it('fails over GET requests from unhealthy primary to secondary origin', async () => {
    const calls: string[] = [];
    const mockFetch: typeof fetch = async (input) => {
      const url = String(input);
      calls.push(url);
      if (url.startsWith('https://primary.example')) {
        return new Response('bad gateway', { status: 502 });
      }
      return new Response(JSON.stringify({ ok: true }), {
        status: 200,
        headers: { 'content-type': 'application/json' },
      });
    };

    const res = await handleGatewayFetch(
      new Request('https://gw.example/health/live'),
      {
        UPSTREAM_PRIMARY_URL: 'https://primary.example',
        UPSTREAM_SECONDARY_URL: 'https://secondary.example',
      },
      mockFetch,
    );
    expect(res.status).toBe(200);
    expect(res.headers.get('x-vyora-upstream')).toBe('secondary');
    expect(res.headers.get('x-vyora-attempts')).toBe('2');
    expect(calls).toHaveLength(2);
  });

  it('never replays non-idempotent POST requests after upstream failure', async () => {
    const calls: string[] = [];
    const mockFetch: typeof fetch = async (input) => {
      calls.push(String(input));
      throw new Error('connection reset');
    };

    const res = await handleGatewayFetch(
      new Request('https://gw.example/v1/admin/wallpapers/w1/publish', {
        method: 'POST',
        headers: { 'content-type': 'application/json' },
        body: JSON.stringify({ isPublished: true }),
      }),
      {
        UPSTREAM_PRIMARY_URL: 'https://primary.example',
        UPSTREAM_SECONDARY_URL: 'https://secondary.example',
      },
      mockFetch,
    );
    expect(res.status).toBe(502);
    expect(res.headers.get('x-vyora-upstream')).toBe('primary');
    expect(res.headers.get('x-vyora-attempts')).toBe('1');
    expect(calls).toHaveLength(1);
  });

  it('allows CORS preflight from VYORA Pages origins and blocks unknown origins', async () => {
    const app = createVyoraApp({ envProvider: () => TEST_ENV });

    const allowed = await app.request('/v1/admin/overview', {
      method: 'OPTIONS',
      headers: {
        Origin: 'https://vyora-admin-b0t.pages.dev',
        'Access-Control-Request-Method': 'GET',
        'Access-Control-Request-Headers': 'Authorization, Idempotency-Key',
      },
    });
    expect(allowed.status).toBe(204);
    expect(allowed.headers.get('access-control-allow-origin')).toBe(
      'https://vyora-admin-b0t.pages.dev',
    );

    const blocked = await app.request('/v1/admin/overview', {
      method: 'OPTIONS',
      headers: {
        Origin: 'https://evil.example',
        'Access-Control-Request-Method': 'GET',
      },
    });
    expect(blocked.headers.get('access-control-allow-origin')).toBeFalsy();
  });

  it('requires verified admin auth on POST /v1/session/heartbeat', async () => {
    const app = createVyoraApp({ envProvider: () => TEST_ENV, tokenVerifier: fakeVerifier });

    const unauth = await app.request('/v1/session/heartbeat', {
      method: 'POST',
      headers: { 'Content-Type': 'application/json' },
      body: JSON.stringify({ userId: 'spoofed-user' }),
    });
    expect(unauth.status).toBe(401);

    const auth = await app.request('/v1/session/heartbeat', {
      method: 'POST',
      headers: {
        Authorization: 'Bearer admin-verified',
        'Content-Type': 'application/json',
      },
    });
    expect(auth.status).toBe(200);
    const body = await auth.json();
    expect(body.status).toBe('active');
  });

  it('rejects Idempotency-Key reused with a different payload (409)', async () => {
    const app = createVyoraApp({ envProvider: () => TEST_ENV, tokenVerifier: fakeVerifier });

    const first = await app.request('/v1/admin/wallpapers/wp-9/publish', {
      method: 'POST',
      headers: {
        Authorization: 'Bearer admin-verified',
        'Content-Type': 'application/json',
        'Idempotency-Key': 'conflict-key-1',
      },
      body: JSON.stringify({ isPublished: true }),
    });
    expect(first.status).toBe(200);

    const mismatch = await app.request('/v1/admin/wallpapers/wp-9/publish', {
      method: 'POST',
      headers: {
        Authorization: 'Bearer admin-verified',
        'Content-Type': 'application/json',
        'Idempotency-Key': 'conflict-key-1',
      },
      body: JSON.stringify({ isPublished: false }),
    });
    expect(mismatch.status).toBe(409);
  });

  it('blocks repeated unauthorized attempts with 429 lockout per IP and device', async () => {
    const app = createVyoraApp({ envProvider: () => TEST_ENV, tokenVerifier: fakeVerifier });
    const headers = {
      Authorization: 'Bearer normal-user',
      'X-Forwarded-For': '203.0.113.42',
      'X-VYORA-Device-Id': 'dev_test_lockout_1',
    };

    for (let i = 0; i < 5; i++) {
      const denied = await app.request('/v1/admin/overview', { headers });
      expect(denied.status).toBe(403);
    }
    const locked = await app.request('/v1/admin/overview', { headers });
    expect(locked.status).toBe(429);
    expect(Number(locked.headers.get('retry-after'))).toBeGreaterThan(0);
  });
});
