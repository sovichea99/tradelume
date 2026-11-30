"use client";

import { useParams } from "next/navigation";
import { useState } from "react";

import { LoadState } from "@/components/app/load-state";
import { BackToTrades } from "@/components/trades/back-to-trades";
import { DeleteTrade } from "@/components/trades/delete-trade";
import { Pnl } from "@/components/trades/pnl";
import { Screenshot } from "@/components/trades/screenshot";
import { TradeForm } from "@/components/trades/trade-form";
import { Button } from "@/components/ui/button";
import { ApiError, type Account, type Trade } from "@/lib/api";
import { useAccounts, useMe, useTrade } from "@/lib/queries";
import { formatDate } from "@/lib/time";

export function EditTradePage() {
  const { id } = useParams<{ id: string }>();
  const me = useMe();
  const accounts = useAccounts();
  const trade = useTrade(id);
  const error = trade.error ?? me.error ?? accounts.error;
  const missing = trade.error instanceof ApiError && (trade.error.status === 404 || trade.error.status === 400);

  return (
    <div className="flex max-w-3xl flex-col gap-8">
      <div className="flex flex-col gap-2 motion-safe:animate-rise">
        <BackToTrades />
        <h1 className="font-heading text-4xl font-semibold tracking-tight">Trade</h1>
      </div>
      {missing ? (
        <p className="panel p-6">This trade doesn&apos;t exist. It may have been deleted.</p>
      ) : !trade.data || !me.data || !accounts.data ? (
        <LoadState error={error} retry={() => void Promise.all([trade.refetch(), me.refetch(), accounts.refetch()])} />
      ) : (
        <Editor
          key={`${id} ${me.data.timezone}`}
          latest={trade.data}
          timezone={me.data.timezone}
          account={accounts.data.find((account) => account.id === trade.data.accountId)}
          reload={() => void trade.refetch()}
        />
      )}
    </div>
  );
}

type EditorProps = { latest: Trade; account: Account | undefined; timezone: string; reload: () => void };

function Editor({ latest, account, timezone, reload }: EditorProps) {
  // What the form was filled with. A newer version replaces it only when the user asks.
  const [trade, setTrade] = useState(latest);
  if (!account || account.type !== "PERSONAL") {
    return (
      <>
        <p className="panel p-6">
          {account ? "Trades of a demo account can't be changed by hand." : "The account of this trade is archived, so the trade can't be changed."}
        </p>
        {latest.hasScreenshot && <Screenshot trade={latest} readOnly />}
      </>
    );
  }
  return (
    <>
      {trade.pnl !== null && trade.tradingDate && (
        <div className="panel flex flex-wrap items-end justify-between gap-4 p-6 motion-safe:animate-rise sm:px-8">
          <div className="flex flex-col gap-1">
            <span className="text-sm text-muted-foreground">Net P/L</span>
            <Pnl value={trade.pnl} currency={account.currency} className="text-3xl font-medium sm:text-4xl" />
          </div>
          <span className="text-sm text-muted-foreground">Trading day {formatDate(trade.tradingDate)}</span>
        </div>
      )}
      {latest.version !== trade.version && (
        <div role="alert" className="panel flex flex-wrap items-center justify-between gap-4 border-gold p-5">
          <p>This trade was changed somewhere else. Loading the newer version discards what you typed here.</p>
          <Button className="h-11 px-5" onClick={() => setTrade(latest)}>
            Load newer version
          </Button>
        </div>
      )}
      <TradeForm key={trade.version} account={account} timezone={timezone} trade={trade} onSaved={setTrade} onConflict={reload}>
        <DeleteTrade trade={trade} />
      </TradeForm>
      <Screenshot trade={latest} />
    </>
  );
}
