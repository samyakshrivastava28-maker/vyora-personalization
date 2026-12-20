import { Hono } from 'hono';
import { cors } from 'hono/cors';
import { z } from 'zod';
import {
  type AuthEnv,
  isAuthorizedAdmin,
  type TokenVerifier,
  type VerifiedIdentity,
  verifyFirebaseIdToken,
} from './auth.js';
import {
  type MediaEnv,
  signCloudinaryUpload,
  signImageKitUpload,
} from './mediaSigning.js';
import {
  InMemoryAuditLog,
  InMemoryIdempotencyStore,
  InMemoryRateLimiter,
} from './security.js';
import {
  IDLE_SESSION_TIMEOUT_MS,
  InMemorySessionLeaseStore,
} from './sessionLease.js';

export interface VyoraEnv extends MediaEnv, AuthEnv {}

export interface AppDependencies {
  envProvider?: () => VyoraEnv;
  leaseStore?: InMemorySessionLeaseStore;
  rateLimiter?: InMemoryRateLimiter;
  auditLog?: InMemoryAuditLog;
  idempotencyStore?: InMemoryIdempotencyStore;
  tokenVerifier?: TokenVerifier;
}

const signRequestSchema = z.object({
  provider: z.enum(['cloudinary', 'imagekit']).default('cloudinary'),
  folder: z
    .string()
    .min(1)
    .max(64)
    .regex(/^[a-zA-Z0-9/_-]+$/)
    .default('vyora/community'),
  publicId: z
    .string()
    .min(1)
    .max(128)
    .regex(/^[a-zA-Z0-9/_-]+$/)
    .optional(),
});

const publishSchema = z.object({
  isPublished: z.boolean(),
  reason: z.string().min(1).max(300).optional(),
});

const suspendSchema = z.object({
  suspended: z.boolean(),
  reason: z.string().min(3).max(300),
});

const ALLOWED_CORS_ORIGINS = new Set([
  'https://vyora-admin-b0t.pages.dev',
  'https://vyora-web-2rh.pages.dev',
]);

function getClientIp(req: Request): string {
  return (
    req.headers.get('cf-connecting-ip')?.trim() ||
    req.headers.get('x-vyora-client-ip')?.trim() ||
    req.headers.get('x-forwarded-for')?.split(',')[0]?.trim() ||
    'unknown'
  );
}

function getNetworkPrefix(ip: string): string {
  const ipv4 = ip.match(/^(\d{1,3})\.(\d{1,3})\.(\d{1,3})\.\d{1,3}$/);
  if (ipv4) return `${ipv4[1]}.${ipv4[2]}.${ipv4[3]}.0/24`;
  if (ip.includes(':')) return ip.split(':').slice(0, 4).join(':') + '::/64';
  return ip;
}

function getDeviceId(req: Request): string {
  const raw = req.headers.get('x-vyora-device-id')?.trim() ?? '';
  return /^[a-zA-Z0-9_-]{8,64}$/.test(raw) ? raw : 'unknown-device';
}

export function createVyoraApp(
  envOrDeps: (() => VyoraEnv) | AppDependencies = () => process.env as VyoraEnv,
  legacyLeaseStore?: InMemorySessionLeaseStore,
) {
  const deps: AppDependencies =
    typeof envOrDeps === 'function'
      ? { envProvider: envOrDeps, leaseStore: legacyLeaseStore }
      : envOrDeps;

  const envProvider = deps.envProvider ?? (() => process.env as VyoraEnv);
  const leaseStore = deps.leaseStore ?? new InMemorySessionLeaseStore();
  const rateLimiter = deps.rateLimiter ?? new InMemoryRateLimiter();
  const auditLog = deps.auditLog ?? new InMemoryAuditLog();
  const idempotencyStore = deps.idempotencyStore ?? new InMemoryIdempotencyStore();
  const tokenVerifier = deps.tokenVerifier ?? verifyFirebaseIdToken;

  const app = new Hono<{ Variables: { adminIdentity: VerifiedIdentity } }>();

  // Allow only VYORA's deployed browser origins; preflight runs before rate limiting
  app.use(
    '*',
    cors({
      origin: (origin) => (ALLOWED_CORS_ORIGINS.has(origin) ? origin : ''),
      allowMethods: ['GET', 'HEAD', 'POST', 'OPTIONS'],
      allowHeaders: ['Content-Type', 'Authorization', 'Idempotency-Key', 'X-Request-Id', 'X-VYORA-Device-Id'],
      exposeHeaders: ['X-Request-Id', 'Retry-After', 'X-VYORA-Upstream', 'X-VYORA-Attempts'],
      maxAge: 86400,
      credentials: false,
    }),
  );

  // Global security headers + IP, network-prefix, and device rate limiting
  app.use('*', async (c, next) => {
    if (c.req.method === 'OPTIONS') {
      return next();
    }
    const ip = getClientIp(c.req.raw);
    const network = getNetworkPrefix(ip);
    const deviceId = getDeviceId(c.req.raw);
    const isSensitive =
      c.req.path.startsWith('/v1/admin/') ||
      c.req.path === '/v1/media/sign' ||
      c.req.path === '/v1/session/heartbeat';
    const tier = isSensitive ? 'sensitive' : 'public';
    const checks = [
      rateLimiter.check(`${tier}:ip:${ip}`, {
        windowMs: 60_000,
        maxRequests: isSensitive ? 20 : 60,
      }),
      rateLimiter.check(`${tier}:net:${network}`, {
        windowMs: 60_000,
        maxRequests: isSensitive ? 40 : 120,
      }),
      rateLimiter.check(`${tier}:dev:${deviceId}`, {
        windowMs: 60_000,
        maxRequests: isSensitive ? 20 : 60,
      }),
    ];
    const blocked = checks.find((r) => !r.allowed);
    if (blocked) {
      c.header('Retry-After', String(blocked.retryAfterSec));
      return c.json({ error: 'Too many requests' }, 429);
    }
    await next();
    c.header('X-Content-Type-Options', 'nosniff');
    c.header('X-Frame-Options', 'DENY');
    c.header('Referrer-Policy', 'no-referrer');
  });

  async function requireAdmin(c: { req: { header: (n: string) => string | undefined; path: string; raw: Request }; json: (b: unknown, s?: number) => Response; header: (k: string, v: string) => void; set: (k: 'adminIdentity', v: VerifiedIdentity) => void }) {
    const ip = getClientIp(c.req.raw);
    const deviceId = getDeviceId(c.req.raw);
    const authHeader = c.req.header('authorization') ?? '';
    const match = authHeader.match(/^Bearer\s+(.+)$/i);
    if (!match) {
      return c.json({ error: 'Authentication required.' }, 401);
    }
    const env = envProvider();
    let identity: VerifiedIdentity;
    try {
      identity = await tokenVerifier(match[1], env.FIREBASE_PROJECT_ID);
    } catch {
      const fail = rateLimiter.check(`denied:ip:${ip}:dev:${deviceId}`, {
        windowMs: 15 * 60_000,
        maxRequests: 5,
      });
      if (!fail.allowed) {
        c.header('Retry-After', String(fail.retryAfterSec));
        return c.json({ error: 'Too many failed attempts. Try again later.' }, 429);
      }
      return c.json({ error: 'Invalid or expired session.' }, 401);
    }
    if (!isAuthorizedAdmin(identity, env)) {
      const fail = rateLimiter.check(`denied:ip:${ip}:dev:${deviceId}`, {
        windowMs: 15 * 60_000,
        maxRequests: 5,
      });
      auditLog.record({
        actorUid: identity.uid,
        action: 'admin.access',
        target: c.req.path,
        idempotencyKey: null,
        outcome: 'denied',
      });
      if (!fail.allowed) {
        c.header('Retry-After', String(fail.retryAfterSec));
        return c.json({ error: 'Too many unauthorized attempts. Access temporarily blocked.' }, 429);
      }
      // Generic denial — never reveal allowlisted email addresses
      return c.json({ error: 'Access denied.' }, 403);
    }
    c.set('adminIdentity', identity);
    return null;
  }

  app.get('/health', (c) => {
    return c.json({
      status: 'ok',
      service: 'vyora-backend',
      activeSessions: leaseStore.activeCount(),
      idleTimeoutMinutes: IDLE_SESSION_TIMEOUT_MS / 60000,
    });
  });

  app.get('/health/live', (c) => {
    return c.json({ status: 'live', service: 'vyora-backend' });
  });

  app.get('/health/ready', (c) => {
    const env = envProvider();
    const hasAuthConfig = Boolean(env.FIREBASE_PROJECT_ID);
    const hasAllowlist = Boolean(env.ADMIN_EMAILS);
    const ready = hasAuthConfig && hasAllowlist;
    return c.json(
      {
        status: ready ? 'ready' : 'degraded',
        service: 'vyora-backend',
        checks: {
          authConfigured: hasAuthConfig,
          allowlistConfigured: hasAllowlist,
        },
      },
      ready ? 200 : 503,
    );
  });

  async function hashPayload(value: unknown): Promise<string> {
    const data = new TextEncoder().encode(JSON.stringify(value));
    const digest = await globalThis.crypto.subtle.digest('SHA-256', data);
    return Array.from(new Uint8Array(digest))
      .map((b) => b.toString(16).padStart(2, '0'))
      .join('');
  }

  app.post('/v1/session/heartbeat', async (c) => {
    const denied = await requireAdmin(c as never);
    if (denied) return denied;
    const admin = c.get('adminIdentity');
    const lease = leaseStore.touch(admin.uid);
    return c.json({
      status: 'active',
      expiresAt: new Date(lease.expiresAt).toISOString(),
      idleTimeoutMinutes: IDLE_SESSION_TIMEOUT_MS / 60000,
    });
  });

  app.post('/v1/media/sign', async (c) => {
    const denied = await requireAdmin(c as never);
    if (denied) return denied;

    const body = await c.req.json().catch(() => null);
    const parsed = signRequestSchema.safeParse(body);
    if (!parsed.success) {
      return c.json({ error: 'Invalid media sign request', issues: parsed.error.issues }, 400);
    }
    const env = envProvider();
    try {
      const signed =
        parsed.data.provider === 'imagekit'
          ? await signImageKitUpload(env)
          : await signCloudinaryUpload(env, {
              folder: parsed.data.folder,
              publicId: parsed.data.publicId,
            });
      const admin = c.get('adminIdentity');
      auditLog.record({
        actorUid: admin.uid,
        action: `media.sign.${parsed.data.provider}`,
        target: parsed.data.folder,
        idempotencyKey: c.req.header('idempotency-key') ?? null,
        outcome: 'success',
      });
      return c.json(signed);
    } catch (err) {
      return c.json(
        { error: err instanceof Error ? err.message : 'Media signing unavailable' },
        503,
      );
    }
  });

  app.get('/v1/admin/overview', async (c) => {
    const denied = await requireAdmin(c as never);
    if (denied) return denied;
    return c.json({
      status: 'ok',
      activeSessions: leaseStore.activeCount(),
      recentAuditCount: auditLog.list(100).length,
      providers: {
        cloudinaryConfigured: Boolean(envProvider().CLOUDINARY_CLOUD_NAME && envProvider().CLOUDINARY_API_SECRET),
        imagekitConfigured: Boolean(envProvider().IMAGEKIT_ID && envProvider().IMAGEKIT_PRIVATE_KEY),
      },
    });
  });

  app.get('/v1/admin/audit', async (c) => {
    const denied = await requireAdmin(c as never);
    if (denied) return denied;
    return c.json({ events: auditLog.list(50) });
  });

  app.post('/v1/admin/wallpapers/:id/publish', async (c) => {
    const denied = await requireAdmin(c as never);
    if (denied) return denied;
    const idemKey = c.req.header('idempotency-key')?.trim();
    if (!idemKey) {
      return c.json({ error: 'Idempotency-Key header is required.' }, 400);
    }
    const body = await c.req.json().catch(() => null);
    const parsed = publishSchema.safeParse(body);
    if (!parsed.success) {
      return c.json({ error: 'Invalid publish payload', issues: parsed.error.issues }, 400);
    }
    const admin = c.get('adminIdentity');
    const scopedKey = `${admin.uid}:${c.req.method}:${c.req.path}:${idemKey}`;
    const payloadHash = await hashPayload(parsed.data);
    const existing = idempotencyStore.get(scopedKey);
    if (existing) {
      if (existing.payloadHash && existing.payloadHash !== payloadHash) {
        return c.json({ error: 'Idempotency-Key reused with a different payload.' }, 409);
      }
      return c.json({ ...existing.body, replayed: true }, existing.status as 200);
    }

    const wallpaperId = c.req.param('id');
    auditLog.record({
      actorUid: admin.uid,
      action: parsed.data.isPublished ? 'wallpaper.publish' : 'wallpaper.unpublish',
      target: wallpaperId,
      idempotencyKey: idemKey,
      outcome: 'success',
      detail: parsed.data.reason,
    });
    const result = {
      status: 200,
      payloadHash,
      body: { id: wallpaperId, isPublished: parsed.data.isPublished, updatedBy: admin.uid },
    };
    idempotencyStore.set(scopedKey, result);
    return c.json(result.body, 200);
  });

  app.post('/v1/admin/users/:uid/suspend', async (c) => {
    const denied = await requireAdmin(c as never);
    if (denied) return denied;
    const idemKey = c.req.header('idempotency-key')?.trim();
    if (!idemKey) {
      return c.json({ error: 'Idempotency-Key header is required.' }, 400);
    }
    const body = await c.req.json().catch(() => null);
    const parsed = suspendSchema.safeParse(body);
    if (!parsed.success) {
      return c.json({ error: 'Invalid suspend payload', issues: parsed.error.issues }, 400);
    }
    const admin = c.get('adminIdentity');
    const scopedKey = `${admin.uid}:${c.req.method}:${c.req.path}:${idemKey}`;
    const payloadHash = await hashPayload(parsed.data);
    const existing = idempotencyStore.get(scopedKey);
    if (existing) {
      if (existing.payloadHash && existing.payloadHash !== payloadHash) {
        return c.json({ error: 'Idempotency-Key reused with a different payload.' }, 409);
      }
      return c.json({ ...existing.body, replayed: true }, existing.status as 200);
    }
    const targetUid = c.req.param('uid');
    auditLog.record({
      actorUid: admin.uid,
      action: parsed.data.suspended ? 'user.suspend' : 'user.unsuspend',
      target: targetUid,
      idempotencyKey: idemKey,
      outcome: 'success',
      detail: parsed.data.reason,
    });
    const result = {
      status: 200,
      payloadHash,
      body: { uid: targetUid, suspended: parsed.data.suspended },
    };
    idempotencyStore.set(scopedKey, result);
    return c.json(result.body, 200);
  });

  app.get('/v1/catalog/wallpapers', (c) => {
    return c.json({
      items: [],
      source: 'firestore-pending-binding',
      message: 'Connect verified Firebase Admin / REST binding to serve published catalog items.',
    });
  });

  return app;
}
