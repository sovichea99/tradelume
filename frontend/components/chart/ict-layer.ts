import type { IPrimitivePaneView, ISeriesPrimitive, Logical, SeriesAttachedParameter, Time } from "lightweight-charts";

import { toIndex } from "@/lib/price/drawings";
import { NOTHING, type Analysis, type IctId } from "@/lib/price/ict";

const BULL = "#5fd6a4";
const BEAR = "#ff9c94";
const GOLD = "#eac15a";
const MUTED = "#b9c9be";
const OPEN_GAPS = 8;
const SHIFTS = 12;
const SETUPS = 3;

type Draw = (context: CanvasRenderingContext2D, size: { width: number; height: number }) => void;

/** ICT patterns. Areas lie behind the candles, lines and names in front. The direction is always written, too. */
export class IctLayer implements ISeriesPrimitive<Time> {
  private param: SeriesAttachedParameter<Time> | null = null;
  private analysis: Analysis = NOTHING;
  private shown: IctId[] = [];
  private times: number[] = [];
  private seconds = 60;
  private readonly views: IPrimitivePaneView[] = [this.view("bottom", (context, size) => this.areas(context, size)), this.view("top", (context, size) => this.lines(context, size))];

  attached(param: SeriesAttachedParameter<Time>) {
    this.param = param;
  }

  detached() {
    this.param = null;
  }

  paneViews() {
    return this.views;
  }

  set(analysis: Analysis, shown: IctId[], times: number[], seconds: number) {
    this.analysis = analysis;
    this.shown = shown;
    this.times = times;
    this.seconds = seconds;
    this.param?.requestUpdate();
  }

  private view(zOrder: "bottom" | "top", draw: Draw): IPrimitivePaneView {
    return {
      zOrder: () => zOrder,
      renderer: () => ({ draw: (target) => target.useMediaCoordinateSpace(({ context, mediaSize }) => this.times.length > 0 && draw(context, mediaSize)) }),
    };
  }

  private x(time: number): number {
    const scale = this.param?.chart.timeScale();
    const index = toIndex(this.times, time, this.seconds);
    const whole = Math.floor(index);
    const left = scale?.logicalToCoordinate(whole as Logical) ?? -1;
    const right = scale?.logicalToCoordinate((whole + 1) as Logical) ?? -1;
    return left + (right - left) * (index - whole);
  }

  private y(price: number): number {
    return this.param?.series.priceToCoordinate(price) ?? -100;
  }

  private areas(context: CanvasRenderingContext2D, { width, height }: { width: number; height: number }) {
    if (this.shown.includes("sessions")) {
      for (const { name, from, to } of this.analysis.sessions) {
        const left = this.x(from);
        const right = this.x(to);
        if (right < 0 || left > width) continue;
        context.fillStyle = name === "Silver Bullet" ? "rgba(234, 193, 90, 0.12)" : "rgba(200, 230, 210, 0.06)";
        context.fillRect(left, 0, right - left, height);
        if (right - left > 44) text(context, name, Math.max(left, 0) + 5, height - 8, MUTED);
      }
    }
    if (this.shown.includes("fvg")) {
      for (const { bull, top, bottom, from } of this.analysis.gaps.filter(({ filledAt }) => filledAt === null).slice(-OPEN_GAPS)) {
        this.box(context, from, width, top, bottom, bull ? BULL : BEAR, 0.16);
      }
    }
  }

  private lines(context: CanvasRenderingContext2D, { width }: { width: number }) {
    const { levels, sweeps, gaps, shifts, setups } = this.analysis;
    if (this.shown.includes("fvg")) {
      for (const { bull, top, from } of gaps.filter(({ filledAt }) => filledAt === null).slice(-OPEN_GAPS)) {
        text(context, bull ? "FVG +" : "FVG −", Math.max(this.x(from), 0) + 4, this.y(top) - 4, bull ? BULL : BEAR);
      }
    }
    if (this.shown.includes("levels")) {
      for (const { name, high, price, from } of levels.filter(({ until }) => until === Infinity)) {
        const left = Math.max(this.x(from), 0);
        line(context, left, this.y(price), width, this.y(price), MUTED, [6, 4]);
        // Highs above their line and lows below, so that two close levels stay readable.
        text(context, name, left + 4, this.y(price) + (high ? -4 : 13), MUTED);
      }
      for (const { level, bull, extreme, at } of sweeps) {
        const color = bull ? BULL : BEAR;
        line(context, Math.max(this.x(level.from), 0), this.y(level.price), this.x(at), this.y(level.price), color, [2, 3]);
        text(context, `Sweep ${level.name}`, this.x(at), this.y(extreme) + (bull ? 14 : -6), color, "center");
      }
    }
    if (this.shown.includes("mss")) {
      for (const { bull, price, from, at } of shifts.slice(-SHIFTS)) {
        const color = bull ? BULL : BEAR;
        line(context, this.x(from), this.y(price), this.x(at), this.y(price), color, []);
        text(context, bull ? "MSS +" : "MSS −", (this.x(from) + this.x(at)) / 2, this.y(price) + (bull ? -4 : 13), color, "center");
      }
    }
    if (this.shown.includes("setup")) {
      for (const { bull, gap, sweep, extreme, state } of setups.slice(-SETUPS)) {
        const left = this.x(gap.from);
        const right = this.x(gap.at + 12 * this.seconds);
        context.globalAlpha = state === "failed" ? 0.55 : 1;
        this.box(context, gap.from, right, gap.top, gap.bottom, GOLD, 0.2);
        context.strokeStyle = GOLD;
        context.lineWidth = 1.5;
        context.strokeRect(left, this.y(gap.top), right - left, this.y(gap.bottom) - this.y(gap.top));
        line(context, this.x(sweep.at), this.y(extreme), right, this.y(extreme), GOLD, [2, 3]);
        text(context, `${bull ? "Bullish" : "Bearish"} setup${state === "failed" ? ", failed" : ""}`, left, bull ? this.y(gap.bottom) + 14 : this.y(gap.top) - 6, GOLD);
        context.globalAlpha = 1;
      }
    }
  }

  private box(context: CanvasRenderingContext2D, from: number, right: number, top: number, bottom: number, color: string, alpha: number) {
    const before = context.globalAlpha;
    context.globalAlpha = before * alpha;
    context.fillStyle = color;
    const left = Math.max(this.x(from), 0);
    context.fillRect(left, this.y(top), right - left, this.y(bottom) - this.y(top));
    context.globalAlpha = before;
  }
}

function line(context: CanvasRenderingContext2D, fromX: number, fromY: number, toX: number, toY: number, color: string, dash: number[]) {
  context.beginPath();
  context.setLineDash(dash);
  context.strokeStyle = color;
  context.lineWidth = 1.25;
  context.moveTo(fromX, fromY);
  context.lineTo(toX, toY);
  context.stroke();
  context.setLineDash([]);
}

function text(context: CanvasRenderingContext2D, value: string, x: number, y: number, color: string, align: CanvasTextAlign = "left") {
  context.font = "600 11px sans-serif";
  context.textAlign = align;
  // Readable on candles, too.
  context.strokeStyle = "rgba(8, 28, 20, 0.85)";
  context.lineWidth = 3;
  context.lineJoin = "round";
  context.strokeText(value, x, y);
  context.fillStyle = color;
  context.fillText(value, x, y);
  context.textAlign = "left";
}
