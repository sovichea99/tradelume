"use client";

import {
  CandlestickSeries,
  createChart,
  LineStyle,
  TickMarkType,
  type IChartApi,
  type IPriceLine,
  type ISeriesApi,
  type Time,
  type UTCTimestamp,
} from "lightweight-charts";
import { useEffect, useRef } from "react";

import type { Candle, PriceUpdate } from "@/lib/api";
import { mergeMinute, toBar, type Bar } from "@/lib/price/bars";

// The library needs colors it can parse itself. These are the tokens of app/globals.css.
const GOLD = "#eac15a";
const HOLLOW = "#c3cfc7";
const MUTED = "#b9c9be";
const LINE = "rgba(200, 230, 210, 0.1)";

type Props = {
  candles: Candle[];
  update: PriceUpdate | null;
  seconds: number;
  timezone: string;
  /** Changes when the chart should show the newest candles again. */
  view: string;
};

/** Rising candles are solid, falling candles are hollow, so color is never the only signal. */
export default function CandleChart({ candles, update, seconds, timezone, view }: Props) {
  const container = useRef<HTMLDivElement>(null);
  const chart = useRef<IChartApi | null>(null);
  const series = useRef<ISeriesApi<"Candlestick"> | null>(null);
  const ask = useRef<IPriceLine | null>(null);
  const last = useRef<Bar | undefined>(undefined);

  useEffect(() => {
    if (!container.current) return;
    const created = createChart(container.current, {
      autoSize: true,
      layout: { background: { color: "transparent" }, textColor: MUTED, attributionLogo: true, fontFamily: "inherit" },
      grid: { vertLines: { color: LINE }, horzLines: { color: LINE } },
      rightPriceScale: { borderColor: LINE },
      timeScale: { borderColor: LINE, timeVisible: true, secondsVisible: false, rightOffset: 4, minBarSpacing: 2 },
      crosshair: { vertLine: { labelBackgroundColor: "#17503a" }, horzLine: { labelBackgroundColor: "#17503a" } },
    });
    chart.current = created;
    series.current = created.addSeries(CandlestickSeries, {
      upColor: GOLD,
      borderUpColor: GOLD,
      wickUpColor: GOLD,
      downColor: "rgba(0, 0, 0, 0)",
      borderDownColor: HOLLOW,
      wickDownColor: HOLLOW,
      priceLineColor: GOLD,
      title: "Bid",
    });
    return () => {
      created.remove();
      chart.current = null;
      series.current = null;
      ask.current = null;
      last.current = undefined;
    };
  }, []);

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
    const bars = candles.map(toBar);
    last.current = bars.at(-1);
    series.current?.setData(bars.map((bar) => ({ ...bar, time: bar.time as UTCTimestamp })));
  }, [candles]);

  useEffect(() => {
    const scale = chart.current?.timeScale();
    if (!scale) return;
    const width = container.current?.clientWidth ?? 800;
    scale.applyOptions({ barSpacing: width < 640 ? 7 : 9 });
    scale.scrollToRealTime();
  }, [view]);

  useEffect(() => {
    if (!update?.candle || !series.current) return;
    const bar = mergeMinute(last.current, toBar(update.candle), seconds);
    if (bar) {
      last.current = bar;
      series.current.update({ ...bar, time: bar.time as UTCTimestamp });
    }
    if (update.ask === null) return;
    const price = Number(update.ask);
    if (ask.current) ask.current.applyOptions({ price });
    else ask.current = series.current.createPriceLine({ price, color: HOLLOW, lineWidth: 1, lineStyle: LineStyle.Dotted, axisLabelVisible: true, title: "Ask" });
  }, [update, candles, seconds]);

  return <div ref={container} className="h-[26rem] w-full sm:h-[34rem]" />;
}
