import { chartColors } from "@/lib/chart-colors";
import type { Bar } from "@/lib/price/bars";

// For display only. Null where there are not enough candles yet.
export type Values = (number | null)[];

export const INDICATORS = [
  { id: "sma20", name: "SMA 20", text: "Simple moving average" },
  { id: "ema20", name: "EMA 20", text: "Exponential moving average" },
  { id: "ema50", name: "EMA 50", text: "Exponential moving average" },
  { id: "bb", name: "Bollinger Bands", text: "20 candles, 2 deviations" },
  { id: "rsi", name: "RSI 14", text: "Relative strength, below the chart" },
  { id: "macd", name: "MACD 12 26 9", text: "Momentum, below the chart" },
] as const;

export type IndicatorId = (typeof INDICATORS)[number]["id"];

/** The order of the list, whatever order they were chosen in. */
export function parseIndicators(stored: unknown): IndicatorId[] {
  return Array.isArray(stored) ? INDICATORS.map(({ id }) => id).filter((id) => stored.includes(id)) : [];
}

export type Plot = {
  key: string;
  label: string;
  color: string;
  shape: "solid" | "dashed" | "dotted" | "histogram";
  /** 0 is the price itself. Others get a pane of their own. */
  pane: "price" | "rsi" | "macd";
  values: Values;
};


export function plotsOf(ids: IndicatorId[], bars: Bar[]): Plot[] {
  const { bull: MINT, blue: BLUE, orange: ORANGE, violet: VIOLET } = chartColors();
  const closes = bars.map(({ close }) => close);
  return ids.flatMap((id): Plot[] => {
    switch (id) {
      case "sma20":
        return [{ key: id, label: "SMA 20", color: MINT, shape: "solid", pane: "price", values: sma(closes, 20) }];
      case "ema20":
        return [{ key: id, label: "EMA 20", color: BLUE, shape: "dashed", pane: "price", values: ema(closes, 20) }];
      case "ema50":
        return [{ key: id, label: "EMA 50", color: ORANGE, shape: "solid", pane: "price", values: ema(closes, 50) }];
      case "bb": {
        const { upper, middle, lower } = bollinger(closes, 20, 2);
        const band = { color: VIOLET, pane: "price" } as const;
        return [
          { key: "bbUpper", label: "BB upper", shape: "dashed", values: upper, ...band },
          { key: "bbMiddle", label: "BB middle", shape: "dotted", values: middle, ...band },
          { key: "bbLower", label: "BB lower", shape: "dashed", values: lower, ...band },
        ];
      }
      case "rsi":
        return [{ key: id, label: "RSI 14", color: BLUE, shape: "solid", pane: "rsi", values: rsi(closes, 14) }];
      case "macd": {
        const { line, signal, histogram } = macd(closes, 12, 26, 9);
        return [
          { key: "macdHistogram", label: "Histogram", color: MINT, shape: "histogram", pane: "macd", values: histogram },
          { key: "macdLine", label: "MACD", color: BLUE, shape: "solid", pane: "macd", values: line },
          { key: "macdSignal", label: "Signal", color: ORANGE, shape: "dashed", pane: "macd", values: signal },
        ];
      }
    }
  });
}

export function sma(values: number[], length: number): Values {
  let sum = 0;
  return values.map((value, index) => {
    sum += value;
    if (index >= length) sum -= values[index - length];
    return index >= length - 1 ? sum / length : null;
  });
}

/** Starts with the simple average of the first values. */
export function ema(values: number[], length: number): Values {
  const weight = 2 / (length + 1);
  let sum = 0;
  let average: number | null = null;
  return values.map((value, index) => {
    if (average !== null) average += weight * (value - average);
    else {
      sum += value;
      if (index === length - 1) average = sum / length;
    }
    return average;
  });
}

export function bollinger(values: number[], length: number, deviations: number): { upper: Values; middle: Values; lower: Values } {
  const middle = sma(values, length);
  const spread = middle.map((mean, index) => {
    if (mean === null) return null;
    const squares = values.slice(index - length + 1, index + 1).reduce((sum, value) => sum + (value - mean) ** 2, 0);
    return deviations * Math.sqrt(squares / length);
  });
  const add = (sign: number) => middle.map((mean, index) => (mean === null ? null : mean + sign * spread[index]!));
  return { upper: add(1), middle, lower: add(-1) };
}

/** Wilder's smoothing. Without any movement it is 50. */
export function rsi(values: number[], length: number): Values {
  let gain = 0;
  let loss = 0;
  return values.map((value, index) => {
    if (index === 0) return null;
    const change = value - values[index - 1];
    const up = Math.max(change, 0);
    const down = Math.max(-change, 0);
    if (index <= length) {
      gain += up / length;
      loss += down / length;
      if (index < length) return null;
    } else {
      gain = (gain * (length - 1) + up) / length;
      loss = (loss * (length - 1) + down) / length;
    }
    return gain + loss === 0 ? 50 : (100 * gain) / (gain + loss);
  });
}

export function macd(values: number[], fast: number, slow: number, smoothing: number): { line: Values; signal: Values; histogram: Values } {
  const quick = ema(values, fast);
  const calm = ema(values, slow);
  const line = quick.map((value, index) => (value === null || calm[index] === null ? null : value - calm[index]));
  const start = slow - 1;
  const smoothed = ema(
    line.slice(start).map((value) => value ?? 0),
    smoothing,
  );
  const signal = line.map((_, index) => (index < start ? null : smoothed[index - start]));
  const histogram = line.map((value, index) => (value === null || signal[index] === null ? null : value - signal[index]));
  return { line, signal, histogram };
}
