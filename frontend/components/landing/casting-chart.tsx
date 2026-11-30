"use client";

import { Pause, Play } from "lucide-react";
import { useEffect, useRef, useState, useSyncExternalStore } from "react";

import { Button } from "@/components/ui/button";
import { createHistory, createRandom, openCandle, tick, type Candle } from "@/lib/simulated-candles";

const CANDLE_MS = 3200;
const TICK_MS = 140;
const COOLING_MS = 4200;
const POUR_MS = 700;
const HISTORY = 80;
const REDUCED_MOTION = "(prefers-reduced-motion: reduce)";

function subscribeReducedMotion(onChange: () => void) {
  const query = window.matchMedia(REDUCED_MOTION);
  query.addEventListener("change", onChange);
  return () => query.removeEventListener("change", onChange);
}

type Scene = { candles: Candle[]; clock: number; sinceTick: number; low: number; high: number; random: () => number };

function createScene(): Scene {
  const random = createRandom(41);
  const candles = createHistory(HISTORY, random);
  return { candles, clock: CANDLE_MS * 0.7, sinceTick: 0, low: 0, high: 0, random };
}

/** Candles are poured as molten gold and cool into bars. Rising bars are solid, falling bars are hollow. */
export function CastingChart() {
  const canvasRef = useRef<HTMLCanvasElement>(null);
  const priceRef = useRef<HTMLSpanElement>(null);
  const sceneRef = useRef<Scene | null>(null);
  const reducedMotion = useSyncExternalStore(
    subscribeReducedMotion,
    () => window.matchMedia(REDUCED_MOTION).matches,
    () => false,
  );
  const [choice, setChoice] = useState<boolean | null>(null);
  const playing = choice ?? !reducedMotion;

  useEffect(() => {
    const canvas = canvasRef.current;
    const context = canvas?.getContext("2d");
    if (!canvas || !context) return;

    const scene = (sceneRef.current ??= createScene());
    const scheme = window.matchMedia("(prefers-color-scheme: dark)");
    let colors = readColors(canvas);
    let pointer: number | null = null;
    let frame = 0;
    let previous: number | null = null;
    let visible = true;

    const paint = () => {
      draw(context, canvas.clientWidth, canvas.clientHeight, scene, colors, pointer);
      if (priceRef.current) priceRef.current.textContent = scene.candles[scene.candles.length - 1].close.toFixed(2);
    };
    const step = (now: number) => {
      // A long gap means the tab was in the background. Do not catch up.
      advance(scene, Math.min(now - (previous ?? now), 50));
      previous = now;
      paint();
      frame = requestAnimationFrame(step);
    };
    const restart = () => {
      cancelAnimationFrame(frame);
      previous = null;
      if (playing && visible) frame = requestAnimationFrame(step);
      else paint();
    };
    const resize = new ResizeObserver(() => {
      const ratio = Math.min(window.devicePixelRatio, 2);
      canvas.width = Math.round(canvas.clientWidth * ratio);
      canvas.height = Math.round(canvas.clientHeight * ratio);
      context.setTransform(ratio, 0, 0, ratio, 0, 0);
      scene.low = scene.high = 0;
      paint();
    });
    const intersection = new IntersectionObserver(([entry]) => {
      visible = entry.isIntersecting;
      restart();
    });
    const onScheme = () => {
      colors = readColors(canvas);
      paint();
    };
    const onMove = (event: PointerEvent) => {
      pointer = event.offsetX;
      if (!playing) paint();
    };
    const onLeave = () => {
      pointer = null;
      if (!playing) paint();
    };

    resize.observe(canvas);
    intersection.observe(canvas);
    scheme.addEventListener("change", onScheme);
    canvas.addEventListener("pointermove", onMove);
    canvas.addEventListener("pointerleave", onLeave);
    restart();
    return () => {
      cancelAnimationFrame(frame);
      resize.disconnect();
      intersection.disconnect();
      scheme.removeEventListener("change", onScheme);
      canvas.removeEventListener("pointermove", onMove);
      canvas.removeEventListener("pointerleave", onLeave);
    };
  }, [playing]);

  return (
    <figure className="flex flex-col">
      <figcaption className="flex items-end justify-between gap-4 border-b pb-3">
        <div className="flex flex-wrap items-baseline gap-x-4 gap-y-1">
          <span className="font-mono text-sm text-muted-foreground">XAU/USD</span>
          <span ref={priceRef} aria-hidden className="font-mono text-3xl font-medium tabular-nums sm:text-4xl">
            2650.00
          </span>
          <span className="text-sm text-muted-foreground">Simulated prices</span>
        </div>
        <Button variant="outline" size="icon-lg" onClick={() => setChoice(!playing)} aria-label={playing ? "Pause animation" : "Play animation"}>
          {playing ? <Pause /> : <Play />}
        </Button>
      </figcaption>
      <canvas
        ref={canvasRef}
        role="img"
        aria-label="Animated example of a gold price chart. Each candle is poured as molten gold and cools into a bar: solid if the price rose, hollow if it fell."
        className="h-72 w-full touch-pan-y cursor-crosshair sm:h-96"
      />
    </figure>
  );
}

function advance(scene: Scene, elapsed: number) {
  scene.clock += elapsed;
  scene.sinceTick += elapsed;
  const last = scene.candles.length - 1;
  if (scene.clock >= CANDLE_MS) {
    scene.clock -= CANDLE_MS;
    scene.sinceTick = 0;
    scene.candles.push(openCandle(scene.candles[last].close));
    scene.candles.shift();
  } else if (scene.sinceTick >= TICK_MS) {
    scene.sinceTick = 0;
    scene.candles[last] = tick(scene.candles[last], scene.random);
  }
}

type Colors = Record<"background" | "foreground" | "muted" | "border" | "gold" | "molten" | "font", string>;

function readColors(element: HTMLElement): Colors {
  const style = getComputedStyle(element);
  const read = (name: string) => style.getPropertyValue(name).trim();
  return {
    background: read("--background"),
    foreground: read("--foreground"),
    muted: read("--muted-foreground"),
    border: read("--border"),
    gold: read("--gold"),
    molten: read("--molten"),
    font: read("--font-geist-mono") || "monospace",
  };
}

function draw(context: CanvasRenderingContext2D, width: number, height: number, scene: Scene, colors: Colors, pointer: number | null) {
  if (!width || !height) return;
  const axis = 64;
  const top = 34;
  const bottom = 14;
  const plot = width - axis;
  const step = width < 640 ? 18 : 24;
  const body = step * 0.62;
  const count = Math.min(Math.ceil(plot / step) + 1, scene.candles.length);
  const shown = scene.candles.slice(-count);
  const progress = scene.clock / CANDLE_MS;

  // The price range follows the candles smoothly.
  const low = Math.min(...shown.map((candle) => candle.low)) - 0.6;
  const high = Math.max(...shown.map((candle) => candle.high)) + 0.6;
  scene.low = scene.high ? scene.low + (low - scene.low) * 0.06 : low;
  scene.high = scene.high ? scene.high + (high - scene.high) * 0.06 : high;
  const y = (price: number) => top + ((scene.high - price) / (scene.high - scene.low)) * (height - top - bottom);
  // A new candle slides in from the right while it is being poured.
  const slide = (1 - Math.min(scene.clock / POUR_MS, 1)) ** 3 * step;
  const x = (index: number) => plot - step * 0.9 - (count - 1 - index) * step + slide;

  context.clearRect(0, 0, width, height);
  context.font = `11px ${colors.font}`;
  context.textBaseline = "middle";
  context.lineWidth = 1;

  const spacing = [1, 2, 5, 10, 20].find((value) => (scene.high - scene.low) / value <= 6) ?? 50;
  for (let price = Math.ceil(scene.low / spacing) * spacing; price <= scene.high; price += spacing) {
    const line = Math.round(y(price)) + 0.5;
    context.strokeStyle = colors.border;
    context.globalAlpha = 0.7;
    context.beginPath();
    context.moveTo(0, line);
    context.lineTo(plot, line);
    context.stroke();
    context.globalAlpha = 1;
    context.fillStyle = colors.muted;
    context.fillText(price.toFixed(2), plot + 10, line);
  }

  context.save();
  context.beginPath();
  context.rect(0, 0, plot, height);
  context.clip();
  shown.forEach((candle, index) => {
    const isLast = index === count - 1;
    const age = (count - 2 - index) * CANDLE_MS + scene.clock;
    const heat = isLast ? 1 : Math.max(0, 1 - age / COOLING_MS);
    drawBar(context, candle, x(index), body, y, heat, colors);
  });

  // The stream that pours the new bar.
  if (scene.clock < POUR_MS) {
    const pour = scene.clock / POUR_MS;
    const target = y(shown[count - 1].close);
    const from = target * Math.max(0, pour * 2 - 1);
    const to = target * Math.min(1, pour * 2);
    const center = x(count - 1);
    const gradient = context.createLinearGradient(0, from, 0, Math.max(to, from + 1));
    gradient.addColorStop(0, colors.molten.replace(")", " / 0)"));
    gradient.addColorStop(1, colors.molten);
    context.fillStyle = gradient;
    context.shadowColor = colors.molten;
    context.shadowBlur = 14;
    context.fillRect(center - 1.5, from, 3, to - from);
    context.shadowBlur = 0;
  }
  context.restore();

  const last = shown[count - 1];
  const priceLine = Math.round(y(last.close)) + 0.5;
  context.strokeStyle = colors.molten;
  context.setLineDash([2, 4]);
  context.beginPath();
  context.moveTo(0, priceLine);
  context.lineTo(plot, priceLine);
  context.stroke();
  context.setLineDash([]);
  context.fillStyle = colors.foreground;
  context.fillRect(plot + 2, priceLine - 10, axis - 2, 20);
  // The remaining heat of the open candle: its time until it closes.
  context.fillStyle = colors.molten;
  context.fillRect(plot + 2, priceLine + 8, (axis - 2) * (1 - progress), 2);
  context.fillStyle = colors.background;
  context.fillText(last.close.toFixed(2), plot + 10, priceLine);

  if (pointer !== null && pointer < plot) {
    const index = Math.max(0, Math.min(count - 1, count - 1 - Math.round((plot - step * 0.9 + slide - pointer) / step)));
    const candle = shown[index];
    const center = Math.round(x(index)) + 0.5;
    context.strokeStyle = colors.muted;
    context.beginPath();
    context.moveTo(center, top - 12);
    context.lineTo(center, height);
    context.stroke();
    context.fillStyle = colors.foreground;
    context.fillText(
      `O ${candle.open.toFixed(2)}  H ${candle.high.toFixed(2)}  L ${candle.low.toFixed(2)}  C ${candle.close.toFixed(2)}`,
      0,
      14,
    );
  }
}

function drawBar(context: CanvasRenderingContext2D, candle: Candle, center: number, width: number, y: (price: number) => number, heat: number, colors: Colors) {
  const rising = candle.close >= candle.open;
  const top = y(Math.max(candle.open, candle.close));
  const height = Math.max(2, y(Math.min(candle.open, candle.close)) - top);
  const left = center - width / 2;

  context.strokeStyle = rising ? colors.gold : colors.muted;
  context.lineWidth = 1.25;
  context.beginPath();
  context.moveTo(center, y(candle.high));
  context.lineTo(center, top);
  context.moveTo(center, top + height);
  context.lineTo(center, y(candle.low));
  context.stroke();

  // A bar of bullion is wider at the base.
  const inset = Math.min(2, height / 4);
  const path = new Path2D();
  path.moveTo(left + inset, top);
  path.lineTo(left + width - inset, top);
  path.lineTo(left + width, top + height);
  path.lineTo(left, top + height);
  path.closePath();

  if (rising) {
    context.fillStyle = colors.gold;
    context.fill(path);
  } else {
    context.fillStyle = colors.background;
    context.fill(path);
    context.stroke(path);
  }
  if (heat > 0) {
    context.save();
    context.globalAlpha = heat;
    context.fillStyle = colors.molten;
    context.shadowColor = colors.molten;
    context.shadowBlur = 22 * heat;
    context.fill(path);
    context.restore();
  }
  context.lineWidth = 1;
}
