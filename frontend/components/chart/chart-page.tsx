"use client";

import { keepPreviousData, useQuery } from "@tanstack/react-query";
import { ArrowDown, ArrowUp } from "lucide-react";
import dynamic from "next/dynamic";
import { useState } from "react";

import { ChartNotice } from "@/components/chart/chart-notice";
import { LoadState } from "@/components/app/load-state";
import { LotSizeCalculator } from "@/components/risk/lot-size-calculator";
import { Button } from "@/components/ui/button";
import { api, type PriceUpdate, type Timeframe } from "@/lib/api";
import { formatMoney } from "@/lib/format";
import { TIMEFRAMES } from "@/lib/price/bars";
import { retryPrices, usePrices, type PriceState } from "@/lib/price/socket";
import { useMe } from "@/lib/queries";
import { formatDateTime } from "@/lib/time";
import { cn } from "@/lib/utils";

const CandleChart = dynamic(() => import("@/components/chart/candle-chart"), { ssr: false });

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

  return (
    <div className="flex flex-col gap-6">
      <div className="flex flex-wrap items-end justify-between gap-x-8 gap-y-4 motion-safe:animate-rise">
        <div className="flex flex-col gap-2">
          <div className="flex flex-wrap items-center gap-3">
            <h1 className="font-heading text-4xl font-semibold tracking-tight">XAU/USD</h1>
            <StatusBadge prices={prices} />
          </div>
          {update?.simulated && <p className="text-sm font-medium text-gold">Simulated prices. This is not the real market.</p>}
        </div>
        <Quote update={update} />
      </div>

      <StatusNote prices={prices} timezone={me.data?.timezone} />

      <div className="grid gap-6 lg:grid-cols-[minmax(0,1fr)_22rem] lg:items-start">
        <section className="panel flex min-w-0 flex-col gap-4 p-3 sm:p-5" aria-label="Price chart">
          <div role="group" aria-label="Timeframe" className="flex flex-wrap gap-1">
            {TIMEFRAMES.map(({ value, label }) => (
              <Button key={value} variant={value === timeframe ? "default" : "ghost"} size="lg" aria-pressed={value === timeframe} onClick={() => setTimeframe(value)} className="font-mono">
                {label}
              </Button>
            ))}
          </div>
          {shown && me.data ? (
            <CandleChart
              candles={shown}
              update={update}
              seconds={TIMEFRAMES.find(({ value }) => value === timeframe)!.seconds}
              timezone={me.data.timezone}
              view={timeframe}
            />
          ) : (
            <div className="h-[26rem] sm:h-[34rem]">
              <LoadState error={candles.error ?? me.error} retry={() => void Promise.all([candles.refetch(), me.refetch()])} />
            </div>
          )}
          <p className="text-xs text-muted-foreground">
            {me.data && `Bid prices. Times in ${me.data.timezone.replaceAll("_", " ")}; daily candles start at 00:00 UTC. `}
            <ChartNotice />
          </p>
        </section>
        <LotSizeCalculator />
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
    <dl className={cn("flex flex-wrap gap-x-8 gap-y-2 transition-opacity", !live && "opacity-60")}>
      <div className="flex flex-col">
        <dt className="text-sm text-muted-foreground">Bid</dt>
        <dd className="flex items-center gap-1.5 font-mono text-3xl font-medium tabular-nums">
          {bid ? formatMoney(bid) : "—"}
          {live && seen.up !== null && (seen.up ? <ArrowUp aria-hidden className="size-5 text-gold" /> : <ArrowDown aria-hidden className="size-5 text-muted-foreground" />)}
        </dd>
      </div>
      <div className="flex flex-col">
        <dt className="text-sm text-muted-foreground">Ask</dt>
        <dd className="font-mono text-3xl font-medium tabular-nums">{update?.ask ? formatMoney(update.ask) : "—"}</dd>
      </div>
      <div className="flex flex-col">
        <dt className="text-sm text-muted-foreground">Spread</dt>
        {/* For display only. */}
        <dd className="font-mono text-3xl tabular-nums">{update?.ask && bid ? (Number(update.ask) - Number(bid)).toFixed(2) : "—"}</dd>
      </div>
    </dl>
  );
}

function StatusBadge({ prices }: { prices: PriceState }) {
  const { label, dot } = describeStatus(prices);
  return (
    <span role="status" className="flex items-center gap-2 rounded-full border px-3 py-1 text-sm font-medium">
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
