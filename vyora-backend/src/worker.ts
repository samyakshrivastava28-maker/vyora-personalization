import { createVyoraApp, type VyoraEnv } from './app.js';
import {
  InMemoryAuditLog,
  InMemoryIdempotencyStore,
  InMemoryRateLimiter,
} from './security.js';
import { InMemorySessionLeaseStore } from './sessionLease.js';

export interface GatewayEnv extends VyoraEnv {
  /** Primary Node origin (e.g. Render free service URL). */
  UPSTREAM_PRIMARY_URL?: string;
  /** Passive fallback origin (e.g. Netlify Functions URL). */
  UPSTREAM_SECONDARY_URL?: string;
  /** Optional qualified tertiary origin (e.g. Enzonic Node host URL). */
  UPSTREAM_TERTIARY_URL?: string;
  /** Per-attempt upstream timeout in ms (defaults to 8000). */
  UPSTREAM_TIMEOUT_MS?: string;
}

interface UpstreamTarget {
  name: 'primary' | 'secondary' | 'tertiary';
  baseUrl: string;
}

const HOP_BY_HOP_HEADERS = new Set([
  'connection',
  'keep-alive',
  'proxy-authenticate',
  'proxy-authorization',
  'te',
  'trailer',
  'transfer-encoding',
  'upgrade',
  'host',
  'x-forwarded-for',
  'x-forwarded-host',
  'x-forwarded-proto',
  'x-real-ip',
]);

// Isolate-scoped fallback cache only (never authoritative across multiple Worker isolates).
const leaseStore = new InMemorySessionLeaseStore();
const rateLimiter = new InMemoryRateLimiter();
const auditLog = new InMemoryAuditLog();
const idempotencyStore = new InMemoryIdempotencyStore();

function resolveUpstreams(env: GatewayEnv): UpstreamTarget[] {
  const targets: UpstreamTarget[] = [];
  const pushIfValid = (name: UpstreamTarget['name'], raw?: string) => {
    const trimmed = raw?.trim().replace(/\/+$/, '');
    if (trimmed && /^https?:\/\//i.test(trimmed)) {
      targets.push({ name, baseUrl: trimmed });
    }
  };
  pushIfValid('primary', env.UPSTREAM_PRIMARY_URL);
  pushIfValid('secondary', env.UPSTREAM_SECONDARY_URL);
  pushIfValid('tertiary', env.UPSTREAM_TERTIARY_URL);
  return targets;
}

function buildForwardedHeaders(request: Request, requestId: string): Headers {
  const headers = new Headers();
  request.headers.forEach((value, key) => {
    if (!HOP_BY_HOP_HEADERS.has(key.toLowerCase())) {
      headers.set(key, value);
    }
  });
  const cfIp = request.headers.get('cf-connecting-ip')?.trim();
  if (cfIp) {
    headers.set('x-vyora-client-ip', cfIp);
  }
  const url = new URL(request.url);
  headers.set('x-forwarded-proto', url.protocol.replace(':', ''));
  headers.set('x-request-id', requestId);
  return headers;
}

const ALLOWED_CORS_ORIGINS = new Set([
  'https://vyora-admin-b0t.pages.dev',
  'https://vyora-web-2rh.pages.dev',
]);

function withGatewayHeaders(
  response: Response,
  upstreamName: string,
  requestId: string,
  attempts: number,
  origin?: string | null,
): Response {
  const headers = new Headers(response.headers);
  headers.set('x-vyora-gateway', 'cloudflare-workers');
  headers.set('x-vyora-upstream', upstreamName);
  headers.set('x-vyora-attempts', String(attempts));
  headers.set('x-request-id', requestId);
  headers.set('x-content-type-options', 'nosniff');
  if (origin && ALLOWED_CORS_ORIGINS.has(origin)) {
    headers.set('access-control-allow-origin', origin);
    headers.set('vary', 'Origin');
  }
  return new Response(response.body, {
    status: response.status,
    statusText: response.statusText,
    headers,
  });
}

function isRetryableStatus(status: number): boolean {
  return status === 502 || status === 503 || status === 504;
}

export async function handleGatewayFetch(
  request: Request,
  env: GatewayEnv,
  fetchImpl: typeof fetch = fetch,
): Promise<Response> {
  const requestId = request.headers.get('x-request-id')?.trim() || crypto.randomUUID();
  const origin = request.headers.get('origin');
  const upstreams = resolveUpstreams(env);

  // If no upstream origins are configured yet, serve locally via the Hono Worker adapter.
  if (upstreams.length === 0) {
    const app = createVyoraApp({
      envProvider: () => env,
      leaseStore,
      rateLimiter,
      auditLog,
      idempotencyStore,
    });
    const localRes = await app.fetch(request);
    return withGatewayHeaders(localRes, 'local', requestId, 1, origin);
  }

  const incomingUrl = new URL(request.url);
  const method = request.method.toUpperCase();
  const isSafeToRetry = method === 'GET' || method === 'HEAD';
  const maxAttempts = isSafeToRetry ? Math.min(2, upstreams.length) : 1;
  const timeoutMs = Math.max(500, Number(env.UPSTREAM_TIMEOUT_MS) || 8_000);
  const headers = buildForwardedHeaders(request, requestId);

  let lastErrorStatus = 502;
  let lastErrorDetail = 'Upstream unavailable';

  for (let i = 0; i < maxAttempts; i++) {
    const target = upstreams[i];
    const targetUrl = `${target.baseUrl}${incomingUrl.pathname}${incomingUrl.search}`;
    const controller = new AbortController();
    const timer = setTimeout(() => controller.abort(), timeoutMs);

    try {
      const upstreamRes = await fetchImpl(targetUrl, {
        method,
        headers,
        body: isSafeToRetry ? undefined : request.body,
        signal: controller.signal,
        redirect: 'manual',
      });
      clearTimeout(timer);

      if (isSafeToRetry && isRetryableStatus(upstreamRes.status) && i + 1 < maxAttempts) {
        void upstreamRes.body?.cancel();
        lastErrorStatus = upstreamRes.status;
        lastErrorDetail = `Upstream ${target.name} returned ${upstreamRes.status}`;
        continue;
      }

      return withGatewayHeaders(upstreamRes, target.name, requestId, i + 1, origin);
    } catch (err) {
      clearTimeout(timer);
      const isTimeout = err instanceof Error && err.name === 'AbortError';
      lastErrorStatus = isTimeout ? 504 : 502;
      lastErrorDetail = isTimeout
        ? `Upstream ${target.name} timed out`
        : `Upstream ${target.name} unreachable`;

      // Never automatically retry non-idempotent writes after an uncertain failure.
      if (!isSafeToRetry || i + 1 >= maxAttempts) {
        return withGatewayHeaders(
          new Response(
            JSON.stringify({
              error: lastErrorDetail,
              retryable: isSafeToRetry,
            }),
            {
              status: lastErrorStatus,
              headers: { 'content-type': 'application/json' },
            },
          ),
          target.name,
          requestId,
          i + 1,
          origin,
        );
      }
    }
  }

  return withGatewayHeaders(
    new Response(JSON.stringify({ error: lastErrorDetail }), {
      status: lastErrorStatus,
      headers: { 'content-type': 'application/json' },
    }),
    'none',
    requestId,
    maxAttempts,
    origin,
  );
}

export default {
  fetch(request: Request, env: GatewayEnv) {
    return handleGatewayFetch(request, env);
  },
};
