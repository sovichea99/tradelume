import { getAccessToken, getSession, setSession, type User } from "@/lib/auth/session";

const BASE = "/api/v1";
const LOCK = "gold-tracker-auth";

export type ErrorCode =
  | "VALIDATION_ERROR"
  | "MALFORMED_REQUEST"
  | "UNAUTHORIZED"
  | "PLAN_LIMIT_REACHED"
  | "NOT_FOUND"
  | "CONFLICT"
  | "RATE_LIMITED"
  | "INTERNAL_ERROR"
  /** Not from the API: the server could not be reached, or something other than the API answered. */
  | "UNREACHABLE";

export type FieldError = { field: string; message: string };

export class ApiError extends Error {
  constructor(
    readonly status: number,
    readonly code: ErrorCode,
    message: string,
    readonly fieldErrors: FieldError[] = [],
    /** Seconds to wait, for RATE_LIMITED. */
    readonly retryAfter: number | null = null,
  ) {
    super(message);
    this.name = "ApiError";
  }
}

type AuthResponse = { accessToken: string; expiresIn: number; user: User };
type Method = "GET" | "POST" | "PUT" | "DELETE";

export type RegisterInput = { email: string; password: string; displayName: string };
export type LoginInput = { email: string; password: string };

/** The only place that calls the backend. Add a typed function here for every endpoint. */
export const api = {
  register: (input: RegisterInput) => authenticate("/auth/register", input),
  login: (input: LoginInput) => authenticate("/auth/login", input),
  logout: () =>
    exclusive(async () => {
      await send<void>("POST", "/auth/logout");
      setSession({ status: "anonymous" });
    }),
  restoreSession,
};

/** Sends an authenticated request. An expired access token is replaced once. */
export async function request<T>(method: Method, path: string, body?: unknown): Promise<T> {
  const token = getAccessToken();
  try {
    return await send<T>(method, path, body, token);
  } catch (error) {
    if (!(error instanceof ApiError) || error.status !== 401) throw error;
    // Another request may have replaced the token in the meantime.
    if (getAccessToken() === token) await restoreSession();
    const replaced = getAccessToken();
    if (!replaced) throw error;
    if (replaced === token) throw unreachable(0);
    return send<T>(method, path, body, replaced);
  }
}

let restoring: Promise<void> | null = null;

/** Gets a new access token with the refresh cookie. Never throws: the result is the session status. */
function restoreSession(): Promise<void> {
  restoring ??= exclusive(refresh).finally(() => {
    restoring = null;
  });
  return restoring;
}

async function refresh() {
  const before = getSession();
  try {
    const response = await send<AuthResponse>("POST", "/auth/refresh");
    if (before.status === "authenticated" && before.user.id !== response.user.id) {
      // Someone else logged in from another tab. Drop everything loaded for the previous user.
      window.location.reload();
      return;
    }
    setSession({ status: "authenticated", user: response.user }, response.accessToken);
  } catch (error) {
    if (error instanceof ApiError && error.status === 401) setSession({ status: "anonymous" });
    // A short outage must not close the page of someone who is logged in.
    else if (before.status !== "authenticated") setSession({ status: "unavailable" });
  }
}

function authenticate(path: string, input: RegisterInput | LoginInput) {
  return exclusive(async () => {
    const response = await send<AuthResponse>("POST", path, input);
    setSession({ status: "authenticated", user: response.user }, response.accessToken);
  });
}

/**
 * Runs one auth request at a time across all tabs. A refresh token works once, and using it twice ends
 * the session, so two tabs must not send the same cookie.
 */
function exclusive<T>(task: () => Promise<T>): Promise<T> {
  // Web Locks need HTTPS or localhost.
  if (!navigator.locks) return task();
  return navigator.locks.request(LOCK, task) as Promise<T>;
}

async function send<T>(method: Method, path: string, body?: unknown, token?: string | null): Promise<T> {
  const headers = new Headers({ Accept: "application/json" });
  if (body !== undefined) headers.set("Content-Type", "application/json");
  if (token) headers.set("Authorization", `Bearer ${token}`);

  let response: Response;
  try {
    response = await fetch(BASE + path, {
      method,
      headers,
      body: body === undefined ? undefined : JSON.stringify(body),
      credentials: "same-origin",
      cache: "no-store",
    });
  } catch {
    throw unreachable(0);
  }
  if (response.status === 204) return undefined as T;

  const payload: unknown = await response.json().catch(() => null);
  if (response.ok && payload !== null) return payload as T;
  throw toError(response, payload);
}

function toError(response: Response, payload: unknown): ApiError {
  const problem = payload as { code?: ErrorCode; title?: string; detail?: string; errors?: FieldError[] } | null;
  if (!problem?.code) return unreachable(response.status);
  const retryAfter = Number(response.headers.get("Retry-After"));
  return new ApiError(
    response.status,
    problem.code,
    problem.detail ?? problem.title ?? "The request failed.",
    problem.errors,
    retryAfter > 0 ? retryAfter : null,
  );
}

function unreachable(status: number) {
  return new ApiError(status, "UNREACHABLE", "The server can't be reached. Check your connection and try again.");
}
