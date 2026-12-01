import type {
  IPrimitivePaneRenderer,
  IPrimitivePaneView,
  ISeriesPrimitive,
  ISeriesPrimitiveAxisView,
  Logical,
  SeriesAttachedParameter,
  Time,
} from "lightweight-charts";

import { distanceToSegment, toIndex, toTime, type Drawing, type Pixel, type Point } from "@/lib/price/drawings";

const INK = "#eef6f0";
const ERASE = "#ff9c94";
const GOLD = "#eac15a";
const REACH = 10;

/** The part of a line that the pointer holds. */
export type Grip = { index: number; part: "from" | "to" | "line" };

/** Draws the user's lines on the price pane. They keep their time and price, so they move with the candles. */
export class DrawingLayer implements ISeriesPrimitive<Time> {
  private param: SeriesAttachedParameter<Time> | null = null;
  private drawings: Drawing[] = [];
  private times: number[] = [];
  private seconds = 60;
  private start: Point | null = null;
  private end: Point | null = null;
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

  /** The line that is being drawn. */
  setDraft(start: Point | null, end: Point | null = null) {
    this.start = start;
    this.end = end;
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
      const drawing = this.drawings[index];
      if (drawing.type !== "trend") continue;
      const ends = (["from", "to"] as const).map((part) => {
        const pixel = this.pixel(drawing[part]);
        return { part, distance: pixel ? Math.hypot(at.x - pixel.x, at.y - pixel.y) : Infinity };
      });
      const nearest = ends[0].distance <= ends[1].distance ? ends[0] : ends[1];
      if (nearest.distance <= REACH * room) return { index, part: nearest.part };
    }
    for (const index of order) {
      const distance = this.distance(this.drawings[index], at);
      if (distance !== null && distance <= 7 * room) return { index, part: "line" };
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
    if (part === "line") {
      const shift = ({ time, price }: Point): Point => ({
        time: toTime(this.times, toIndex(this.times, time, this.seconds) + nowLogical - startLogical, this.seconds),
        price: round(price + nowPrice - startPrice),
      });
      return { ...drawing, from: shift(drawing.from), to: shift(drawing.to) };
    }
    const point = this.pointAt(now, nowLogical);
    const other = drawing[part === "from" ? "to" : "from"];
    if (!point || (point.time === other.time && point.price === other.price)) return null;
    return { ...drawing, [part]: point };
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
    const from = this.pixel(drawing.from);
    const to = this.pixel(drawing.to);
    return from && to ? distanceToSegment(at, from, to) : null;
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

  private paint(context: CanvasRenderingContext2D, width: number) {
    this.drawings.forEach((drawing, index) => {
      const color = index === this.marked ? ERASE : index === this.selected ? GOLD : INK;
      const size = index === this.selected ? 6 : 3.5;
      if (drawing.type === "trend") return this.segment(context, drawing.from, drawing.to, color, [], size);
      const y = this.y(drawing.price);
      if (y === null) return;
      stroke(context, { x: 0, y }, { x: width, y }, color, []);
      if (index === this.selected) dot(context, { x: width / 2, y }, color, size);
    });
    if (!this.start) return;
    if (this.end) this.segment(context, this.start, this.end, INK, [6, 4]);
    else {
      const pixel = this.pixel(this.start);
      if (pixel) dot(context, pixel, INK);
    }
  }

  private segment(context: CanvasRenderingContext2D, from: Point, to: Point, color: string, dash: number[] = [], size = 3.5) {
    const a = this.pixel(from);
    const b = this.pixel(to);
    if (!a || !b) return;
    stroke(context, a, b, color, dash);
    dot(context, a, color, size);
    dot(context, b, color, size);
  }
}

function stroke(context: CanvasRenderingContext2D, from: Pixel, to: Pixel, color: string, dash: number[]) {
  context.beginPath();
  context.setLineDash(dash);
  context.strokeStyle = color;
  context.lineWidth = 1.75;
  context.moveTo(from.x, from.y);
  context.lineTo(to.x, to.y);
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
