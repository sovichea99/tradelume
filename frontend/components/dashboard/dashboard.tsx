"use client";

import dynamic from "next/dynamic";
import Link from "next/link";
import { useSearchParams } from "next/navigation";

import { Amount } from "@/components/accounts/amount";
import { CreateAccountForm } from "@/components/accounts/create-account-form";
import { LoadState } from "@/components/app/load-state";
import { ChartNotice } from "@/components/chart/chart-notice";
import { StartGuide } from "@/components/dashboard/start-guide";
import { PeriodNav } from "@/components/dashboard/period-nav";
import { Stats } from "@/components/dashboard/stats";
import { TradeList } from "@/components/trades/trade-list";
import { Pnl } from "@/components/trades/pnl";
import { describeAccount, UNIT } from "@/lib/accounts/labels";
import { useSelectedAccount } from "@/lib/accounts/selected";
import type { Account } from "@/lib/api";
import { useSession } from "@/lib/auth/session";
import { cn } from "@/lib/utils";
import { formatMoney, roundToCents } from "@/lib/format";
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
  // Without a period this is the balance after every closed trade.
  const overview = useOverview(account.id, undefined, true);
  const open = useTrades({ accountId: account.id, status: "OPEN", size: 1 });
  const current = overview.data?.accountId === account.id ? overview.data : undefined;
  const openTrades = open.data?.total ?? 0;

  return (
    <section className="panel flex flex-wrap items-start justify-between gap-x-10 gap-y-6 p-6 motion-safe:animate-rise sm:p-8">
      <div className="flex min-w-0 flex-col items-start gap-1">
        <h2 className="font-heading text-xl font-semibold break-words">{account.name}</h2>
        <p className="text-sm break-words text-muted-foreground">
          {describeAccount(account)}
          {account.broker && `, ${account.broker}`}
        </p>
        <Link href="/settings" className="mt-2 text-sm underline decoration-gold decoration-2 underline-offset-4">
          Edit account
        </Link>
      </div>
      <dl className="flex flex-wrap gap-x-10 gap-y-5">
        <div className="flex flex-col gap-1">
          <dt className="text-sm text-muted-foreground">Balance now</dt>
          <dd>
            {current ? (
              <Amount value={roundToCents(current.endBalance)} currency={account.currency} className="text-3xl font-medium sm:text-4xl" />
            ) : overview.isError ? (
              <span className="text-muted-foreground">Couldn&apos;t be loaded</span>
            ) : (
              <span className="text-muted-foreground">Loading…</span>
            )}
          </dd>
          {openTrades > 0 && (
            <dd className="text-xs text-muted-foreground">{openTrades === 1 ? "1 open trade is not included." : `${openTrades} open trades are not included.`}</dd>
          )}
        </div>
        <div className="flex flex-col gap-1">
          <dt className="text-sm text-muted-foreground">Profit since start</dt>
          <dd>{current ? <Pnl value={current.totalPnl} currency={account.currency} className="text-xl font-medium" /> : <span className="text-muted-foreground">…</span>}</dd>
          <dd className="text-xs text-muted-foreground">
            Started with {formatMoney(account.startBalance)} {UNIT[account.currency]}
          </dd>
        </div>
      </dl>
    </section>
  );
}

function AccountDashboard({ account }: { account: Account }) {
  const period = readPeriod(useSearchParams().get("period"));
  const me = useMe();
  // Its answer says which day it is for the user.
  const month = useMonth(account.id, undefined);
  const latest = useTrades({ accountId: account.id, size: 5 });
  const ready = month.data !== undefined;
  const from = month.data && periodStart(period, month.data.today);
  const overview = useOverview(account.id, from, ready);
  const curve = useEquityCurve(account.id, from, ready);

  if (!me.data || !latest.data || !overview.data || !curve.data) {
    const queries = [me, month, latest, overview, curve];
    return <LoadState error={queries.find(({ error }) => error)?.error} retry={() => void Promise.all(queries.map(({ refetch }) => refetch()))} />;
  }
  if (latest.data.total === 0) return account.type === "DEMO" ? <PracticeIsComing /> : <StartGuide me={me.data} />;

  const label = PERIODS.find(({ value }) => value === period)!.label;
  return (
    <>
      <PeriodNav period={period} path="/dashboard" />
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
        <Stats overview={overview.data} period={label} />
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
