import { useSyncExternalStore } from "react";

import type { Account } from "@/lib/api";
import { useAccounts } from "@/lib/queries";

// Only an id, and only a convenience: the first account is used when it is missing or unknown.
const KEY = "tradelume-account";
const listeners = new Set<() => void>();
let fallback: string | null = null;

function read(): string | null {
  try {
    return localStorage.getItem(KEY);
  } catch {
    return fallback;
  }
}

export function selectAccount(id: string) {
  fallback = id;
  try {
    localStorage.setItem(KEY, id);
  } catch {
    // Storage is blocked. The choice lasts until the page is reloaded.
  }
  listeners.forEach((listener) => listener());
}

function subscribe(listener: () => void) {
  listeners.add(listener);
  return () => {
    listeners.delete(listener);
  };
}

export function useSelectedAccount(): Account | undefined {
  const id = useSyncExternalStore(subscribe, read, () => null);
  const { data } = useAccounts();
  return data?.find((account) => account.id === id) ?? data?.[0];
}
