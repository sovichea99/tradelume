import type { BreakdownBy, BreakdownGroup } from "@/lib/api";

export const GROUPINGS: { value: BreakdownBy; label: string; note: string }[] = [
  { value: "session", label: "Session", note: "By the time you opened the trade, in UTC." },
  { value: "weekday", label: "Weekday", note: "By the day you opened the trade, in your timezone." },
  { value: "hour", label: "Hour", note: "By the hour you opened the trade, in your timezone." },
  { value: "setup", label: "Setup", note: "A trade with several setups counts in each one." },
  { value: "mistake", label: "Mistake", note: "A trade with several mistakes counts in each one." },
];

export function readGrouping(value: string | null): BreakdownBy {
  return GROUPINGS.find((grouping) => grouping.value === value)?.value ?? "session";
}

/** Below this, a result can easily be luck. */
export const FEW_TRADES = 10;

const SESSIONS: Record<string, string> = {
  ASIA: "Asia, 00:00 to 07:00",
  LONDON: "London, 07:00 to 13:00",
  NEW_YORK: "New York, 13:00 to 21:00",
  OFF: "Off hours, 21:00 to 24:00",
};

export function describeGroup(by: BreakdownBy, { key, name }: BreakdownGroup): string {
  if (key === null) return by === "mistake" ? "No mistake" : "No setup";
  if (by === "session") return SESSIONS[key] ?? key;
  if (by === "weekday") return key[0] + key.slice(1).toLowerCase();
  if (by === "hour") return `${key}:00 to ${key}:59`;
  return name ?? key;
}
