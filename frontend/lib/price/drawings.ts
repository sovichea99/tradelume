export type Tool = "trend" | "triangle" | "rectangle" | "horizontal" | "erase";
export type Point = { time: number; price: number };
export type TrendLine = { type: "trend"; from: Point; to: Point };
export type Triangle = { type: "triangle"; corners: [Point, Point, Point] };
/** Two opposite corners. */
export type Rectangle = { type: "rectangle"; from: Point; to: Point };
export type Drawing = TrendLine | Rectangle | Triangle | { type: "horizontal"; price: number };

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
      if (value.type === "triangle") return Array.isArray(value.corners) && value.corners.length === 3 && value.corners.every(isPoint);
      return (value.type === "trend" || value.type === "rectangle") && isPoint(value.from) && isPoint(value.to);
    })
    .slice(0, MAX_DRAWINGS);
}

/** The points that can be dragged one by one. */
export function cornersOf(drawing: Drawing): Point[] {
  if (drawing.type === "horizontal") return [];
  if (drawing.type === "rectangle") {
    const { from, to } = drawing;
    return [from, { time: to.time, price: from.price }, to, { time: from.time, price: to.price }];
  }
  return drawing.type === "trend" ? [drawing.from, drawing.to] : drawing.corners;
}

/** The drawing with other points, as many as cornersOf gave. */
export function withCorners(drawing: Drawing, corners: Point[]): Drawing {
  if (drawing.type === "horizontal") return drawing;
  if (drawing.type === "trend") return { ...drawing, from: corners[0], to: corners[1] };
  if (drawing.type === "rectangle") return { ...drawing, from: corners[0], to: corners[2] };
  return { ...drawing, corners: [corners[0], corners[1], corners[2]] };
}

/** With one corner somewhere else, or null if nothing would be left of it. The opposite corner of a rectangle stays. */
export function moveCorner(drawing: Drawing, index: number, point: Point): Drawing | null {
  const corners = cornersOf(drawing);
  if (drawing.type === "rectangle") {
    const opposite = corners[(index + 2) % 4];
    return isArea(point, opposite) ? { ...drawing, from: point, to: opposite } : null;
  }
  if (corners.some((other, at) => at !== index && samePoint(point, other))) return null;
  return withCorners(
    drawing,
    corners.map((corner, at) => (at === index ? point : corner)),
  );
}

/** Whether two opposite corners make a rectangle. */
export function isArea(a: Point, b: Point): boolean {
  return a.time !== b.time && a.price !== b.price;
}

export function samePoint(a: Point, b: Point): boolean {
  return a.time === b.time && a.price === b.price;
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

export function isInside(at: Pixel, corners: Pixel[]): boolean {
  const sides = corners.map((corner, index) => {
    const next = corners[(index + 1) % corners.length];
    return (next.x - corner.x) * (at.y - corner.y) - (next.y - corner.y) * (at.x - corner.x);
  });
  // Between three corners in one line there is no inside.
  return sides.every((side) => side > 0) || sides.every((side) => side < 0);
}
