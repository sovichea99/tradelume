"use client";

import { ChevronLeft, ChevronRight } from "lucide-react";
import Link from "next/link";
import { useSearchParams } from "next/navigation";

import { LoadState } from "@/components/app/load-state";
import { MonthGrid } from "@/components/calendar/month-grid";
import { Pnl } from "@/components/trades/pnl";
import { buttonVariants } from "@/components/ui/button";
import { useSelectedAccount } from "@/lib/accounts/selected";
import type { MonthSummary } from "@/lib/api";
import { addMonths, formatMonth, isMonth } from "@/lib/calendar/month";
import { centsToDollars, formatPnl } from "@/lib/format";
import { useAccounts, useMonth } from "@/lib/queries";
import { cn } from "@/lib/utils";

export function CalendarPage() {
  const params = useSearchParams();
  const accounts = useAccounts();
  const account = useSelectedAccount();
  const requested = params.get("month");
  const month = useMonth(account?.id, isMonth(requested) ? requested : undefined);

  if (accounts.data && !account) {
    return (
      <section className="panel flex flex-col items-center gap-5 px-6 py-14 text-center">
        <h1 className="font-heading text-2xl font-semibold">Open an account first</h1>
        <Link href="/dashboard" className={cn(buttonVariants(), "h-11 px-5 text-base")}>
          Open an account
        </Link>
      </section>
    );
  }
  if (!month.data) {
    return <LoadState error={accounts.error ?? month.error} retry={() => void Promise.all([accounts.refetch(), account && month.refetch()])} />;
  }
  return <Month summary={month.data} />;
}

function Month({ summary }: { summary: MonthSummary }) {
  const previous = addMonths(summary.month, -1);
  const next = addMonths(summary.month, 1);
  const current = summary.today.startsWith(summary.month);
  return (
    <div className="flex flex-col gap-6">
      <div className="flex flex-wrap items-end justify-between gap-x-8 gap-y-4 motion-safe:animate-rise">
        <div className="flex flex-col gap-3">
          <h1 className="font-heading text-4xl font-semibold tracking-tight">{formatMonth(summary.month)}</h1>
          <nav aria-label="Months" className="flex items-center gap-1">
            <MonthLink month={previous} label="Previous month">
              <ChevronLeft />
            </MonthLink>
            <MonthLink month={next} label="Next month">
              <ChevronRight />
            </MonthLink>
            {!current && (
              <Link href="/calendar" className={cn(buttonVariants({ variant: "ghost" }), "h-10 px-4")}>
                Today
              </Link>
            )}
          </nav>
        </div>
        <dl className="flex flex-wrap items-end gap-x-8 gap-y-3">
          <Stat label="Trades" value={summary.tradeCount} />
          <Stat label="Winning days" value={summary.winningDays} />
          <Stat label="Losing days" value={summary.losingDays} />
          <div className="flex flex-col">
            <dt className="text-sm text-muted-foreground">Month total</dt>
            <dd className="flex flex-col">
              <Pnl value={summary.total} currency={summary.currency} className="text-3xl font-medium" />
              {summary.currency === "USC" && <span className="text-sm text-muted-foreground">{formatPnl(centsToDollars(summary.total))} USD</span>}
            </dd>
          </div>
        </dl>
      </div>
      <MonthGrid key={`${summary.accountId} ${summary.month}`} summary={summary} />
      {summary.days.length === 0 && <p className="text-muted-foreground">No closed trades in this month.</p>}
    </div>
  );
}

function MonthLink({ month, label, children }: { month: string | null; label: string; children: React.ReactNode }) {
  if (!month) return null;
  return (
    <Link href={`/calendar?month=${month}`} aria-label={label} className={cn(buttonVariants({ variant: "outline" }), "size-10")}>
      {children}
    </Link>
  );
}

function Stat({ label, value }: { label: string; value: number }) {
  return (
    <div className="flex flex-col">
      <dt className="text-sm text-muted-foreground">{label}</dt>
      <dd className="font-mono text-3xl tabular-nums">{value}</dd>
    </div>
  );
}
