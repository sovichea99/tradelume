import type { Candle, Timeframe } from "@/lib/api";

/** A candle as the chart draws it. Numbers are fine here: nothing is calculated with them. */
export type Bar = { time: number; open: number; high: number; low: number; close: number };

export const TIMEFRAMES: { value: Timeframe; label: string; seconds: number }[] = [
  { value: "1m", label: "1m", seconds: 60 },
  { value: "5m", label: "5m", seconds: 300 },
  { value: "15m", label: "15m", seconds: 900 },
  { value: "1h", label: "1h", seconds: 3_600 },
  { value: "4h", label: "4h", seconds: 14_400 },
  { value: "1d", label: "1D", seconds: 86_400 },
];

export function toBar(candle: Candle): Bar {
  return {
    time: Date.parse(candle.time) / 1000,
    open: Number(candle.open),
    high: Number(candle.high),
    low: Number(candle.low),
    close: Number(candle.close),
  };
}

/** Continues the last bar with the current minute, or starts a new one. Returns null if the minute is older. */
export function mergeMinute(last: Bar | undefined, minute: Bar, seconds: number): Bar | null {
  const time = Math.floor(minute.time / seconds) * seconds;
  if (!last || time > last.time) return { ...minute, time };
  if (time < last.time) return null;
  return { ...last, high: Math.max(last.high, minute.high), low: Math.min(last.low, minute.low), close: minute.close };
}
