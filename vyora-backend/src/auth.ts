export interface VerifiedIdentity {
  uid: string;
  email: string;
  emailVerified: boolean;
  adminClaim: boolean;
}

export type TokenVerifier = (token: string, projectId?: string) => Promise<VerifiedIdentity>;

export interface AuthEnv {
  FIREBASE_PROJECT_ID?: string;
  /** Comma-separated server-side allowlist. Never hardcode admin emails in source code. */
  ADMIN_EMAILS?: string;
}

function parseAllowlist(raw?: string): Set<string> {
  if (!raw) return new Set();
  return new Set(
    raw
      .split(',')
      .map((e) => e.trim().toLowerCase())
      .filter(Boolean),
  );
}

export function isAuthorizedAdmin(identity: VerifiedIdentity, env: AuthEnv): boolean {
  if (!identity.emailVerified) return false;
  if (identity.adminClaim) return true;
  const allowlist = parseAllowlist(env.ADMIN_EMAILS);
  if (allowlist.size === 0) return false;
  return allowlist.has(identity.email.trim().toLowerCase());
}

let jwkCache: { keys: JsonWebKey[]; expiresAt: number } | null = null;

async function getFirebaseJwks(): Promise<JsonWebKey[]> {
  const now = Date.now();
  if (jwkCache && jwkCache.expiresAt > now) {
    return jwkCache.keys;
  }
  const jwkResp = await fetch(
    'https://www.googleapis.com/service_accounts/v1/jwk/securetoken@system.gserviceaccount.com',
  );
  if (!jwkResp.ok) {
    throw new Error('Unable to fetch signing keys');
  }
  const cacheControl = jwkResp.headers.get('cache-control') ?? '';
  const maxAgeMatch = cacheControl.match(/max-age=(\d+)/i);
  const ttlSec = maxAgeMatch ? Math.min(3600, Math.max(60, Number(maxAgeMatch[1]))) : 300;
  const { keys } = (await jwkResp.json()) as { keys: JsonWebKey[] };
  jwkCache = { keys, expiresAt: now + ttlSec * 1000 };
  return keys;
}

/**
 * Verifies Firebase Auth ID Token format & claims via Web Crypto / Google JWK endpoint.
 * Note: For strict offline unit tests, inject a deterministic [TokenVerifier].
 */
export const verifyFirebaseIdToken: TokenVerifier = async (token, projectId) => {
  const parts = token.split('.');
  if (parts.length !== 3) {
    throw new Error('Malformed token');
  }
  const decodeJson = (segment: string) => {
    const padded = segment.replace(/-/g, '+').replace(/_/g, '/').padEnd(Math.ceil(segment.length / 4) * 4, '=');
    return JSON.parse(atob(padded)) as Record<string, unknown>;
  };

  const header = decodeJson(parts[0]);
  const payload = decodeJson(parts[1]);
  const kid = typeof header.kid === 'string' ? header.kid : '';
  if (!kid || header.alg !== 'RS256') {
    throw new Error('Unsupported token header');
  }

  const nowSec = Math.floor(Date.now() / 1000);
  if (typeof payload.exp !== 'number' || payload.exp <= nowSec) {
    throw new Error('Token expired');
  }
  if (projectId) {
    if (payload.aud !== projectId || payload.iss !== `https://securetoken.google.com/${projectId}`) {
      throw new Error('Invalid token audience/issuer');
    }
  }

  // Verify RS256 signature using cached Google public Firebase JWKs
  const keys = await getFirebaseJwks();
  const jwk = keys.find((k) => (k as { kid?: string }).kid === kid);
  if (!jwk) {
    throw new Error('Unknown signing key');
  }

  const cryptoKey = await globalThis.crypto.subtle.importKey(
    'jwk',
    jwk,
    { name: 'RSASSA-PKCS1-v1_5', hash: 'SHA-256' },
    false,
    ['verify'],
  );
  const sigB64 = parts[2].replace(/-/g, '+').replace(/_/g, '/').padEnd(Math.ceil(parts[2].length / 4) * 4, '=');
  const sigBytes = Uint8Array.from(atob(sigB64), (c) => c.charCodeAt(0));
  const dataBytes = new TextEncoder().encode(`${parts[0]}.${parts[1]}`);
  const ok = await globalThis.crypto.subtle.verify('RSASSA-PKCS1-v1_5', cryptoKey, sigBytes, dataBytes);
  if (!ok) {
    throw new Error('Invalid token signature');
  }

  const uid = typeof payload.user_id === 'string' ? payload.user_id : typeof payload.sub === 'string' ? payload.sub : '';
  const email = typeof payload.email === 'string' ? payload.email : '';
  if (!uid || !email) {
    throw new Error('Missing identity claims');
  }

  return {
    uid,
    email,
    emailVerified: payload.email_verified === true,
    adminClaim: payload.admin === true,
  };
};
