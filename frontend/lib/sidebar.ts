import { useSyncExternalStore } from "react";

// Only a convenience for this browser.
const KEY = "tradelume-sidebar";
const COLLAPSED = "collapsed";
const listeners = new Set<() => void>();
let fallback = false;

function read(): boolean {
  try {
    return localStorage.getItem(KEY) === COLLAPSED;
  } catch {
    return fallback;
  }
}

export function setSidebarCollapsed(collapsed: boolean) {
  fallback = collapsed;
  try {
    if (collapsed) localStorage.setItem(KEY, COLLAPSED);
    else localStorage.removeItem(KEY);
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

export function useSidebarCollapsed(): boolean {
  return useSyncExternalStore(subscribe, read, () => false);
}
