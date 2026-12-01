import Link from "next/link";

import { Pnl } from "@/components/trades/pnl";
import { UNIT } from "@/lib/accounts/labels";
import { describeGroup, FEW_TRADES } from "@/lib/analytics/groups";
import type { Breakdown, BreakdownGroup } from "@/lib/api";
import { formatPnl } from "@/lib/format";
import { cn } from "@/lib/utils";

/** Gains are solid bars, losses hollow ones, and the sign is always written out. */
export function BreakdownList({ breakdown, from }: { breakdown: Breakdown; from?: string }) {
  const { by, currency, groups } = breakdown;
  if (groups.length === 0) return <p className="py-10 text-center text-muted-foreground">No closed trades in this period.</p>;
  // Only for the size of the bars.
  const largest = Math.max(...groups.map(({ pnl }) => Math.abs(Number(pnl))));
  const tagged = by === "setup" || by === "mistake";
  return (
    <ul className="flex flex-col divide-y">
      {groups.map((group) => (
        <li key={group.key ?? "none"} className="grid gap-x-6 gap-y-2 py-4 sm:grid-cols-[14rem_1fr_11rem] sm:items-center">
          <div className="flex min-w-0 flex-col gap-0.5">
            <span className="font-medium break-words">
              {tagged && group.key ? (
                <Link
                  href={`/trades?${new URLSearchParams({ status: "CLOSED", tag: group.key, ...(from && { from }) })}`}
                  className="underline decoration-gold underline-offset-4"
                >
                  {describeGroup(by, group)}
                </Link>
              ) : (
                describeGroup(by, group)
              )}
            </span>
            <span className="text-sm text-muted-foreground">{summary(group)}</span>
            {group.tradeCount < FEW_TRADES && (
              <span className="w-fit rounded-full border border-dashed px-2 py-0.5 text-xs text-muted-foreground" title={`Fewer than ${FEW_TRADES} trades can easily be luck.`}>
                Few trades
              </span>
            )}
          </div>
          <Bar group={group} largest={largest} />
          <div className="flex flex-col sm:items-end">
            <Pnl value={group.pnl} currency={currency} className="text-lg font-medium" />
            <span className="text-sm text-muted-foreground">
              {formatPnl(group.avgPnl)} {UNIT[currency]} per trade
            </span>
          </div>
        </li>
      ))}
    </ul>
  );
}

function summary({ tradeCount, winRate }: BreakdownGroup): string {
  const trades = tradeCount === 1 ? "1 trade" : `${tradeCount} trades`;
  return winRate === null ? trades : `${trades}, ${winRate}% won`;
}

function Bar({ group, largest }: { group: BreakdownGroup; largest: number }) {
  const pnl = formatPnl(group.pnl);
  const size = pnl === "0.00" || largest === 0 ? 0 : Math.max(1, (Math.abs(Number(group.pnl)) / largest) * 100);
  return (
    <div aria-hidden className="h-6 rounded-md bg-foreground/5">
      {size > 0 && (
        <div
          style={{ width: `${size}%` }}
          className={cn("h-full min-w-1 rounded-md transition-[width] duration-500 motion-reduce:transition-none", pnl.startsWith("-") ? "border border-foreground/60" : "bg-gold")}
        />
      )}
    </div>
  );
}
