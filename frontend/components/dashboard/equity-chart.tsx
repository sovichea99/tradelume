"use client";

import { AreaSeries, createChart, type Time, type UTCTimestamp } from "lightweight-charts";
import { useEffect, useRef, useState } from "react";

import { UNIT } from "@/lib/accounts/labels";
import type { EquityCurve } from "@/lib/api";
import { formatMoney, roundToCents } from "@/lib/format";
import { chartColors } from "@/lib/chart-colors";
import { useTheme } from "@/lib/theme";
import { formatDateTime } from "@/lib/time";

type Shown = { text: string; equity: string };

/** One step for every closed trade. */
export default function EquityChart({ curve, timezone }: { curve: EquityCurve; timezone: string }) {
  const container = useRef<HTMLDivElement>(null);
  const [pointed, setPointed] = useState<Shown | null>(null);
  const last = curve.points.at(-1);
  // The chart is made again in the colors of another theme.
  const theme = useTheme();
  const shown = pointed ?? (last ? { text: formatDateTime(last.time, timezone), equity: last.equity } : null);

  useEffect(() => {
    if (!container.current || curve.points.length === 0) return;
    // The chart needs a different second for every point. Of trades that closed together, the last one counts.
    const bySecond = new Map(curve.points.map(({ time, equity }) => [Math.floor(Date.parse(time) / 1000), { time, equity }]));
    const start = Math.floor(Date.parse(curve.points[0].time) / 1000) - 1;
    const short = new Intl.DateTimeFormat("en-GB", { timeZone: timezone, day: "numeric", month: "short", year: "2-digit" });
    const label = (value: Time) => (Number(value) === start ? "Start" : short.format(new Date(Number(value) * 1000)));
    const { line, muted, label: labelColor, gold, goldFill, goldClear, hollow } = chartColors();

    const chart = createChart(container.current, {
      autoSize: true,
      layout: { background: { color: "transparent" }, textColor: muted, attributionLogo: true, fontFamily: "inherit" },
      grid: { vertLines: { visible: false }, horzLines: { color: line } },
      rightPriceScale: { borderVisible: false },
      timeScale: { borderColor: line, fixLeftEdge: true, fixRightEdge: true, tickMarkFormatter: label },
      localization: { timeFormatter: label },
      crosshair: { vertLine: { labelBackgroundColor: labelColor }, horzLine: { visible: false, labelVisible: false } },
      // The page scrolls, not the chart.
      handleScroll: false,
      handleScale: false,
    });
    const series = chart.addSeries(AreaSeries, {
      lineColor: gold,
      topColor: goldFill,
      bottomColor: goldClear,
      lineWidth: 2,
      priceLineVisible: false,
    });
    series.setData([
      { time: start as UTCTimestamp, value: Number(curve.startBalance) },
      ...[...bySecond].map(([time, { equity }]) => ({ time: time as UTCTimestamp, value: Number(equity) })),
    ]);
    series.createPriceLine({ price: Number(curve.startBalance), color: hollow, lineWidth: 1, lineStyle: 1, axisLabelVisible: false, title: "Start" });
    chart.timeScale().fitContent();
    chart.subscribeCrosshairMove(({ time }) => {
      if (time === undefined) setPointed(null);
      else if (Number(time) === start) setPointed({ text: "Start", equity: curve.startBalance });
      else {
        const point = bySecond.get(Number(time));
        setPointed(point ? { text: formatDateTime(point.time, timezone), equity: point.equity } : null);
      }
    });
    return () => {
      chart.remove();
      setPointed(null);
    };
  }, [curve, timezone, theme]);

  return (
    <div className="flex flex-col gap-2">
      <p className="flex flex-wrap items-baseline gap-x-3">
        <span className="font-mono text-2xl font-medium tabular-nums">
          {shown && formatMoney(roundToCents(shown.equity))} <span className="text-sm text-muted-foreground">{UNIT[curve.currency]}</span>
        </span>
        <span className="text-sm text-muted-foreground">{shown?.text}</span>
      </p>
      <div
        ref={container}
        role="img"
        aria-label={`Equity curve from ${formatMoney(roundToCents(curve.startBalance))} to ${last ? formatMoney(roundToCents(last.equity)) : ""} ${UNIT[curve.currency]}`}
        className="h-64 w-full sm:h-80"
      />
    </div>
  );
}
