import Link from "next/link";

import { TagChip } from "@/components/tags/tag-chip";
import { Pnl } from "@/components/trades/pnl";
import type { Currency, Trade } from "@/lib/api";
import { formatDate, formatDateTime } from "@/lib/time";
import { cn } from "@/lib/utils";

type Props = { trades: Trade[]; currency: Currency; timezone: string };

/** One row per trade on a wide screen, one card on a phone. */
export function TradeList({ trades, currency, timezone }: Props) {
  return (
    <ul className="panel divide-y overflow-hidden">
      {trades.map((trade) => (
        <li key={trade.id}>
          <Link
            href={`/trades/${trade.id}`}
            className="grid grid-cols-[1fr_auto] items-center gap-x-4 gap-y-1 px-5 py-4 transition-colors outline-none hover:bg-foreground/5 focus-visible:bg-foreground/10 sm:grid-cols-[9rem_1fr_1fr_minmax(10rem,auto)] sm:px-6"
          >
            <span className="flex items-center gap-2.5">
              <SideMark trade={trade} />
              <span className="font-medium">{trade.side === "BUY" ? "Buy" : "Sell"}</span>
              <span className="font-mono text-sm text-muted-foreground tabular-nums">{trade.lot}</span>
            </span>
            <span className="order-last col-span-2 font-mono text-sm tabular-nums sm:order-none sm:col-span-1">
              {trade.entryPrice}
              {trade.exitPrice && <> → {trade.exitPrice}</>}
            </span>
            <span className="order-last col-span-2 flex flex-col text-sm text-muted-foreground sm:order-none sm:col-span-1">
              <span>{formatDateTime(trade.openedAt, timezone)}</span>
              {trade.tradingDate && <span className="text-xs">Trading day {formatDate(trade.tradingDate)}</span>}
            </span>
            {trade.tags.length > 0 && (
              <span className="order-last col-span-2 flex flex-wrap gap-1.5 pt-1 sm:col-span-4">
                {trade.tags.map((tag) => (
                  <TagChip key={tag.id} tag={tag} />
                ))}
              </span>
            )}
            <span className="justify-self-end text-right">
              {trade.pnl === null ? (
                <span className="rounded-full border border-mint px-2.5 py-0.5 text-sm">Open</span>
              ) : (
                <Pnl value={trade.pnl} currency={currency} className="text-base font-medium" />
              )}
            </span>
          </Link>
        </li>
      ))}
    </ul>
  );
}

/** A small candle, like the ones on the chart: solid for a buy, hollow for a sell. */
function SideMark({ trade }: { trade: Trade }) {
  return (
    <span
      aria-hidden
      className={cn("h-5 w-2 shrink-0 rounded-[3px]", trade.side === "BUY" ? "bg-gold" : "border border-foreground/70")}
    />
  );
}
