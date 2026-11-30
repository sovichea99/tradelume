"use client";

import Link from "next/link";

import { Amount } from "@/components/accounts/amount";
import { CreateAccountForm } from "@/components/accounts/create-account-form";
import { LoadState } from "@/components/app/load-state";
import { TradeList } from "@/components/trades/trade-list";
import { buttonVariants } from "@/components/ui/button";
import { describeAccount } from "@/lib/accounts/labels";
import { useSelectedAccount } from "@/lib/accounts/selected";
import type { Account } from "@/lib/api";
import { useSession } from "@/lib/auth/session";
import { cn } from "@/lib/utils";
import { useAccounts, useMe, useTrades } from "@/lib/queries";

export function Dashboard() {
  const session = useSession();
  const accounts = useAccounts();
  const account = useSelectedAccount();
  const name = session.status === "authenticated" ? session.user.displayName : "";

  return (
    <div className="flex flex-col gap-10">
      <h1 className="font-heading text-4xl font-semibold tracking-tight text-balance break-words motion-safe:animate-rise">Welcome, {name}</h1>
      {!accounts.data ? (
        <LoadState error={accounts.error} retry={() => void accounts.refetch()} />
      ) : account ? (
        <>
          <AccountSummary account={account} />
          <LatestTrades account={account} />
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
        <Amount value={account.startBalance} currency={account.currency} className="text-3xl font-medium sm:text-4xl" />
      </div>
      <Link href="/settings" className="text-sm underline decoration-gold decoration-2 underline-offset-4">
        Edit account
      </Link>
    </section>
  );
}

function LatestTrades({ account }: { account: Account }) {
  const me = useMe();
  const trades = useTrades({ accountId: account.id, size: 5 });
  if (!me.data || !trades.data) {
    return <LoadState error={me.error ?? trades.error} retry={() => void Promise.all([me.refetch(), trades.refetch()])} />;
  }
  if (trades.data.items.length === 0) return <NoTrades account={account} />;
  return (
    <section className="flex flex-col gap-4 motion-safe:animate-rise">
      <div className="flex items-baseline justify-between gap-4">
        <h2 className="font-heading text-2xl font-semibold">Latest trades</h2>
        <Link href="/trades" className="text-sm underline decoration-gold decoration-2 underline-offset-4">
          All trades
        </Link>
      </div>
      <TradeList trades={trades.data.items} currency={account.currency} timezone={me.data.timezone} />
    </section>
  );
}

function NoTrades({ account }: { account: Account }) {
  const demo = account.type === "DEMO";
  return (
    <section className="panel flex flex-col items-center gap-6 px-6 py-16 text-center motion-safe:animate-rise motion-safe:[animation-delay:120ms]">
      <svg viewBox="0 0 120 60" aria-hidden className="w-48 overflow-visible">
        <path
          d="M4 50 34 34 56 42 108 10"
          fill="none"
          strokeWidth="5"
          strokeLinecap="round"
          strokeLinejoin="round"
          pathLength="100"
          className="stroke-mint [stroke-dasharray:100] motion-safe:animate-draw"
        />
        <circle cx="108" cy="10" r="6" className="origin-center fill-gold [transform-box:fill-box] motion-safe:animate-stamp motion-safe:[animation-delay:1.3s]" />
      </svg>
      <div className="flex max-w-md flex-col gap-2">
        <h2 className="font-heading text-2xl font-semibold">{demo ? "Practice trading is coming" : "No trades yet"}</h2>
        <p className="text-pretty text-muted-foreground">
          {demo
            ? "You will buy and sell on the live chart with this virtual balance. That part is still being built."
            : "Add your first trade, and its profit or loss is worked out for you."}
        </p>
      </div>
      {!demo && (
        <Link href="/trades/new" className={cn(buttonVariants(), "h-11 px-5 text-base")}>
          Add trade
        </Link>
      )}
    </section>
  );
}
