"use client";

import { CircleAlert, TriangleAlert } from "lucide-react";
import Link from "next/link";

import type { LimitLevel } from "@/lib/api";
import { formatMoney, roundToCents } from "@/lib/format";
import { useRiskStatus } from "@/lib/queries";
import { cn } from "@/lib/utils";

/** Warns on every page. It informs and never blocks anything. */
export function RiskBanner() {
  const { data } = useRiskStatus();
  // Always in the page, so that a screen reader notices a warning that appears later.
  return (
    <div role="status" className="mx-auto max-w-[88rem] px-5 sm:px-8 max-md:group-has-data-chart-expanded/content:px-2">
      {data && (
        <div className="flex flex-col gap-2 pt-5 empty:hidden max-md:group-has-data-chart-expanded/content:pt-1.5">
          {data.dailyLossLimit !== null && data.lossLevel !== "OK" && (
            <Warning level={data.lossLevel}>
              {data.lossLevel === "REACHED" ? "Daily loss limit reached" : "Close to your daily loss limit"}: you have lost{" "}
              {formatMoney(roundToCents(data.loss))} of {formatMoney(roundToCents(data.dailyLossLimit))} USD today.
            </Warning>
          )}
          {data.maxTradesPerDay !== null && data.tradesLevel !== "OK" && (
            <Warning level={data.tradesLevel}>
              {data.tradesLevel === "REACHED" ? "Trades per day limit reached" : "Close to your trades per day limit"}: you have opened{" "}
              {data.tradesToday} of {data.maxTradesPerDay} {data.maxTradesPerDay === 1 ? "trade" : "trades"} today.
            </Warning>
          )}
        </div>
      )}
    </div>
  );
}

function Warning({ level, children }: { level: LimitLevel; children: React.ReactNode }) {
  const reached = level === "REACHED";
  const Icon = reached ? CircleAlert : TriangleAlert;
  return (
    <p
      className={cn(
        "flex flex-wrap items-center gap-x-3 gap-y-1 rounded-xl border px-4 py-3 text-pretty motion-safe:animate-rise max-md:group-has-data-chart-expanded/content:px-2.5 max-md:group-has-data-chart-expanded/content:py-1 max-md:group-has-data-chart-expanded/content:text-xs",
        reached ? "border-destructive bg-destructive/15" : "border-molten/60 bg-molten/10",
      )}
    >
      <Icon aria-hidden className={cn("size-5 shrink-0", reached ? "text-destructive" : "text-molten")} />
      <span className="min-w-0 flex-1 basis-60 max-md:group-has-data-chart-expanded/content:basis-40">{children}</span>
      <Link href="/settings" className="max-md:group-has-data-chart-expanded/content:hidden text-sm underline decoration-gold underline-offset-4">
        Change limit
      </Link>
    </p>
  );
}
