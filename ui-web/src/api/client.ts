import type {
  AuthResponse,
  Category,
  Circle,
  CircleRole,
  DraftStep,
  Drafts,
  Features,
  Privacy,
  PrivacyRequest,
  Task,
  TaskRequest,
  TaskStatus,
  Timeline,
  TodayItem,
  User,
  Invitation,
} from "./types";
import { cacheGet, cachePut, clearOffline, flushOutbox, isCacheable, outboxAdd, outboxFor } from "./offline";

const BASE = "/api/v1";
const TOKEN_KEY = "dayops.token";

export class ApiError extends Error {
  readonly status: number;
  constructor(status: number, message: string) {
    super(message);
    this.status = status;
  }
}

/** Thrown when the server cannot be reached at all (offline, server down). */
export class NetworkError extends Error {
  constructor() {
    super("Can't reach day-ops right now. Check your connection and try again.");
  }
}

export function getToken(): string | null {
  try {
    return localStorage.getItem(TOKEN_KEY);
  } catch {
    return null;
  }
}

export function setToken(token: string | null): void {
  try {
    if (token) localStorage.setItem(TOKEN_KEY, token);
    else {
      localStorage.removeItem(TOKEN_KEY);
      clearOffline(); // never leave one person's saved views or queued changes for the next
    }
  } catch {
    /* storage unavailable (private mode): the session just will not survive a reload */
  }
}

let onUnauthorized: () => void = () => {};
export function setUnauthorizedHandler(handler: () => void): void {
  onUnauthorized = handler;
}

const sleep = (ms: number) => new Promise((resolve) => setTimeout(resolve, ms));

type Listener<T> = (value: T) => void;
const cachedListeners = new Set<Listener<number | null>>();
const syncedListeners = new Set<Listener<number>>();

/** Called with the time of the saved view being shown instead of fresh data, or null when data is fresh. */
export function subscribeCached(listener: Listener<number | null>): () => void {
  cachedListeners.add(listener);
  return () => cachedListeners.delete(listener);
}

/** Called with how many queued changes were just sent after coming back online. */
export function subscribeSynced(listener: Listener<number>): () => void {
  syncedListeners.add(listener);
  return () => syncedListeners.delete(listener);
}

/** A unique id per user action. randomUUID needs https or localhost, so fall back for plain-http homelab use. */
function newKey(): string {
  try {
    if (globalThis.crypto?.randomUUID) return globalThis.crypto.randomUUID();
  } catch {
    /* fall through */
  }
  return `${Date.now().toString(36)}-${Math.random().toString(36).slice(2)}-${Math.random().toString(36).slice(2)}`;
}

/**
 * Reads and creates are retried a couple of times on network failures (flaky wifi). Every POST carries one
 * Idempotency-Key for all its attempts, so a retry after a lost answer can never create a duplicate.
 * If the network stays down, Today and the timeline fall back to the last answer saved on this device.
 */
async function request<T>(method: string, path: string, body?: unknown): Promise<T> {
  const attempts = method === "GET" || method === "POST" ? 3 : 1;
  const idempotencyKey = method === "POST" ? newKey() : undefined;
  let lastError: unknown;
  for (let attempt = 1; attempt <= attempts; attempt++) {
    try {
      const data = await send<T>(method, path, body, idempotencyKey);
      const token = getToken();
      if (method === "GET" && token && isCacheable(path)) {
        cachePut(path, token, data);
        cachedListeners.forEach((listener) => listener(null));
      }
      return data;
    } catch (error) {
      lastError = error;
      if (!(error instanceof NetworkError) || attempt === attempts) break;
      await sleep(300 * attempt);
    }
  }
  if (method === "GET" && lastError instanceof NetworkError) {
    const token = getToken();
    const saved = token && isCacheable(path) ? cacheGet<T>(path, token) : null;
    if (saved) {
      cachedListeners.forEach((listener) => listener(saved.at));
      return saved.data;
    }
  }
  throw lastError;
}

async function send<T>(method: string, path: string, body?: unknown, idempotencyKey?: string): Promise<T> {
  const headers: Record<string, string> = {};
  const token = getToken();
  if (token) headers.Authorization = `Bearer ${token}`;
  if (body !== undefined) headers["Content-Type"] = "application/json";
  if (idempotencyKey) headers["Idempotency-Key"] = idempotencyKey;

  let response: Response;
  try {
    response = await fetch(BASE + path, {
      method,
      headers,
      body: body === undefined ? undefined : JSON.stringify(body),
    });
  } catch {
    throw new NetworkError();
  }

  if (response.status === 401 && token) {
    onUnauthorized();
  }
  if (!response.ok) {
    let detail = "Something went wrong. Please try again.";
    try {
      const problem = await response.json();
      if (problem?.detail) detail = String(problem.detail);
    } catch {
      /* not JSON */
    }
    throw new ApiError(response.status, detail);
  }
  if (response.status === 204) return undefined as T;
  return (await response.json()) as T;
}

/**
 * Marks a step done. If the device is offline the tap is kept and sent later (completing a step is safe to
 * repeat on the server). Returns "queued" in that case so the screen can say so.
 */
async function completeStepOrQueue(taskId: string, stepId: string): Promise<"done" | "queued"> {
  const queue = () => {
    const token = getToken();
    if (token) outboxAdd({ taskId, stepId }, token);
    return "queued" as const;
  };
  if (typeof navigator !== "undefined" && navigator.onLine === false) return queue();
  try {
    await post<Task>(`/tasks/${taskId}/steps/${stepId}/complete`);
    return "done";
  } catch (error) {
    if (error instanceof NetworkError) return queue();
    throw error;
  }
}

/** Sends changes made offline. Safe to call any time; runs when the browser reports it is back online. */
export async function syncOffline(): Promise<number> {
  const token = getToken();
  if (!token) return 0;
  const sent = await flushOutbox(token, async (step) => {
    try {
      await send<Task>("POST", `/tasks/${step.taskId}/steps/${step.stepId}/complete`, {});
      return "sent";
    } catch (error) {
      return error instanceof NetworkError || (error instanceof ApiError && error.status === 401) ? "offline" : "rejected";
    }
  });
  if (sent > 0) syncedListeners.forEach((listener) => listener(sent));
  return sent;
}

export function pendingChanges(): number {
  const token = getToken();
  return token ? outboxFor(token).length : 0;
}

if (typeof window !== "undefined") {
  window.addEventListener("online", () => void syncOffline());
}

const get = <T>(path: string) => request<T>("GET", path);
const post = <T>(path: string, body?: unknown) => request<T>("POST", path, body ?? {});
const put = <T>(path: string, body: unknown) => request<T>("PUT", path, body);
const del = <T>(path: string) => request<T>("DELETE", path);

export const api = {
  // auth
  register: (username: string, password: string, displayName: string) =>
    post<AuthResponse>("/auth/register", { username, password, displayName }),
  login: (username: string, password: string) => post<AuthResponse>("/auth/login", { username, password }),
  me: () => get<User>("/me"),
  features: () => get<Features>("/features"),
  children: () => get<User[]>("/children"),
  createChild: (displayName: string, username: string, pin: string) =>
    post<User>("/children", { displayName, username, pin }),

  // categories and tasks
  categories: () => get<Category[]>("/categories"),
  createCategory: (name: string) => post<Category>("/categories", { name }),
  deleteCategory: (id: string, deleteTasks: boolean) => del<void>(`/categories/${id}?deleteTasks=${deleteTasks}`),
  tasks: (status?: TaskStatus) => get<Task[]>(`/tasks${status ? `?status=${status}` : ""}`),
  task: (id: string) => get<Task>(`/tasks/${id}`),
  createTask: (request: TaskRequest) => post<Task>("/tasks", request),
  completeTask: (id: string) => post<Task>(`/tasks/${id}/complete`),
  deleteTask: (id: string) => del<void>(`/tasks/${id}`),

  // steps
  addSteps: (taskId: string, steps: DraftStep[]) => post<Task>(`/tasks/${taskId}/steps`, { steps }),
  removeStep: (taskId: string, stepId: string) => del<Task>(`/tasks/${taskId}/steps/${stepId}`),
  reorderSteps: (taskId: string, stepIds: string[]) => post<Task>(`/tasks/${taskId}/steps/reorder`, { stepIds }),
  completeStep: (taskId: string, stepId: string) => post<Task>(`/tasks/${taskId}/steps/${stepId}/complete`),
  completeStepOrQueue,

  // AI drafts
  draftSteps: (taskId: string) => post<Drafts>(`/tasks/${taskId}/step-drafts`),
  acceptDrafts: (taskId: string, steps: DraftStep[]) => post<Task>(`/tasks/${taskId}/step-drafts/accept`, { steps }),

  // planner
  today: (minutes?: number) => get<TodayItem[]>(`/today${minutes ? `?minutes=${minutes}` : ""}`),

  // social
  circles: () => get<Circle[]>("/circles"),
  createCircle: (name: string) => post<Circle>("/circles", { name }),
  addChildToCircle: (circleId: string, username: string) =>
    post<Circle>(`/circles/${circleId}/members`, { username }),
  invite: (circleId: string, username: string, role: CircleRole) =>
    post<Invitation>(`/circles/${circleId}/invitations`, { username, role }),
  invitations: () => get<Invitation[]>("/invitations"),
  acceptInvitation: (id: string) => post<Circle>(`/invitations/${id}/accept`),
  declineInvitation: (id: string) => post<void>(`/invitations/${id}/decline`),
  removeMember: (circleId: string, userId: string) => del<Circle>(`/circles/${circleId}/members/${userId}`),
  privacy: (taskId: string) => get<Privacy>(`/tasks/${taskId}/privacy`),
  setPrivacy: (taskId: string, request: PrivacyRequest) => put<Privacy>(`/tasks/${taskId}/privacy`, request),

  // timeline
  timeline: () => get<Timeline>("/timeline"),
};
