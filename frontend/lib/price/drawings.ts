export type Tool = "trend" | "horizontal" | "erase";
export type Point = { time: number; price: number };
export type TrendLine = { type: "trend"; from: Point; to: Point };
export type Drawing = TrendLine | { type: "horizontal"; price: number };

export const MAX_DRAWINGS = 50;

export function drawingsKey(userId: string, symbol: string): string {
  return `tradelume-drawings-${userId}-${symbol}`;
}

const isNumber = (value: unknown): value is number => typeof value === "number" && Number.isFinite(value);
const isPoint = (value: unknown): value is Point => {
  const point = value as Partial<Point> | null;
  return typeof point === "object" && point !== null && isNumber(point.time) && isNumber(point.price);
};

export function parseDrawings(stored: unknown): Drawing[] {
  if (!Array.isArray(stored)) return [];
  return stored
    .filter((value): value is Drawing => {
      if (typeof value !== "object" || value === null) return false;
      if (value.type === "horizontal") return isNumber(value.price);
      return value.type === "trend" && isPoint(value.from) && isPoint(value.to);
    })
    .slice(0, MAX_DRAWINGS);
}

/**
 * The position of a moment between the candles, as a fraction of their index. Nights and weekends have no
 * candles and take no space. Outside of the candles it continues evenly.
 */
export function toIndex(times: number[], time: number, seconds: number): number {
  const end = times.length - 1;
  if (end < 0) return 0;
  if (time <= times[0]) return (time - times[0]) / seconds;
  if (time >= times[end]) return end + (time - times[end]) / seconds;
  let low = 0;
  let high = end;
  while (high - low > 1) {
    const middle = (low + high) >> 1;
    if (times[middle] <= time) low = middle;
    else high = middle;
  }
  return low + (time - times[low]) / (times[high] - times[low]);
}

/** The moment at the index, also between and outside of the candles. The opposite of toIndex. */
export function toTime(times: number[], index: number, seconds: number): number {
  const end = times.length - 1;
  if (index < 0) return times[0] + index * seconds;
  if (index > end) return times[end] + (index - end) * seconds;
  const whole = Math.min(Math.floor(index), end - 1);
  return whole < 0 ? times[0] : times[whole] + (index - whole) * (times[whole + 1] - times[whole]);
}

export type Pixel = { x: number; y: number };

export function distanceToSegment(at: Pixel, from: Pixel, to: Pixel): number {
  const dx = to.x - from.x;
  const dy = to.y - from.y;
  const length = dx * dx + dy * dy;
  const along = length === 0 ? 0 : Math.min(1, Math.max(0, ((at.x - from.x) * dx + (at.y - from.y) * dy) / length));
  return Math.hypot(at.x - from.x - along * dx, at.y - from.y - along * dy);
}
