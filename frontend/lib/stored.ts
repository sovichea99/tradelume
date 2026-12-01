import { useCallback, useSyncExternalStore } from "react";

// What this browser remembers for convenience. Nothing here is needed to use the app.
const values = new Map<string, { raw: string | null; parsed: unknown }>();
const listeners = new Set<() => void>();

/** `parse` gets whatever is stored, or undefined, and must not throw. Keep it outside of the component. */
export function useStored<T>(key: string, parse: (stored: unknown) => T): [T, (change: (current: T) => T) => void] {
  const read = useCallback((): T => {
    const known = values.get(key);
    let raw: string | null;
    try {
      raw = localStorage.getItem(key);
    } catch {
      // Storage is blocked. A change lasts until the page is reloaded.
      raw = known?.raw ?? null;
    }
    if (known && known.raw === raw) return known.parsed as T;
    const parsed = parse(fromJson(raw));
    values.set(key, { raw, parsed });
    return parsed;
  }, [key, parse]);

  const change = useCallback(
    (next: (current: T) => T) => {
      const value = next(read());
      const raw = JSON.stringify(value);
      try {
        localStorage.setItem(key, raw);
        values.set(key, { raw, parsed: value });
      } catch {
        // Full or blocked: the older value must not come back while the page is open.
        values.set(key, { raw: stored(key), parsed: value });
      }
      listeners.forEach((listener) => listener());
    },
    [key, read],
  );

  return [useSyncExternalStore(subscribe, read, read), change];
}

function stored(key: string): string | null {
  try {
    return localStorage.getItem(key);
  } catch {
    return null;
  }
}

function fromJson(raw: string | null): unknown {
  if (raw === null) return undefined;
  try {
    return JSON.parse(raw);
  } catch {
    return undefined;
  }
}

function subscribe(listener: () => void) {
  listeners.add(listener);
  // Another tab.
  window.addEventListener("storage", listener);
  return () => {
    listeners.delete(listener);
    window.removeEventListener("storage", listener);
  };
}
