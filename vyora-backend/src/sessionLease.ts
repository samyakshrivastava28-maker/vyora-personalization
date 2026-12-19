export const IDLE_SESSION_TIMEOUT_MS = 15 * 60 * 1000; // 15 minutes

export interface SessionLease {
  userId: string;
  lastActiveAt: number;
  expiresAt: number;
}

export class InMemorySessionLeaseStore {
  private readonly leases = new Map<string, SessionLease>();

  touch(userId: string, now = Date.now()): SessionLease {
    this.prune(now);
    const lease: SessionLease = {
      userId,
      lastActiveAt: now,
      expiresAt: now + IDLE_SESSION_TIMEOUT_MS,
    };
    this.leases.set(userId, lease);
    return lease;
  }

  activeCount(now = Date.now()): number {
    this.prune(now);
    return this.leases.size;
  }

  private prune(now: number): void {
    for (const [id, lease] of this.leases) {
      if (lease.expiresAt <= now) {
        this.leases.delete(id);
      }
    }
  }
}
