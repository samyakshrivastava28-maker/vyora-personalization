export interface RateLimitConfig {
  windowMs: number;
  maxRequests: number;
}

export class InMemoryRateLimiter {
  private readonly buckets = new Map<string, { start: number; count: number }>();

  check(key: string, config: RateLimitConfig, now = Date.now()): { allowed: boolean; retryAfterSec: number } {
    const entry = this.buckets.get(key);
    if (!entry || now - entry.start >= config.windowMs) {
      this.buckets.set(key, { start: now, count: 1 });
      if (this.buckets.size > 5000) {
        for (const [k, v] of this.buckets) {
          if (now - v.start >= config.windowMs) this.buckets.delete(k);
        }
      }
      return { allowed: true, retryAfterSec: 0 };
    }
    entry.count += 1;
    if (entry.count > config.maxRequests) {
      const remainingMs = Math.max(1000, config.windowMs - (now - entry.start));
      return { allowed: false, retryAfterSec: Math.ceil(remainingMs / 1000) };
    }
    return { allowed: true, retryAfterSec: 0 };
  }
}

export interface AuditEvent {
  id: string;
  timestamp: string;
  actorUid: string;
  action: string;
  target: string;
  idempotencyKey: string | null;
  outcome: 'success' | 'denied' | 'error';
  detail?: string;
}

export class InMemoryAuditLog {
  private readonly events: AuditEvent[] = [];

  record(event: Omit<AuditEvent, 'id' | 'timestamp'>): AuditEvent {
    const created: AuditEvent = {
      id: globalThis.crypto.randomUUID(),
      timestamp: new Date().toISOString(),
      ...event,
    };
    this.events.unshift(created);
    if (this.events.length > 500) {
      this.events.length = 500;
    }
    return created;
  }

  list(limit = 50): AuditEvent[] {
    return this.events.slice(0, Math.min(Math.max(1, limit), 200));
  }
}

export interface IdempotentResult {
  status: number;
  body: Record<string, unknown>;
  payloadHash?: string;
}

export class InMemoryIdempotencyStore {
  private readonly entries = new Map<string, { expiresAt: number; result: IdempotentResult }>();

  get(key: string, now = Date.now()): IdempotentResult | null {
    const entry = this.entries.get(key);
    if (!entry) return null;
    if (entry.expiresAt <= now) {
      this.entries.delete(key);
      return null;
    }
    return entry.result;
  }

  set(key: string, result: IdempotentResult, ttlMs = 15 * 60 * 1000, now = Date.now()): void {
    this.entries.set(key, { expiresAt: now + ttlMs, result });
    if (this.entries.size > 2000) {
      for (const [k, v] of this.entries) {
        if (v.expiresAt <= now) this.entries.delete(k);
      }
    }
  }
}
