import type { IPrimitivePaneView, ISeriesPrimitive, Logical, SeriesAttachedParameter, Time } from "lightweight-charts";

import { chartColors } from "@/lib/chart-colors";
import { toIndex } from "@/lib/price/drawings";
import { currentSetups, isSwing, NOTHING, type Analysis, type IctId } from "@/lib/price/ict";

const OPEN_GAPS = 8;
const SHIFTS = 6;
const SWEEPS = 4;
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

  redraw() {
    this.param?.requestUpdate();
  }

  private areas(context: CanvasRenderingContext2D, { width, height }: { width: number; height: number }) {
    const { bull: BULL, bear: BEAR, muted: MUTED, session, silverBullet } = chartColors();
    if (this.shown.includes("sessions")) {
      for (const { name, from, to } of this.analysis.sessions) {
        const left = this.x(from);
        const right = this.x(to);
        if (right < 0 || left > width) continue;
        context.fillStyle = name === "Silver Bullet" ? silverBullet : session;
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
    const { bull: BULL, bear: BEAR, gold: GOLD, muted: MUTED } = chartColors();
    const { levels, sweeps, gaps, shifts } = this.analysis;
    const setups = currentSetups(this.analysis);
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
      // Key levels always; swings only the newest few, without a name, as they are many.
      const recent = new Set(sweeps.filter(({ level }) => isSwing(level)).slice(-SWEEPS));
      for (const sweep of sweeps) {
        const { level, bull, extreme, at } = sweep;
        if (isSwing(level) && !recent.has(sweep)) continue;
        const color = bull ? BULL : BEAR;
        line(context, Math.max(this.x(level.from), 0), this.y(level.price), this.x(at), this.y(level.price), color, [2, 3]);
        if (isSwing(level)) {
          text(context, "×", this.x(at), this.y(extreme) + (bull ? 12 : -4), color, "center");
          continue;
        }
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
      const newest = setups.at(-1);
      for (const setup of setups.slice(-SETUPS)) {
        const { bull, sweep, gap, entry, stop, target, endedAt, at } = setup;
        const left = this.x(gap.from);
        const until = this.x((endedAt ?? at + 12 * this.seconds) + this.seconds);
        const right = endedAt === null ? Math.max(until, width) : until;
        context.globalAlpha = setup === newest && endedAt === null ? 1 : 0.5;
        this.box(context, gap.from, right, gap.top, gap.bottom, GOLD, 0.2);
        line(context, left, this.y(entry), right, this.y(entry), GOLD, []);
        line(context, left, this.y(stop), right, this.y(stop), BEAR, [6, 3]);
        line(context, left, this.y(target), right, this.y(target), BULL, [6, 3]);
        const name = `${bull ? "Buy" : "Sell"}${isSwing(sweep.level) ? " (swing)" : ""}`;
        text(context, `${name} ${entry.toFixed(2)}`, left + 4, this.y(entry) + (bull ? -5 : 13), GOLD);
        text(context, `Stop ${stop.toFixed(2)}`, left + 4, this.y(stop) + (bull ? 13 : -5), BEAR);
        text(context, `Target ${target.toFixed(2)}`, left + 4, this.y(target) + (bull ? -5 : 13), BULL);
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
  context.strokeStyle = chartColors().halo;
  context.lineWidth = 3;
  context.lineJoin = "round";
  context.strokeText(value, x, y);
  context.fillStyle = color;
  context.fillText(value, x, y);
  context.textAlign = "left";
}
