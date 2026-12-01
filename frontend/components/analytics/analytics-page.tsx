"use client";

import Link from "next/link";
import { useSearchParams } from "next/navigation";

import { BreakdownList } from "@/components/analytics/breakdown-list";
import { LoadState } from "@/components/app/load-state";
import { PeriodNav } from "@/components/dashboard/period-nav";
import { buttonVariants } from "@/components/ui/button";
import { useSelectedAccount } from "@/lib/accounts/selected";
import { GROUPINGS, readGrouping } from "@/lib/analytics/groups";
import { periodStart, readPeriod } from "@/lib/dashboard/period";
import { useAccounts, useBreakdown, useMe, useMonth } from "@/lib/queries";
import { cn } from "@/lib/utils";

export function AnalyticsPage() {
  const params = useSearchParams();
  const by = readGrouping(params.get("by"));
  const period = readPeriod(params.get("period"));
  const me = useMe();
  const accounts = useAccounts();
  const account = useSelectedAccount();
  // Its answer says which day it is for the user.
  const month = useMonth(account?.id, undefined);
  const from = month.data && periodStart(period, month.data.today);
  const breakdown = useBreakdown(account?.id, by, from, month.data !== undefined);
  const grouping = GROUPINGS.find(({ value }) => value === by)!;

  return (
    <div className="flex flex-col gap-6">
      <h1 className="font-heading text-4xl font-semibold tracking-tight motion-safe:animate-rise">Analytics</h1>
      {accounts.data && !account ? (
        <section className="panel flex flex-col items-center gap-5 px-6 py-14 text-center">
          <h2 className="font-heading text-2xl font-semibold">Open an account first</h2>
          <Link href="/dashboard" className={cn(buttonVariants(), "h-11 px-5 text-base")}>
            Open an account
          </Link>
        </section>
      ) : (
        <>
          <PeriodNav period={period} path="/analytics" params={new URLSearchParams(params)} />
          <section className="panel flex flex-col gap-5 p-4 sm:p-7" aria-label={`P/L by ${grouping.label.toLowerCase()}`}>
            <nav aria-label="Group by" className="flex flex-wrap gap-1">
              {GROUPINGS.map(({ value, label }) => {
                const next = new URLSearchParams(params);
                next.set("by", value);
                return (
                  <Link
                    key={value}
                    href={`/analytics?${next}`}
                    scroll={false}
                    aria-current={value === by ? "true" : undefined}
                    className={cn(buttonVariants({ variant: value === by ? "secondary" : "ghost" }), "h-10 px-4")}
                  >
                    {label}
                  </Link>
                );
              })}
            </nav>
            <p className="text-sm text-muted-foreground">
              {grouping.note}
              {(by === "weekday" || by === "hour") && me.data && ` That is ${me.data.timezone.replaceAll("_", " ")}.`}
            </p>
            {breakdown.data ? (
              <div className={cn("transition-opacity", breakdown.isPlaceholderData && "opacity-60")}>
                <BreakdownList breakdown={breakdown.data} from={from} />
              </div>
            ) : (
              <LoadState error={accounts.error ?? month.error ?? breakdown.error} retry={() => void Promise.all([accounts.refetch(), month.refetch(), breakdown.refetch()])} />
            )}
          </section>
        </>
      )}
    </div>
  );
}
