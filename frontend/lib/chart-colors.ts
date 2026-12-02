import { currentTheme } from "@/lib/theme";

// The chart library and the canvas layers need colors they can parse themselves. Like the tokens of app/globals.css.
const DARK = {
  gold: "#eac15a",
  hollow: "#c3cfc7",
  muted: "#b9c9be",
  line: "rgba(200, 230, 210, 0.1)",
  label: "#14402f",
  bull: "#5fd6a4",
  bear: "#ff9c94",
  ink: "#eef6f0",
  onInk: "#0c2a1e",
  halo: "rgba(4, 18, 12, 0.9)",
  pale: "rgba(195, 207, 199, 0.45)",
  blue: "#86bdff",
  orange: "#ff9d5c",
  violet: "#cfb3ff",
  session: "rgba(200, 230, 210, 0.06)",
  silverBullet: "rgba(234, 193, 90, 0.12)",
  goldFill: "rgba(234, 193, 90, 0.35)",
  goldClear: "rgba(234, 193, 90, 0)",
};

const LIGHT: typeof DARK = {
  gold: "#a9750c",
  hollow: "#46584e",
  muted: "#4b5d53",
  line: "rgba(20, 60, 40, 0.1)",
  label: "#1d5c43",
  bull: "#0f8a59",
  bear: "#c7463b",
  ink: "#12261c",
  onInk: "#ffffff",
  halo: "rgba(255, 255, 255, 0.92)",
  pale: "rgba(70, 88, 78, 0.35)",
  blue: "#2e6bd1",
  orange: "#c25a12",
  violet: "#7a4fc6",
  session: "rgba(20, 80, 50, 0.06)",
  silverBullet: "rgba(169, 117, 12, 0.12)",
  goldFill: "rgba(169, 117, 12, 0.28)",
  goldClear: "rgba(169, 117, 12, 0)",
};

export type ChartColors = typeof DARK;

/** Read when drawing, so that a change of theme only needs a redraw. */
export function chartColors(): ChartColors {
  return currentTheme() === "light" ? LIGHT : DARK;
}
