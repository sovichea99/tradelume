const DEFAULT = "/dashboard";

/** Only paths on this site, so that a crafted link cannot send a user elsewhere after login. */
export function safeNext(search: string, origin: string): string {
  const next = new URLSearchParams(search).get("next");
  if (!next?.startsWith("/")) return DEFAULT;
  try {
    const url = new URL(next, origin);
    return url.origin === origin ? url.pathname + url.search : DEFAULT;
  } catch {
    return DEFAULT;
  }
}
