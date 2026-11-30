import { useSyncExternalStore } from "react";

export type User = { id: string; email: string; displayName: string };

export type Session =
  | { status: "unknown" }
  | { status: "anonymous" }
  /** The server could not be reached, so it is not known whether the session is still valid. */
  | { status: "unavailable" }
  | { status: "authenticated"; user: User };

// The access token stays in memory. It must never be written to browser storage.
let accessToken: string | null = null;
let session: Session = { status: "unknown" };
const unknown: Session = session;
const listeners = new Set<() => void>();

export function getAccessToken() {
  return accessToken;
}

export function getSession() {
  return session;
}

export function setSession(next: Session, token: string | null = null) {
  session = next;
  accessToken = token;
  listeners.forEach((listener) => listener());
}

/** Updates what is shown for the logged-in user. The access token stays the same. */
export function updateSessionUser(user: User) {
  if (session.status === "authenticated") setSession({ status: "authenticated", user }, accessToken);
}

function subscribe(listener: () => void) {
  listeners.add(listener);
  return () => {
    listeners.delete(listener);
  };
}

export function useSession() {
  return useSyncExternalStore(subscribe, getSession, () => unknown);
}
