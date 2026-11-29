// The REST client. The contract is api-contract/openapi.yaml; the backend is checked against it by ApiContractTest.
// Same origin: nginx (production) or dev-server.mjs (local) forwards /api to the backend.

const BASE = "/api/v1";
const TOKEN_KEY = "dayops.token";

class ApiError extends Error {
  constructor(status, message) {
    super(message);
    this.status = status;
  }
}

export function getToken() {
  try {
    return localStorage.getItem(TOKEN_KEY);
  } catch {
    return null;
  }
}

export function setToken(token) {
  try {
    if (token) localStorage.setItem(TOKEN_KEY, token);
    else localStorage.removeItem(TOKEN_KEY);
  } catch {
    /* storage unavailable (private mode): the session just will not survive a reload */
  }
}

let onUnauthorized = () => {};
export const setUnauthorizedHandler = (fn) => (onUnauthorized = fn);

/** One unique key per user action, so a double tap or a retried request can never create a duplicate. */
function newKey() {
  try {
    if (globalThis.crypto?.randomUUID) return globalThis.crypto.randomUUID();
  } catch {
    /* randomUUID needs https or localhost; fall back for plain-http homelab use */
  }
  return `${Date.now().toString(36)}-${Math.random().toString(36).slice(2)}-${Math.random().toString(36).slice(2)}`;
}

async function request(method, path, body) {
  const token = getToken();
  const headers = {};
  if (token) headers.Authorization = `Bearer ${token}`;
  if (body !== undefined) headers["Content-Type"] = "application/json";
  if (method === "POST") headers["Idempotency-Key"] = newKey();

  let response;
  try {
    response = await fetch(BASE + path, { method, headers, body: body === undefined ? undefined : JSON.stringify(body) });
  } catch {
    throw new ApiError(0, "Can't reach the server. Check your connection and try again.");
  }
  if (response.status === 401 && token) onUnauthorized();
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
  return response.status === 204 ? undefined : response.json();
}

const get = (path) => request("GET", path);
const post = (path, body) => request("POST", path, body ?? {});
const put = (path, body) => request("PUT", path, body);
const del = (path) => request("DELETE", path);

export const api = {
  // auth
  register: (username, password, displayName) => post("/auth/register", { username, password, displayName }),
  login: (username, password) => post("/auth/login", { username, password }),
  me: () => get("/me"),
  features: () => get("/features"),
  children: () => get("/children"),
  createChild: (displayName, username, pin) => post("/children", { displayName, username, pin }),

  // categories and tasks
  categories: () => get("/categories"),
  createCategory: (name) => post("/categories", { name }),
  deleteCategory: (id, deleteTasks) => del(`/categories/${id}?deleteTasks=${deleteTasks}`),
  tasks: () => get("/tasks"),
  task: (id) => get(`/tasks/${id}`),
  createTask: (request) => post("/tasks", request),
  completeTask: (id) => post(`/tasks/${id}/complete`),
  deleteTask: (id) => del(`/tasks/${id}`),

  // steps
  addSteps: (taskId, steps) => post(`/tasks/${taskId}/steps`, { steps }),
  removeStep: (taskId, stepId) => del(`/tasks/${taskId}/steps/${stepId}`),
  reorderSteps: (taskId, stepIds) => post(`/tasks/${taskId}/steps/reorder`, { stepIds }),
  completeStep: (taskId, stepId) => post(`/tasks/${taskId}/steps/${stepId}/complete`),

  // AI drafts
  draftSteps: (taskId) => post(`/tasks/${taskId}/step-drafts`),
  acceptDrafts: (taskId, steps) => post(`/tasks/${taskId}/step-drafts/accept`, { steps }),

  // planner
  today: (minutes) => get(`/today${minutes ? `?minutes=${minutes}` : ""}`),

  // social
  circles: () => get("/circles"),
  createCircle: (name) => post("/circles", { name }),
  addChildToCircle: (circleId, username) => post(`/circles/${circleId}/members`, { username }),
  invite: (circleId, username, role) => post(`/circles/${circleId}/invitations`, { username, role }),
  invitations: () => get("/invitations"),
  acceptInvitation: (id) => post(`/invitations/${id}/accept`),
  declineInvitation: (id) => post(`/invitations/${id}/decline`),
  removeMember: (circleId, userId) => del(`/circles/${circleId}/members/${userId}`),
  privacy: (taskId) => get(`/tasks/${taskId}/privacy`),
  setPrivacy: (taskId, request) => put(`/tasks/${taskId}/privacy`, request),

  // timeline
  timeline: () => get("/timeline"),
};
