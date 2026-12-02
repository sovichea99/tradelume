"use client";

import {
  CandlestickSeries,
  createChart,
  CrosshairMode,
  HistogramSeries,
  LineSeries,
  LineStyle,
  TickMarkType,
  type IChartApi,
  type IPriceLine,
  type ISeriesApi,
  type LineData,
  type MouseEventParams,
  type Time,
  type UTCTimestamp,
} from "lightweight-charts";
import { useEffect, useRef } from "react";

import { DrawingLayer } from "@/components/chart/drawing-layer";
import { IctLayer } from "@/components/chart/ict-layer";
import { useLineEditing } from "@/components/chart/use-line-editing";
import type { Candle, PriceUpdate } from "@/lib/api";
import { mergeMinute, toBar, type Bar } from "@/lib/price/bars";
import { cornersOf, isArea, samePoint, type Drawing, type Point, type Tool } from "@/lib/price/drawings";
import { analyze, NOTHING, type Analysis, type IctId } from "@/lib/price/ict";
import { plotsOf, type IndicatorId, type Plot } from "@/lib/price/indicators";
import { cn } from "@/lib/utils";
import { chartColors, type ChartColors } from "@/lib/chart-colors";
import { useTheme } from "@/lib/theme";


type Props = {
  candles: Candle[];
  update: PriceUpdate | null;
  seconds: number;
  timezone: string;
  /** Changes when the chart should show the newest candles again. */
  view: string;
  indicators: IndicatorId[];
  drawings: Drawing[];
  tool: Tool | null;
  onDraw: (drawing: Drawing) => void;
  onErase: (drawing: Drawing) => void;
  selected: Drawing | null;
  onSelect: (drawing: Drawing | null) => void;
  onChange: (before: Drawing, after: Drawing) => void;
  ict: IctId[];
  /** Candles of 15 minutes, for the levels. */
  quarters: Candle[] | undefined;
  /** For the direction. */
  fourHours: Candle[] | undefined;
  onAnalysis: (analysis: Analysis) => void;
  className?: string;
};

const SHAPES = { solid: LineStyle.Solid, dashed: LineStyle.Dashed, dotted: LineStyle.Dotted } as const;
// A hollow look for negative values is not possible, so they are paler. They are also below the line.
type PlotSeries = ISeriesApi<"Line"> | ISeriesApi<"Histogram">;

/** Rising candles are solid, falling candles are hollow, so color is never the only signal. */
export default function CandleChart({ candles, update, seconds, timezone, view, indicators, drawings, tool, onDraw, onErase, selected, onSelect, onChange, ict, quarters, fourHours, onAnalysis, className }: Props) {
  const container = useRef<HTMLDivElement>(null);
  const chart = useRef<IChartApi | null>(null);
  const series = useRef<ISeriesApi<"Candlestick"> | null>(null);
  const ask = useRef<IPriceLine | null>(null);
  const bars = useRef<Bar[]>([]);
  const layer = useRef<DrawingLayer | null>(null);
  const ictLayer = useRef<IctLayer | null>(null);
  const plotted = useRef(new Map<string, PlotSeries>());
  const hovered = useRef<Time | undefined>(undefined);
  const legend = useRef<HTMLUListElement>(null);

  useEffect(() => {
    if (!container.current) return;
    const created = createChart(container.current, {
      autoSize: true,
      layout: { background: { color: "transparent" }, attributionLogo: true, fontFamily: "inherit" },
      timeScale: { timeVisible: true, secondsVisible: false, rightOffset: 4, minBarSpacing: 2 },
      // Normal: the lines follow the pointer instead of jumping to the close of the candle.
      crosshair: { mode: CrosshairMode.Normal },
    });
    chart.current = created;
    series.current = created.addSeries(CandlestickSeries, { downColor: "rgba(0, 0, 0, 0)", title: "Bid" });
    layer.current = new DrawingLayer();
    series.current.attachPrimitive(layer.current);
    ictLayer.current = new IctLayer();
    series.current.attachPrimitive(ictLayer.current);
    const known = plotted.current;
    return () => {
      known.clear();
      layer.current = null;
      ictLayer.current = null;
      created.remove();
      chart.current = null;
      series.current = null;
      ask.current = null;
      bars.current = [];
    };
  }, []);

  // Again for each theme. Canvas layers read the colors while drawing, so they only need to draw again.
  const theme = useTheme();
  useEffect(() => {
    paint(chart.current, series.current, ask.current, chartColors());
    layer.current?.redraw();
    ictLayer.current?.redraw();
  }, [theme]);

  useEffect(() => {
    const daily = seconds >= 86_400;
    // A daily candle is a UTC day, so it must not move to another date.
    const zone = daily ? "UTC" : timezone;
    const format = (options: Intl.DateTimeFormatOptions) => new Intl.DateTimeFormat("en-GB", { timeZone: zone, ...options });
    const year = format({ year: "numeric" });
    const month = format({ month: "short" });
    const day = format({ day: "numeric", month: "short" });
    const time = format({ hour: "2-digit", minute: "2-digit" });
    const full = format({ day: "numeric", month: "short", year: "numeric", ...(daily ? {} : { hour: "2-digit", minute: "2-digit" }) });
    const toDate = (value: Time) => new Date(Number(value) * 1000);
    chart.current?.applyOptions({
      localization: { timeFormatter: (value: Time) => full.format(toDate(value)) },
      timeScale: {
        tickMarkFormatter: (value: Time, type: TickMarkType) => {
          const formatter = { [TickMarkType.Year]: year, [TickMarkType.Month]: month, [TickMarkType.DayOfMonth]: day }[type as number] ?? time;
          return formatter.format(toDate(value));
        },
      },
    });
  }, [timezone, seconds]);

  useEffect(() => {
    bars.current = candles.map(toBar);
    series.current?.setData(bars.current.map((bar) => ({ ...bar, time: bar.time as UTCTimestamp })));
    layer.current?.setTimes(bars.current.map(({ time }) => time), seconds);
  }, [candles, seconds]);

  useEffect(() => {
    layer.current?.setDrawings(drawings);
    layer.current?.select(selected ? drawings.indexOf(selected) : -1);
  }, [drawings, selected]);

  useLineEditing({ container, chart, layer, drawings, enabled: tool === null, onSelect, onChange });

  useEffect(() => {
    const target = chart.current;
    if (!target) return;
    const known = plotted.current;
    const panes = new Map<Plot["pane"], number>([["price", 0]]);
    for (const plot of plotsOf(indicators, bars.current)) {
      if (!panes.has(plot.pane)) panes.set(plot.pane, panes.size);
      const pane = panes.get(plot.pane)!;
      const labels = { title: pane === 0 ? "" : plot.label, priceLineVisible: false, lastValueVisible: pane > 0 };
      const added: PlotSeries =
        plot.shape === "histogram"
          ? target.addSeries(HistogramSeries, { ...labels, title: "", lastValueVisible: false, color: plot.color }, pane)
          : target.addSeries(
              LineSeries,
              {
                ...labels,
                color: plot.color,
                lineWidth: 2,
                lineStyle: SHAPES[plot.shape],
                crosshairMarkerVisible: false,
                ...(plot.pane === "rsi" && { autoscaleInfoProvider: () => ({ priceRange: { minValue: 0, maxValue: 100 } }) }),
              },
              pane,
            );
      if (plot.pane === "rsi") {
        added.priceScale().applyOptions({ scaleMargins: { top: 0.06, bottom: 0.06 } });
        for (const price of [30, 70]) added.createPriceLine({ price, color: chartColors().muted, lineWidth: 1, lineStyle: LineStyle.Dotted, axisLabelVisible: false, title: "" });
      }
      added.setData(plot.values.flatMap((_, index) => pointOf(plot, bars.current, index) ?? []));
      known.set(plot.key, added);
    }
    target.panes().forEach((pane, index) => pane.setStretchFactor(index === 0 ? 3 : 1));
    return () => {
      // The whole chart may be gone already.
      if (chart.current === target) known.forEach((added) => target.removeSeries(added));
      known.clear();
    };
  }, [indicators, candles, theme]);

  // The values below the crosshair, or the newest ones. Written directly, because they follow every move of the mouse.
  useEffect(() => {
    const target = chart.current;
    if (!target || indicators.length === 0) return;
    const onMove = ({ time }: MouseEventParams) => {
      hovered.current = time;
      showValues(legend.current, plotsOf(indicators, bars.current), bars.current, time);
    };
    target.subscribeCrosshairMove(onMove);
    return () => {
      target.unsubscribeCrosshairMove(onMove);
      hovered.current = undefined;
    };
  }, [indicators]);

  useEffect(() => {
    const target = chart.current;
    if (!target || !tool) return;
    let points: Point[] = [];
    const pointOfEvent = ({ point, logical, paneIndex }: MouseEventParams) =>
      point && logical !== undefined && paneIndex === 0 ? (layer.current?.pointAt(point, logical) ?? null) : null;
    const onMove = (event: MouseEventParams) => {
      if (tool === "erase") layer.current?.mark(event.point && event.paneIndex === 0 ? layer.current.find(event.point) : -1);
      else if (points.length > 0) {
        const next = pointOfEvent(event);
        if (!next) layer.current?.setDraft(points);
        else layer.current?.setDraft(tool === "rectangle" ? cornersOf({ type: "rectangle", from: points[0], to: next }) : [...points, next]);
      }
    };
    const onClick = (event: MouseEventParams) => {
      const point = pointOfEvent(event);
      if (!point || !event.point) return;
      if (tool === "erase") {
        const drawing = drawings[layer.current?.find(event.point) ?? -1];
        if (drawing) onErase(drawing);
      } else if (tool === "horizontal") onDraw({ type: "horizontal", price: point.price });
      // A double click is not another point.
      else if (tool === "rectangle" && points.length > 0) {
        if (isArea(points[0], point)) onDraw({ type: "rectangle", from: points[0], to: point });
      } else if (!points.some((other) => samePoint(point, other))) {
        points = [...points, point];
        const [first, second, third] = points;
        if (tool === "trend" && second) onDraw({ type: "trend", from: first, to: second });
        else if (third) onDraw({ type: "triangle", corners: [first, second, third] });
        else layer.current?.setDraft(points);
      }
    };
    target.subscribeCrosshairMove(onMove);
    target.subscribeClick(onClick);
    return () => {
      target.unsubscribeCrosshairMove(onMove);
      target.unsubscribeClick(onClick);
      layer.current?.setDraft([]);
      layer.current?.mark(-1);
    };
  }, [tool, drawings, onDraw, onErase]);

  useEffect(() => {
    const scale = chart.current?.timeScale();
    if (!scale) return;
    const width = container.current?.clientWidth ?? 800;
    scale.applyOptions({ barSpacing: width < 640 ? 7 : 9 });
    scale.scrollToRealTime();
  }, [view]);

  useEffect(() => {
    if (!update?.candle || !series.current) return;
    const last = bars.current.at(-1);
    const bar = mergeMinute(last, toBar(update.candle), seconds);
    if (bar) {
      const started = bar.time !== last?.time;
      bars.current = started ? [...bars.current, bar] : [...bars.current.slice(0, -1), bar];
      series.current.update({ ...bar, time: bar.time as UTCTimestamp });
      if (started) layer.current?.setTimes(bars.current.map(({ time }) => time), seconds);
    }
    if (indicators.length > 0) {
      const plots = plotsOf(indicators, bars.current);
      for (const plot of plots) {
        const point = pointOf(plot, bars.current, bars.current.length - 1);
        if (point) plotted.current.get(plot.key)?.update(point);
      }
      showValues(legend.current, plots, bars.current, hovered.current);
    }
    if (update.ask === null) return;
    const price = Number(update.ask);
    if (ask.current) ask.current.applyOptions({ price });
    else ask.current = series.current.createPriceLine({ price, color: chartColors().hollow, lineWidth: 1, lineStyle: LineStyle.Dotted, axisLabelVisible: true, title: "Ask" });
  }, [update, candles, seconds, indicators]);

  // Again for each new candle, when the one before is closed.
  const newest = update?.candle ? Math.floor(Date.parse(update.candle.time) / 1000 / seconds) : 0;
  useEffect(() => {
    const analysis = ict.length === 0 ? NOTHING : analyze(bars.current, seconds, (quarters ?? []).map(toBar), (fourHours ?? []).map(toBar), Date.now() / 1000);
    ictLayer.current?.set(analysis, ict, bars.current.map(({ time }) => time), seconds);
    onAnalysis(analysis);
  }, [candles, quarters, fourHours, seconds, ict, newest, onAnalysis]);
  useEffect(() => () => onAnalysis(NOTHING), [onAnalysis]);

  return (
    <div className={cn("relative isolate", className)}>
      <div ref={container} className={cn("size-full data-grip:[&_canvas]:cursor-grab!", tool && "[&_canvas]:cursor-crosshair!")} />
      <ul ref={legend} aria-label="Indicators on the chart" className="pointer-events-none absolute top-1 left-1 z-10 flex max-w-[70%] flex-wrap gap-x-4 gap-y-0.5 text-xs empty:hidden">
        {plotsOf(indicators, []).map(({ key, label, color, shape }) => (
          <li key={key} className="flex items-center gap-1.5 rounded bg-background/60 px-1">
            <span aria-hidden className="w-4 border-t-2" style={{ borderColor: color, borderTopWidth: shape === "histogram" ? 8 : 2, borderStyle: shape === "histogram" ? "solid" : shape }} />
            {label}
            <span data-plot={key} className="font-mono tabular-nums" />
          </li>
        ))}
      </ul>
    </div>
  );
}

function pointOf(plot: Plot, bars: Bar[], index: number): LineData<UTCTimestamp> | null {
  const value = plot.values[index] ?? null;
  if (value === null) return null;
  const point = { time: bars[index].time as UTCTimestamp, value };
  return plot.shape === "histogram" && value < 0 ? { ...point, color: chartColors().pale } : point;
}

/** Those of the newest candle, if there is none at that time. */
function showValues(legend: HTMLElement | null, plots: Plot[], bars: Bar[], time: Time | undefined) {
  const index = bars.findLastIndex((bar) => bar.time === time);
  for (const { key, values } of plots) {
    const target = legend?.querySelector(`[data-plot="${key}"]`);
    if (target) target.textContent = values.at(index)?.toFixed(2) ?? "—";
  }
}

function paint(chart: IChartApi | null, series: ISeriesApi<"Candlestick"> | null, ask: IPriceLine | null, colors: ChartColors) {
  const { gold, hollow, muted, line, label } = colors;
  chart?.applyOptions({
    layout: { textColor: muted, panes: { separatorColor: line, separatorHoverColor: colors.silverBullet } },
    grid: { vertLines: { color: line }, horzLines: { color: line } },
    rightPriceScale: { borderColor: line },
    timeScale: { borderColor: line },
    crosshair: { vertLine: { labelBackgroundColor: label }, horzLine: { labelBackgroundColor: label } },
  });
  series?.applyOptions({ upColor: gold, borderUpColor: gold, wickUpColor: gold, borderDownColor: hollow, wickDownColor: hollow, priceLineColor: gold });
  ask?.applyOptions({ color: hollow });
}
