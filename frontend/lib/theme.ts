import { useSyncExternalStore } from "react";

// Only a convenience for this browser. Dark unless chosen otherwise.
export type ThemeChoice = "dark" | "light" | "system";
export type Theme = "dark" | "light";

import { THEME_KEY as KEY } from "@/lib/theme-script";
const BAR: Record<Theme, string> = { dark: "#061a12", light: "#f3f8f4" };
const listeners = new Set<() => void>();
let fallback: ThemeChoice = "dark";


function readChoice(): ThemeChoice {
  try {
    const stored = localStorage.getItem(KEY);
    return stored === "light" || stored === "system" ? stored : "dark";
  } catch {
    return fallback;
  }
}

function resolve(choice: ThemeChoice): Theme {
  if (choice !== "system") return choice;
  return matchMedia("(prefers-color-scheme: dark)").matches ? "dark" : "light";
}

function apply() {
  const theme = resolve(readChoice());
  const root = document.documentElement;
  root.classList.toggle("dark", theme === "dark");
  root.style.colorScheme = theme;
  document.querySelector('meta[name="theme-color"]')?.setAttribute("content", BAR[theme]);
  listeners.forEach((listener) => listener());
}

export function setThemeChoice(choice: ThemeChoice) {
  fallback = choice;
  try {
    localStorage.setItem(KEY, choice);
  } catch {
    // Storage is blocked. The choice lasts until the page is reloaded.
  }
  apply();
}

function subscribe(listener: () => void) {
  listeners.add(listener);
  const media = matchMedia("(prefers-color-scheme: dark)");
  media.addEventListener("change", apply);
  // Another tab.
  window.addEventListener("storage", apply);
  return () => {
    listeners.delete(listener);
    media.removeEventListener("change", apply);
    window.removeEventListener("storage", apply);
  };
}

export function useThemeChoice(): ThemeChoice {
  return useSyncExternalStore(subscribe, readChoice, () => "dark");
}

/** The theme that is shown. */
export function useTheme(): Theme {
  return useSyncExternalStore(subscribe, currentTheme, () => "dark");
}

export function currentTheme(): Theme {
  return typeof document !== "undefined" && !document.documentElement.classList.contains("dark") ? "light" : "dark";
}
