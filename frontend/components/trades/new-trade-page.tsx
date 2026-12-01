"use client";

import { useSearchParams } from "next/navigation";
import { useMemo } from "react";

import { LoadState } from "@/components/app/load-state";
import { BackToTrades } from "@/components/trades/back-to-trades";
import { TradeForm } from "@/components/trades/trade-form";
import { UsageNote } from "@/components/trades/usage-note";
import { useSelectedAccount } from "@/lib/accounts/selected";
import { useAccounts, useMe } from "@/lib/queries";
import { readPrefill } from "@/lib/trades/prefill";

export function NewTradePage() {
  const params = useSearchParams();
  const prefill = useMemo(() => readPrefill(params), [params]);
  const me = useMe();
  const accounts = useAccounts();
  const account = useSelectedAccount();

  return (
    <div className="flex max-w-3xl flex-col gap-8">
      <div className="flex flex-col gap-2 motion-safe:animate-rise">
        <BackToTrades />
        <h1 className="font-heading text-4xl font-semibold tracking-tight">Add trade</h1>
        {account?.type === "PERSONAL" && <p className="text-muted-foreground">To {account.name}.</p>}
        <UsageNote />
      </div>
      {!me.data || !accounts.data ? (
        <LoadState error={me.error ?? accounts.error} retry={() => void Promise.all([me.refetch(), accounts.refetch()])} />
      ) : account?.type === "PERSONAL" ? (
        <TradeForm key={`${account.id} ${me.data.timezone} ${params}`} account={account} timezone={me.data.timezone} trade={null} prefill={prefill} />
      ) : (
        <p className="panel p-6 text-pretty">
          {account
            ? "Trades can't be typed into a demo account. Choose a personal account at the top of the page, or add one in Settings."
            : "Open a personal account first. You can do that on the dashboard."}
        </p>
      )}
    </div>
  );
}
