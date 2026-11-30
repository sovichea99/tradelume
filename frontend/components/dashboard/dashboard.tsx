"use client";

import dynamic from "next/dynamic";
import Link from "next/link";
import { useSearchParams } from "next/navigation";

import { Amount } from "@/components/accounts/amount";
import { CreateAccountForm } from "@/components/accounts/create-account-form";
import { LoadState } from "@/components/app/load-state";
import { ChartNotice } from "@/components/chart/chart-notice";
import { StartGuide } from "@/components/dashboard/start-guide";
import { Stats } from "@/components/dashboard/stats";
import { TradeList } from "@/components/trades/trade-list";
import { buttonVariants } from "@/components/ui/button";
import { describeAccount } from "@/lib/accounts/labels";
import { useSelectedAccount } from "@/lib/accounts/selected";
import type { Account } from "@/lib/api";
import { useSession } from "@/lib/auth/session";
import { cn } from "@/lib/utils";
import { PERIODS, periodStart, readPeriod } from "@/lib/dashboard/period";
import { useAccounts, useEquityCurve, useMe, useMonth, useOverview, useTrades } from "@/lib/queries";

const EquityChart = dynamic(() => import("@/components/dashboard/equity-chart"), { ssr: false });

export function Dashboard() {
  const session = useSession();
  const accounts = useAccounts();
  const account = useSelectedAccount();
  const name = session.status === "authenticated" ? session.user.displayName : "";

  return (
    <div className="flex flex-col gap-8">
      <h1 className="font-heading text-4xl font-semibold tracking-tight text-balance break-words motion-safe:animate-rise">Welcome, {name}</h1>
      {!accounts.data ? (
        <LoadState error={accounts.error} retry={() => void accounts.refetch()} />
      ) : account ? (
        <>
          <AccountSummary account={account} />
          <AccountDashboard key={account.id} account={account} />
        </>
      ) : (
        <section className="panel flex max-w-3xl flex-col gap-8 p-6 motion-safe:animate-rise sm:p-8">
          <div className="flex flex-col gap-1">
            <h2 className="font-heading text-2xl font-semibold">Open your first account</h2>
            <p className="text-muted-foreground">Nothing here connects to a broker or uses real money. You can add more accounts later.</p>
          </div>
          <CreateAccountForm />
        </section>
      )}
    </div>
  );
}

function AccountSummary({ account }: { account: Account }) {
  return (
    <section className="panel flex flex-wrap items-end justify-between gap-6 p-6 motion-safe:animate-rise sm:p-8">
      <div className="flex min-w-0 flex-col gap-1">
        <h2 className="font-heading text-xl font-semibold break-words">{account.name}</h2>
        <p className="text-sm break-words text-muted-foreground">
          {describeAccount(account)}
          {account.broker && `, ${account.broker}`}
        </p>
      </div>
      <div className="flex flex-col gap-1">
        <span className="text-sm text-muted-foreground">Starting balance</span>
        <Amount value={account.startBalance} currency={account.currency} className="text-2xl font-medium" />
      </div>
      <Link href="/settings" className="text-sm underline decoration-gold decoration-2 underline-offset-4">
        Edit account
      </Link>
    </section>
  );
}

function AccountDashboard({ account }: { account: Account }) {
  const period = readPeriod(useSearchParams().get("period"));
  const me = useMe();
  // Its answer says which day it is for the user.
  const month = useMonth(account.id, undefined);
  const latest = useTrades({ accountId: account.id, size: 5 });
  const open = useTrades({ accountId: account.id, status: "OPEN", size: 1 });
  const ready = month.data !== undefined;
  const from = month.data && periodStart(period, month.data.today);
  const overview = useOverview(account.id, from, ready);
  const curve = useEquityCurve(account.id, from, ready);

  if (!me.data || !latest.data || !open.data || !overview.data || !curve.data) {
    const queries = [me, month, latest, open, overview, curve];
    return <LoadState error={queries.find(({ error }) => error)?.error} retry={() => void Promise.all(queries.map(({ refetch }) => refetch()))} />;
  }
  if (latest.data.total === 0) return account.type === "DEMO" ? <PracticeIsComing /> : <StartGuide me={me.data} />;

  const label = PERIODS.find(({ value }) => value === period)!.label;
  return (
    <>
      <nav aria-label="Period" className="flex flex-wrap gap-1">
        {PERIODS.map(({ value, label }) => (
          <Link
            key={value}
            href={value === "all" ? "/dashboard" : `/dashboard?period=${value}`}
            scroll={false}
            aria-current={value === period ? "true" : undefined}
            className={cn(buttonVariants({ variant: value === period ? "default" : "ghost" }), "h-10 px-4")}
          >
            {label}
          </Link>
        ))}
      </nav>
      <div className={cn("flex flex-col gap-6 transition-opacity", (overview.isPlaceholderData || curve.isPlaceholderData) && "opacity-60")}>
        <section className="panel flex flex-col gap-4 p-5 sm:p-7" aria-label="Equity curve">
          <h2 className="font-heading text-xl font-semibold">Equity curve</h2>
          {curve.data.points.length > 0 ? (
            <EquityChart curve={curve.data} timezone={me.data.timezone} />
          ) : (
            <p className="py-10 text-center text-muted-foreground">No closed trades in this period.</p>
          )}
          <p className="text-xs text-muted-foreground">
            One step for every closed trade. <ChartNotice />
          </p>
        </section>
        <Stats overview={overview.data} openTrades={open.data.total} period={label} />
      </div>
      <section className="flex flex-col gap-4">
        <div className="flex items-baseline justify-between gap-4">
          <h2 className="font-heading text-2xl font-semibold">Latest trades</h2>
          <Link href="/trades" className="text-sm underline decoration-gold decoration-2 underline-offset-4">
            All trades
          </Link>
        </div>
        <TradeList trades={latest.data.items} currency={account.currency} timezone={me.data.timezone} />
      </section>
    </>
  );
}

function PracticeIsComing() {
  return (
    <section className="panel flex flex-col items-center gap-2 px-6 py-16 text-center motion-safe:animate-rise">
      <h2 className="font-heading text-2xl font-semibold">Practice trading is coming</h2>
      <p className="max-w-md text-pretty text-muted-foreground">You will buy and sell on the live chart with this virtual balance. This is planned for later.</p>
    </section>
  );
}
