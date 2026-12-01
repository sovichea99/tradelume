import type {
  IPrimitivePaneRenderer,
  IPrimitivePaneView,
  ISeriesPrimitive,
  ISeriesPrimitiveAxisView,
  Logical,
  SeriesAttachedParameter,
  Time,
} from "lightweight-charts";

import { cornersOf, distanceToSegment, isInside, samePoint, toIndex, toTime, withCorners, type Drawing, type Pixel, type Point } from "@/lib/price/drawings";

const INK = "#eef6f0";
const ERASE = "#ff9c94";
const GOLD = "#eac15a";
const REACH = 10;

/** The part of a drawing that the pointer holds: one of its corners, or all of it. */
export type Grip = { index: number; part: number | "line" };

/** Draws the user's lines on the price pane. They keep their time and price, so they move with the candles. */
export class DrawingLayer implements ISeriesPrimitive<Time> {
  private param: SeriesAttachedParameter<Time> | null = null;
  private drawings: Drawing[] = [];
  private times: number[] = [];
  private seconds = 60;
  private draft: Point[] = [];
  private marked = -1;
  private selected = -1;
  private axis: ISeriesPrimitiveAxisView[] = [];
  private readonly renderer: IPrimitivePaneRenderer = { draw: (target) => target.useMediaCoordinateSpace(({ context, mediaSize }) => this.paint(context, mediaSize.width)) };
  private readonly views: IPrimitivePaneView[] = [{ zOrder: () => "top", renderer: () => this.renderer }];

  attached(param: SeriesAttachedParameter<Time>) {
    this.param = param;
  }

  detached() {
    this.param = null;
  }

  paneViews() {
    return this.views;
  }

  priceAxisViews() {
    return this.axis;
  }

  setDrawings(drawings: Drawing[]) {
    this.drawings = drawings;
    this.marked = -1;
    this.axis = drawings.flatMap((drawing) =>
      drawing.type === "horizontal"
        ? [
            {
              coordinate: () => this.y(drawing.price) ?? -100,
              visible: () => this.y(drawing.price) !== null,
              text: () => this.param?.series.priceFormatter().format(drawing.price) ?? "",
              textColor: () => "#0c2a1e",
              backColor: () => INK,
            },
          ]
        : [],
    );
    this.param?.requestUpdate();
  }

  setTimes(times: number[], seconds: number) {
    this.times = times;
    this.seconds = seconds;
    this.param?.requestUpdate();
  }

  /** The points so far of what is being drawn. */
  setDraft(points: Point[]) {
    this.draft = points;
    this.param?.requestUpdate();
  }

  /** The line that would be erased. */
  mark(index: number) {
    if (index === this.marked) return;
    this.marked = index;
    this.param?.requestUpdate();
  }

  /** The line that can be changed. */
  select(index: number) {
    if (index === this.selected) return;
    this.selected = index;
    this.param?.requestUpdate();
  }

  /** Ends come before lines, and the selected line before others. A finger needs more room than a mouse. */
  grip(at: Pixel, room: number): Grip | null {
    const order = this.drawings.map((_, index) => index).sort((a, b) => Number(b === this.selected) - Number(a === this.selected));
    for (const index of order) {
      let nearest: { part: number; distance: number } | null = null;
      cornersOf(this.drawings[index]).forEach((corner, part) => {
        const pixel = this.pixel(corner);
        const distance = pixel ? Math.hypot(at.x - pixel.x, at.y - pixel.y) : Infinity;
        if (distance <= REACH * room && distance < (nearest?.distance ?? Infinity)) nearest = { part, distance };
      });
      if (nearest) return { index, part: (nearest as { part: number }).part };
    }
    for (const index of order) {
      const distance = this.distance(this.drawings[index], at);
      if (distance !== null && distance <= 7 * room) return { index, part: "line" };
    }
    // The inside only once it is selected, so that the candles below can still be dragged.
    const chosen = this.drawings[this.selected];
    if (chosen?.type === "triangle") {
      const pixels = this.pixels(chosen.corners);
      if (pixels && isInside(at, pixels)) return { index: this.selected, part: "line" };
    }
    return null;
  }

  /** The line after the pointer has moved, or null where that is not possible. */
  moved(drawing: Drawing, part: Grip["part"], start: Pixel, now: Pixel): Drawing | null {
    const scale = this.param?.chart.timeScale();
    const startPrice = this.param?.series.coordinateToPrice(start.y) ?? null;
    const nowPrice = this.param?.series.coordinateToPrice(now.y) ?? null;
    const startLogical = scale?.coordinateToLogical(start.x) ?? null;
    const nowLogical = scale?.coordinateToLogical(now.x) ?? null;
    if (startPrice === null || nowPrice === null || startLogical === null || nowLogical === null) return null;
    if (drawing.type === "horizontal") return { ...drawing, price: round(drawing.price + nowPrice - startPrice) };
    const corners = cornersOf(drawing);
    if (part === "line") {
      const shift = ({ time, price }: Point): Point => ({
        time: toTime(this.times, toIndex(this.times, time, this.seconds) + nowLogical - startLogical, this.seconds),
        price: round(price + nowPrice - startPrice),
      });
      return withCorners(drawing, corners.map(shift));
    }
    const point = this.pointAt(now, nowLogical);
    if (!point || corners.some((other, index) => index !== part && samePoint(point, other))) return null;
    return withCorners(
      drawing,
      corners.map((corner, index) => (index === part ? point : corner)),
    );
  }

  pointAt(pixel: Pixel, logical: number): Point | null {
    const price = this.param?.series.coordinateToPrice(pixel.y) ?? null;
    if (price === null || this.times.length === 0) return null;
    return { time: toTime(this.times, Math.round(logical), this.seconds), price: round(price) };
  }

  /** The index of the nearest line within reach, or -1. */
  find(at: Pixel): number {
    let found = -1;
    let nearest = REACH;
    this.drawings.forEach((drawing, index) => {
      const distance = this.distance(drawing, at);
      if (distance !== null && distance <= nearest) {
        nearest = distance;
        found = index;
      }
    });
    return found;
  }

  private distance(drawing: Drawing, at: Pixel): number | null {
    if (drawing.type === "horizontal") {
      const y = this.y(drawing.price);
      return y === null ? null : Math.abs(y - at.y);
    }
    const pixels = this.pixels(cornersOf(drawing));
    if (!pixels) return null;
    return Math.min(...pixels.map((pixel, index) => distanceToSegment(at, pixel, pixels[(index + 1) % pixels.length])));
  }

  private y(price: number): number | null {
    return this.param?.series.priceToCoordinate(price) ?? null;
  }

  private pixel({ time, price }: Point): Pixel | null {
    const scale = this.param?.chart.timeScale();
    const y = this.y(price);
    if (!scale || y === null || this.times.length === 0) return null;
    // The library only knows whole indexes.
    const index = toIndex(this.times, time, this.seconds);
    const whole = Math.floor(index);
    const left = scale.logicalToCoordinate(whole as Logical);
    const right = scale.logicalToCoordinate((whole + 1) as Logical);
    return left === null || right === null ? null : { x: left + (right - left) * (index - whole), y };
  }

  private pixels(points: Point[]): Pixel[] | null {
    const pixels = points.map((point) => this.pixel(point));
    return pixels.every((pixel) => pixel !== null) ? pixels : null;
  }

  private paint(context: CanvasRenderingContext2D, width: number) {
    this.drawings.forEach((drawing, index) => {
      const color = index === this.marked ? ERASE : index === this.selected ? GOLD : INK;
      const size = index === this.selected ? 6 : 3.5;
      if (drawing.type !== "horizontal") return this.shape(context, cornersOf(drawing), color, [], size);
      const y = this.y(drawing.price);
      if (y === null) return;
      stroke(context, [{ x: 0, y }, { x: width, y }], color, []);
      if (index === this.selected) dot(context, { x: width / 2, y }, color, size);
    });
    this.shape(context, this.draft, INK, [6, 4], 3.5);
  }

  /** A dot, a line or a triangle. */
  private shape(context: CanvasRenderingContext2D, points: Point[], color: string, dash: number[], size: number) {
    const pixels = this.pixels(points);
    if (!pixels) return;
    if (pixels.length > 1) stroke(context, pixels, color, dash);
    pixels.forEach((pixel) => dot(context, pixel, color, size));
  }
}

function stroke(context: CanvasRenderingContext2D, [first, ...rest]: Pixel[], color: string, dash: number[]) {
  context.beginPath();
  context.setLineDash(dash);
  context.strokeStyle = color;
  context.lineWidth = 1.75;
  context.moveTo(first.x, first.y);
  rest.forEach(({ x, y }) => context.lineTo(x, y));
  if (rest.length > 1) {
    context.closePath();
    context.globalAlpha = 0.1;
    context.fillStyle = color;
    context.fill();
    context.globalAlpha = 1;
  }
  context.stroke();
  context.setLineDash([]);
}

function dot(context: CanvasRenderingContext2D, { x, y }: Pixel, color: string, size = 3.5) {
  context.beginPath();
  context.fillStyle = color;
  context.arc(x, y, size, 0, Math.PI * 2);
  context.fill();
}

function round(price: number): number {
  return Number(price.toFixed(5));
}
