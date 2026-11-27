// Offline tolerance: remember the last good answer for the views people open most (Today, Timeline) and keep
// "mark step done" taps made while offline, to be sent when the connection is back.
// Everything here is tied to the signed-in token, so one person's data is never shown to another.

const CACHE_PREFIX = "dayops.cache:";
const OUTBOX_KEY = "dayops.outbox";

export interface CachedValue<T> {
  at: number;
  data: T;
}

export interface QueuedStep {
  taskId: string;
  stepId: string;
}

interface CacheEntry {
  token: string;
  at: number;
  data: unknown;
}

interface OutboxEntry extends QueuedStep {
  token: string;
}

function store(): Storage | null {
  try {
    return globalThis.localStorage ?? null;
  } catch {
    return null; // private mode or blocked storage: the app simply works online-only
  }
}

function readJson<T>(key: string): T | null {
  try {
    const raw = store()?.getItem(key);
    return raw ? (JSON.parse(raw) as T) : null;
  } catch {
    return null;
  }
}

function writeJson(key: string, value: unknown): void {
  try {
    store()?.setItem(key, JSON.stringify(value));
  } catch {
    /* storage full or unavailable: skip caching */
  }
}

/** Paths whose last answer is worth showing when offline. Family data is deliberately not kept. */
export function isCacheable(path: string): boolean {
  return path === "/today" || path.startsWith("/today?") || path === "/timeline";
}

export function cachePut(path: string, token: string, data: unknown, now = Date.now()): void {
  const entry: CacheEntry = { token, at: now, data };
  writeJson(CACHE_PREFIX + path, entry);
}

export function cacheGet<T>(path: string, token: string): CachedValue<T> | null {
  const entry = readJson<CacheEntry>(CACHE_PREFIX + path);
  return entry && entry.token === token ? { at: entry.at, data: entry.data as T } : null;
}

export function outboxAdd(step: QueuedStep, token: string): void {
  const all = readJson<OutboxEntry[]>(OUTBOX_KEY) ?? [];
  if (all.some((e) => e.token === token && e.taskId === step.taskId && e.stepId === step.stepId)) return;
  writeJson(OUTBOX_KEY, [...all, { ...step, token }]);
}

export function outboxFor(token: string): QueuedStep[] {
  return (readJson<OutboxEntry[]>(OUTBOX_KEY) ?? [])
    .filter((e) => e.token === token)
    .map(({ taskId, stepId }) => ({ taskId, stepId }));
}

function outboxRemove(step: QueuedStep, token: string): void {
  const all = readJson<OutboxEntry[]>(OUTBOX_KEY) ?? [];
  writeJson(
    OUTBOX_KEY,
    all.filter((e) => !(e.token === token && e.taskId === step.taskId && e.stepId === step.stepId)),
  );
}

export type SendResult = "sent" | "rejected" | "offline";

/**
 * Sends queued steps in order. A step the server answers for (even with an error, e.g. the goal was deleted) is
 * dropped from the queue; the first "offline" answer stops the run so the rest is tried next time.
 * Completing a step is idempotent on the server, so a step sent twice does no harm.
 */
export async function flushOutbox(token: string, send: (step: QueuedStep) => Promise<SendResult>): Promise<number> {
  let sent = 0;
  for (const step of outboxFor(token)) {
    const result = await send(step);
    if (result === "offline") break;
    outboxRemove(step, token);
    if (result === "sent") sent++;
  }
  return sent;
}

export function clearOffline(): void {
  try {
    const s = store();
    if (!s) return;
    const keys: string[] = [];
    for (let i = 0; i < s.length; i++) {
      const key = s.key(i);
      if (key && key.startsWith(CACHE_PREFIX)) keys.push(key);
    }
    keys.forEach((key) => s.removeItem(key));
    s.removeItem(OUTBOX_KEY);
  } catch {
    /* nothing to clear */
  }
}
