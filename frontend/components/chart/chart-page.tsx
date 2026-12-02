"use client";

import { keepPreviousData, useQuery } from "@tanstack/react-query";
import { ArrowDown, ArrowUp } from "lucide-react";
import dynamic from "next/dynamic";
import { useCallback, useEffect, useLayoutEffect, useState } from "react";

import { ChartTools } from "@/components/chart/chart-tools";
import { IctStatus } from "@/components/chart/ict-status";
import { ChartNotice } from "@/components/chart/chart-notice";
import { LoadState } from "@/components/app/load-state";
import { LotSizeCalculator } from "@/components/risk/lot-size-calculator";
import { Button } from "@/components/ui/button";
import { api, type PriceUpdate, type Timeframe } from "@/lib/api";
import { formatMoney } from "@/lib/format";
import { TIMEFRAMES } from "@/lib/price/bars";
import { drawingsKey, MAX_DRAWINGS, parseDrawings, type Drawing, type Tool } from "@/lib/price/drawings";
import { currentSetups, NOTHING, parseIct, type Analysis } from "@/lib/price/ict";
import { parseIndicators } from "@/lib/price/indicators";
import { retryPrices, usePrices, type PriceState } from "@/lib/price/socket";
import { useMe } from "@/lib/queries";
import { allowNotifications, beep, useSetupAlerts } from "@/lib/price/setup-alerts";
import { useStored } from "@/lib/stored";
import { formatDateTime } from "@/lib/time";
import { cn } from "@/lib/utils";

const CandleChart = dynamic(() => import("@/components/chart/candle-chart"), { ssr: false });

const SYMBOL = "XAUUSD";
const SYMBOL_NAME = "XAU/USD";
// Taller with each pane below the price.
const HEIGHTS = ["h-[26rem] sm:h-[34rem]", "h-[32rem] sm:h-[42rem]", "h-[38rem] sm:h-[50rem]"];
const HINTS: Record<Tool, string> = {
  trend: "Click where the line starts, then where it ends. Esc cancels.",
  triangle: "Click the three corners. Esc cancels.",
  rectangle: "Click one corner, then the opposite one. Esc cancels.",
  horizontal: "Click the price for the line. Esc cancels.",
  erase: "Click a drawing to erase it. Esc when you are done.",
};

function ictCandles(timeframe: Timeframe, epoch: number, wanted: boolean) {
  return {
    queryKey: ["ict-candles", timeframe, epoch],
    queryFn: () => api.candles(timeframe),
    enabled: epoch > 0 && wanted,
    refetchInterval: 60_000,
    refetchOnWindowFocus: false,
  };
}

export function ChartPage() {
  const me = useMe();
  const prices = usePrices();
  const [timeframe, setTimeframe] = useState<Timeframe>("5m");
  const candles = useQuery({
    queryKey: ["candles", timeframe, prices.epoch],
    queryFn: () => api.candles(timeframe).then((loaded) => ({ timeframe, loaded })),
    // Loaded again by a new epoch only. The live price keeps it up to date in between.
    staleTime: Infinity,
    gcTime: 60_000,
    refetchOnWindowFocus: false,
    // Until the first connection there is nothing to continue the history.
    enabled: prices.epoch > 0,
    placeholderData: keepPreviousData,
  });
  // While another timeframe is loading, the previous one must not be shown in its place.
  const shown = candles.data?.timeframe === timeframe ? candles.data.loaded : null;
  const { update } = prices;

  // Fills the page, next to the navigation. app/(app)/layout.tsx looks for data-chart-expanded.
  const [expanded, setExpanded] = useState(false);
  // Next.js keeps hidden pages in memory, and a hidden chart must not shape the page that is shown.
  useLayoutEffect(() => () => setExpanded(false), []);
  const [indicators, setIndicators] = useStored("tradelume-indicators", parseIndicators);
  const [drawings, setDrawings] = useStored(drawingsKey(me.data?.id ?? "", SYMBOL), parseDrawings);
  const [ict, setIct] = useStored("tradelume-ict", parseIct);
  // On unless turned off.
  const [focus, setFocus] = useStored("tradelume-ict-focus", (stored) => stored !== false);
  const [analysis, setAnalysis] = useState<Analysis>(NOTHING);
  const [ictOpen, setIctOpen] = useStored("tradelume-ict-box", (stored) => stored !== false);
  const openEntries = currentSetups(analysis).length;
  const [alerts, setAlerts] = useStored("tradelume-ict-alerts", (stored) => stored === true);
  useSetupAlerts(analysis, alerts && ict.includes("setup"), timeframe);
  // The server has them in memory, so reading them again costs no request to the provider.
  const quarters = useQuery(ictCandles("15m", prices.epoch, ict.length > 0));
  const fourHours = useQuery(ictCandles("4h", prices.epoch, ict.includes("setup")));
  const [tool, setTool] = useState<Tool | null>(null);

  const [chosen, setSelected] = useState<Drawing | null>(null);
  const selected = chosen && drawings.includes(chosen) ? chosen : null;

  const draw = useCallback(
    (drawing: Drawing) => {
      setDrawings((current) => [...current, drawing].slice(0, MAX_DRAWINGS));
      setTool(null);
      // So that it can be adjusted right away.
      setSelected(drawing);
    },
    [setDrawings],
  );
  const erase = useCallback(
    (drawing: Drawing) => {
      const left = drawings.filter((item) => item !== drawing);
      setDrawings((current) => current.filter((item) => item !== drawing));
      if (left.length === 0) setTool(null);
    },
    [drawings, setDrawings],
  );

  const change = useCallback(
    (before: Drawing, after: Drawing) => {
      setDrawings((current) => current.map((item) => (item === before ? after : item)));
      setSelected(after);
    },
    [setDrawings],
  );

  useEffect(() => {
    if (!selected) return;
    const onKey = (event: KeyboardEvent) => {
      if (event.key !== "Delete" && event.key !== "Backspace") return;
      if (event.target instanceof HTMLElement && event.target.closest("input, textarea, select, [role=menu]")) return;
      event.preventDefault();
      erase(selected);
    };
    document.addEventListener("keydown", onKey);
    return () => document.removeEventListener("keydown", onKey);
  }, [selected, erase]);

  useEffect(() => {
    if (!tool && !expanded && !selected) return;
    const onKey = (event: KeyboardEvent) => {
      // An open menu closes first.
      if (event.key !== "Escape" || event.defaultPrevented || document.querySelector("[data-slot=dropdown-menu-content]")) return;
      if (tool) setTool(null);
      else if (selected) setSelected(null);
      else setExpanded(false);
    };
    document.addEventListener("keydown", onKey);
    return () => document.removeEventListener("keydown", onKey);
  }, [tool, expanded, selected]);

  const panes = indicators.filter((id) => id === "rsi" || id === "macd").length;
  const height = expanded ? "min-h-48 flex-1" : HEIGHTS[panes];

  return (
    <div data-chart-expanded={expanded || undefined} className={cn("flex flex-col", expanded ? "min-h-0 flex-1 gap-2" : "gap-6")}>
      <div className={cn(expanded ? "hidden" : "flex", "flex-wrap items-end justify-between gap-x-8 gap-y-4 motion-safe:animate-rise")}>
        <div className="flex flex-col gap-2">
          <div className="flex flex-wrap items-center gap-3">
            <h1 className="font-heading text-2xl font-semibold tracking-tight sm:text-4xl">{SYMBOL_NAME}</h1>
            <StatusBadge prices={prices} />
          </div>
          {update?.simulated && <p className="text-sm font-medium text-gold">Simulated prices. This is not the real market.</p>}
        </div>
        <Quote update={update} />
      </div>

      <StatusNote prices={prices} timezone={me.data?.timezone} />

      <div className={expanded ? "flex min-h-0 flex-1" : "grid gap-6 lg:grid-cols-[minmax(0,1fr)_22rem] lg:items-start"}>
        <section
          aria-label="Price chart"
          className={cn("panel flex min-w-0 flex-col p-3", expanded ? "min-h-0 flex-1 gap-1.5 max-sm:p-2 sm:gap-2" : "gap-4 sm:p-5")}
        >
          {expanded && (
            <div className="flex flex-wrap items-center gap-x-2.5 gap-y-1 sm:gap-x-5">
              <span className="font-heading font-semibold sm:text-xl">{SYMBOL_NAME}</span>
              <StatusBadge prices={prices} />
              <span className="font-mono text-xs tabular-nums sm:text-lg">
                {update?.bid ? formatMoney(update.bid) : "—"}
                <span className="text-muted-foreground"> / {update?.ask ? formatMoney(update.ask) : "—"}</span>
              </span>
              {update?.simulated && <span className="text-sm font-medium text-gold">Simulated prices</span>}
            </div>
          )}
          <div className="flex flex-wrap items-center justify-between gap-x-4 gap-y-1 sm:gap-y-2">
            <div role="group" aria-label="Timeframe" className="flex flex-wrap gap-1">
              {TIMEFRAMES.map(({ value, label }) => (
                <Button key={value} variant={value === timeframe ? "default" : "ghost"} size="lg" aria-pressed={value === timeframe} onClick={() => setTimeframe(value)} className="font-mono max-sm:h-8 max-sm:px-2 max-sm:text-xs">
                  {label}
                </Button>
              ))}
            </div>
            <ChartTools
              indicators={indicators}
              onIndicators={setIndicators}
              ict={ict}
              onIct={setIct}
              focus={focus}
              onFocus={(on) => setFocus(() => on)}
              tool={tool}
              onTool={(next) => {
              setTool(next);
              setSelected(null);
            }}
              lines={drawings.length}
              selected={selected?.type ?? null}
              onDelete={() => selected && erase(selected)}
              onClear={() => {
                setDrawings(() => []);
                setTool(null);
              }}
              ictBox={ict.includes("setup") ? { open: ictOpen, entries: openEntries } : null}
              alerts={alerts}
              onAlerts={(on) => {
                setAlerts(() => on);
                if (on) {
                  // Also shows that the sound works.
                  beep();
                  void allowNotifications();
                }
              }}
              onIctBox={(open) => setIctOpen(() => open)}
              expanded={expanded}
              onExpanded={setExpanded}
            />
          </div>
          <div className={cn("flex flex-col gap-2", expanded && "min-h-0 flex-1")}>
            <div className={cn("relative", height)}>
              {shown && me.data ? (
                <CandleChart
                  candles={shown}
                  update={update}
                  seconds={TIMEFRAMES.find(({ value }) => value === timeframe)!.seconds}
                  timezone={me.data.timezone}
                  view={timeframe}
                  indicators={indicators}
                  drawings={drawings}
                  tool={tool}
                  onDraw={draw}
                  onErase={erase}
                  selected={selected}
                  onSelect={setSelected}
                  onChange={change}
                  ict={ict}
                  quarters={quarters.data}
                  fourHours={fourHours.data}
                  onAnalysis={setAnalysis}
                focus={focus}
                  className="size-full"
                />
              ) : (
                <div className="size-full">
                  <LoadState error={candles.error ?? me.error} retry={() => void Promise.all([candles.refetch(), me.refetch()])} />
                </div>
              )}
              <p role="status" className="pointer-events-none absolute inset-x-0 top-20 z-10 flex justify-center px-4">
                {shown && tool && <span className="rounded-lg bg-popover px-3 py-1.5 text-sm ring-1 ring-foreground/10">{HINTS[tool]}</span>}
                {shown && !tool && selected && <span className="sr-only">Selected. Drag it or its points to change it. Delete removes it.</span>}
              </p>
            </div>
            {ict.includes("setup") && shown && me.data && ictOpen && (
              <IctStatus analysis={analysis} timezone={me.data.timezone} intraday={TIMEFRAMES.find(({ value }) => value === timeframe)!.seconds <= 3_600} onClose={() => setIctOpen(() => false)} className={cn(expanded && "max-h-40 shrink-0 overflow-y-auto")} />
            )}
          </div>
          <p className={cn("text-muted-foreground", expanded ? "text-[0.625rem] sm:text-xs" : "text-xs")}>
            {me.data && (
              <span className={cn(expanded && "max-sm:hidden")}>Bid prices. Times in {me.data.timezone.replaceAll("_", " ")}; daily candles start at 00:00 UTC. </span>
            )}
            <ChartNotice />
          </p>
        </section>
        {/* Keeps what was typed. */}
        <div className={cn(expanded && "hidden")}>
          <LotSizeCalculator />
        </div>
      </div>
    </div>
  );
}

function Quote({ update }: { update: PriceUpdate | null }) {
  // The direction compared with the previous price, so that a change is also visible without watching the digits.
  const [seen, setSeen] = useState<{ bid: string | null; up: boolean | null }>({ bid: null, up: null });
  const bid = update?.bid ?? null;
  if (bid !== seen.bid) {
    setSeen({ bid, up: bid === null || seen.bid === null ? null : Number(bid) >= Number(seen.bid) });
  }
  const live = update?.status === "LIVE";
  return (
    <dl className={cn("flex flex-wrap gap-x-6 gap-y-2 transition-opacity sm:gap-x-8", !live && "opacity-60")}>
      <div className="flex flex-col">
        <dt className="text-sm text-muted-foreground">Bid</dt>
        <dd className="flex items-center gap-1.5 font-mono text-xl sm:text-3xl font-medium tabular-nums">
          {bid ? formatMoney(bid) : "—"}
          {live && seen.up !== null && (seen.up ? <ArrowUp aria-hidden className="size-5 text-gold" /> : <ArrowDown aria-hidden className="size-5 text-muted-foreground" />)}
        </dd>
      </div>
      <div className="flex flex-col">
        <dt className="text-sm text-muted-foreground">Ask</dt>
        <dd className="font-mono text-xl sm:text-3xl font-medium tabular-nums">{update?.ask ? formatMoney(update.ask) : "—"}</dd>
      </div>
      <div className="flex flex-col">
        <dt className="text-sm text-muted-foreground">Spread</dt>
        {/* For display only. */}
        <dd className="font-mono text-xl sm:text-3xl tabular-nums">{update?.ask && bid ? (Number(update.ask) - Number(bid)).toFixed(2) : "—"}</dd>
      </div>
    </dl>
  );
}

function StatusBadge({ prices }: { prices: PriceState }) {
  const { label, dot } = describeStatus(prices);
  return (
    <span role="status" className="flex items-center gap-2 rounded-full border px-2 py-0.5 text-xs font-medium sm:px-3 sm:py-1 sm:text-sm">
      <span aria-hidden className={cn("size-2 rounded-full", dot)} />
      {label}
    </span>
  );
}

function describeStatus({ connection, update }: PriceState): { label: string; dot: string } {
  if (connection === "too-many") return { label: "Not connected", dot: "bg-destructive" };
  if (connection === "lost") return { label: "Reconnecting", dot: "bg-molten motion-safe:animate-pulse" };
  if (connection === "connecting" || !update) return { label: "Connecting", dot: "bg-molten motion-safe:animate-pulse" };
  if (update.status === "LIVE") return { label: "Live", dot: "bg-mint motion-safe:animate-pulse" };
  if (update.status === "STALE") return { label: "Stale price", dot: "bg-destructive" };
  return { label: "Market closed", dot: "border border-muted-foreground" };
}

function StatusNote({ prices, timezone }: { prices: PriceState; timezone?: string }) {
  const { connection, update } = prices;
  const since = update?.time && timezone ? ` The last price is from ${formatDateTime(update.time, timezone)}.` : "";
  if (connection === "too-many") {
    return (
      <div role="alert" className="panel flex flex-wrap items-center justify-between gap-4 p-4">
        <p>Live prices are open in too many tabs. Close some, then try again.</p>
        <Button className="h-10 px-4" onClick={retryPrices}>
          Try again
        </Button>
      </div>
    );
  }
  if (connection === "lost") {
    return (
      <p role="alert" className="panel p-4">
        The connection to the live price was lost. Trying again.{since}
      </p>
    );
  }
  if (connection === "open" && update?.status === "STALE") {
    return (
      <p role="alert" className="panel border-destructive/60 p-4">
        Stale price: nothing new has arrived, although the market should be open.{since}
      </p>
    );
  }
  return null;
}
