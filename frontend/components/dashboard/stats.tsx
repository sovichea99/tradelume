import Link from "next/link";

import { Amount } from "@/components/accounts/amount";
import { Pnl } from "@/components/trades/pnl";
import { UNIT } from "@/lib/accounts/labels";
import type { Currency, DayPnl, Overview } from "@/lib/api";
import { formatMoney, roundToCents } from "@/lib/format";
import { formatDate } from "@/lib/time";

const count = (number: number, one: string, many: string) => `${number} ${number === 1 ? one : many}`;

export function Stats({ overview, openTrades, period }: { overview: Overview; openTrades: number; period: string }) {
  const { currency } = overview;
  const open = openTrades === 0 ? "" : ` ${count(openTrades, "open trade is", "open trades are")} not included.`;
  return (
    <dl className="grid gap-px overflow-hidden rounded-[1.35rem] border bg-border sm:grid-cols-2 lg:grid-cols-4">
      <Stat label="Balance" note={`From closed trades.${open}`}>
        <Amount value={roundToCents(overview.endBalance)} currency={currency} className="text-2xl font-medium" />
      </Stat>
      <Stat label="Total P/L" note={`${period}, ${count(overview.tradeCount, "closed trade", "closed trades")}.`}>
        <Pnl value={overview.totalPnl} currency={currency} className="text-2xl font-medium" />
      </Stat>
      <Stat
        label="Win rate"
        note={`${count(overview.wins, "win", "wins")}, ${count(overview.losses, "loss", "losses")}${overview.breakEven ? `. ${overview.breakEven} break-even not counted` : ""}.`}
      >
        {overview.winRate ? `${overview.winRate}%` : <None />}
      </Stat>
      <Stat label="Profit factor" note={overview.profitFactor ? "All wins divided by all losses." : "Needs at least one loss."}>
        {overview.profitFactor ?? <None />}
      </Stat>
      <Stat label="Average win" note="Per winning trade.">
        {overview.avgWin ? <Pnl value={overview.avgWin} currency={currency} className="text-2xl font-medium" /> : <None />}
      </Stat>
      <Stat label="Average loss" note="Per losing trade.">
        {overview.avgLoss ? <Pnl value={overview.avgLoss} currency={currency} className="text-2xl font-medium" /> : <None />}
      </Stat>
      <Stat
        label="Largest drop"
        note={overview.maxDrawdown.percent ? `${overview.maxDrawdown.percent}% of the peak before it.` : "From the peak before it."}
      >
        {formatMoney(roundToCents(overview.maxDrawdown.amount))} <span className="text-[0.75em] text-muted-foreground">{UNIT[currency]}</span>
      </Stat>
      <div className="grid grid-cols-2 gap-px bg-border">
        <DayStat label="Best day" day={overview.bestDay} currency={currency} />
        <DayStat label="Worst day" day={overview.worstDay} currency={currency} />
      </div>
    </dl>
  );
}

function Stat({ label, note, children }: { label: string; note: string; children: React.ReactNode }) {
  return (
    <div className="flex min-w-0 flex-col gap-1 bg-card/90 p-5">
      <dt className="text-sm text-muted-foreground">{label}</dt>
      <dd className="font-mono text-2xl font-medium break-words tabular-nums">{children}</dd>
      <dd className="text-xs text-pretty text-muted-foreground">{note}</dd>
    </div>
  );
}

function DayStat({ label, day, currency }: { label: string; day: DayPnl | null; currency: Currency }) {
  return (
    <div className="flex min-w-0 flex-col gap-1 bg-card/90 p-5">
      <dt className="text-sm text-muted-foreground">{label}</dt>
      <dd className="flex flex-col gap-1">
        {day ? (
          <>
            <Pnl value={day.pnl} currency={currency} className="text-sm font-medium whitespace-normal" />
            <Link href={`/trades?status=CLOSED&from=${day.date}&to=${day.date}`} className="text-xs underline decoration-gold underline-offset-4">
              {formatDate(day.date)}
            </Link>
          </>
        ) : (
          <None />
        )}
      </dd>
    </div>
  );
}

function None() {
  return (
    <span className="text-muted-foreground">
      <span aria-hidden>—</span>
      <span className="sr-only">Nothing yet</span>
    </span>
  );
}
