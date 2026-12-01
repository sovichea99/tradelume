"use client";

import { Plus } from "lucide-react";
import Link from "next/link";
import { useRouter, useSearchParams } from "next/navigation";

import { LoadState } from "@/components/app/load-state";
import { TradeList } from "@/components/trades/trade-list";
import { UsageNote } from "@/components/trades/usage-note";
import { buttonVariants } from "@/components/ui/button";
import { Input } from "@/components/ui/input";
import { NativeSelect } from "@/components/ui/native-select";
import { ApiError } from "@/lib/api";
import { useSelectedAccount } from "@/lib/accounts/selected";
import { useAccounts, useMe, useTags, useTrades } from "@/lib/queries";
import { PAGE_SIZE, readFilter, withParam } from "@/lib/trades/filter";
import { cn } from "@/lib/utils";

export function TradesPage() {
  const router = useRouter();
  const params = useSearchParams();
  const me = useMe();
  const accounts = useAccounts();
  const account = useSelectedAccount();
  const filter = readFilter(params);
  const tags = useTags();
  const trades = useTrades({ ...filter, accountId: account?.id, size: PAGE_SIZE }, account !== undefined);
  const change = (name: string, value: string) => router.replace(withParam(params, name, value), { scroll: false });
  const filtered = Boolean(filter.status || filter.side || filter.from || filter.to || filter.tagId);
  const error = me.error ?? accounts.error ?? trades.error;
  const retry = () => void Promise.all([me.refetch(), accounts.refetch(), account && trades.refetch()]);

  return (
    <div className="flex flex-col gap-8">
      <div className="flex flex-wrap items-end justify-between gap-4 motion-safe:animate-rise">
        <div className="flex flex-col gap-1">
          <h1 className="font-heading text-4xl font-semibold tracking-tight">Trades</h1>
          <UsageNote />
        </div>
        {account?.type === "PERSONAL" && (
          <Link href="/trades/new" className={cn(buttonVariants(), "h-11 px-5 text-base")}>
            <Plus />
            Add trade
          </Link>
        )}
      </div>

      {accounts.data && !account ? (
        <Empty title="Open an account first" text="Trades belong to an account.">
          <Link href="/dashboard" className={cn(buttonVariants(), "h-11 px-5 text-base")}>
            Open an account
          </Link>
        </Empty>
      ) : (
        <>
          <form className="grid grid-cols-2 gap-3 sm:flex sm:flex-wrap" onSubmit={(event) => event.preventDefault()} aria-label="Filter trades">
            <Filter label="Status" value={filter.status ?? ""} onChange={(value) => change("status", value)} options={[["", "Open and closed"], ["OPEN", "Open"], ["CLOSED", "Closed"]]} />
            <Filter label="Side" value={filter.side ?? ""} onChange={(value) => change("side", value)} options={[["", "Buy and sell"], ["BUY", "Buy"], ["SELL", "Sell"]]} />
            <DateFilter label="From" value={filter.from ?? ""} max={filter.to} onChange={(value) => change("from", value)} />
            <DateFilter label="To" value={filter.to ?? ""} min={filter.from} onChange={(value) => change("to", value)} />
            {tags.data && tags.data.length > 0 && (
              <Filter
                label="Tag"
                value={filter.tagId ?? ""}
                onChange={(value) => change("tag", value)}
                options={[["", "All tags"], ...tags.data.map(({ id, type, name }): [string, string] => [id, type === "MISTAKE" ? `${name} (mistake)` : name])]}
              />
            )}
            {filtered && (
              <Link href="/trades" className={cn(buttonVariants({ variant: "ghost" }), "h-10 self-end px-3")}>
                Clear filters
              </Link>
            )}
          </form>

          {trades.error instanceof ApiError && trades.error.status === 404 && filter.tagId ? (
            <Empty title="This tag doesn't exist" text="It may have been deleted. Clear the filters to see all trades." />
          ) : trades.data && me.data && account ? (
            trades.data.items.length > 0 ? (
              <>
                <TradeList trades={trades.data.items} currency={account.currency} timezone={me.data.timezone} />
                <Pages params={params} page={trades.data.page} total={trades.data.total} />
              </>
            ) : filtered ? (
              <Empty title="No trades match" text="Change or clear the filters to see more." />
            ) : trades.data.total > 0 ? (
              <Empty title="Nothing on this page" text="These trades moved to an earlier page.">
                <Link href="/trades" className={cn(buttonVariants(), "h-11 px-5 text-base")}>
                  Go to the first page
                </Link>
              </Empty>
            ) : account.type === "DEMO" ? (
              <Empty title="Practice trading is coming" text="You will buy and sell on the live chart with your virtual balance. To type in trades you made elsewhere, use a personal account." />
            ) : (
              <Empty title="No trades yet" text="Add the trades you made elsewhere. Profit and loss is worked out for you." />
            )
          ) : (
            <LoadState error={error} retry={retry} />
          )}
        </>
      )}
    </div>
  );
}

function Filter({ label, value, onChange, options }: { label: string; value: string; onChange: (value: string) => void; options: [string, string][] }) {
  return (
    <label className="flex flex-col gap-1.5 text-sm text-muted-foreground">
      {label}
      <NativeSelect value={value} onChange={(event) => onChange(event.target.value)} className="w-full text-foreground [&>select]:h-10">
        {options.map(([option, text]) => (
          <option key={option} value={option} className="bg-card">
            {text}
          </option>
        ))}
      </NativeSelect>
    </label>
  );
}

function DateFilter({ label, value, min, max, onChange }: { label: string; value: string; min?: string; max?: string; onChange: (value: string) => void }) {
  return (
    <label className="flex min-w-0 flex-col gap-1.5 text-sm text-muted-foreground">
      {label}
      <Input
        key={value}
        type="date"
        defaultValue={value}
        min={min ?? "2000-01-01"}
        max={max ?? "2100-12-31"}
        className="h-10 text-foreground"
        // While a date is being typed, the year passes through values like 0002.
        onBlur={(event) => event.target.validity.valid && event.target.value !== value && onChange(event.target.value)}
        onChange={(event) => event.target.validity.valid && event.target.value >= "2000" && onChange(event.target.value)}
      />
    </label>
  );
}

function Pages({ params, page, total }: { params: URLSearchParams; page: number; total: number }) {
  const last = Math.ceil(total / PAGE_SIZE);
  if (last <= 1) return null;
  return (
    <nav aria-label="Pages" className="flex items-center justify-between gap-4">
      {page > 0 ? (
        <Link href={withParam(params, "page", page === 1 ? "" : String(page))} className={cn(buttonVariants({ variant: "outline" }), "h-10 px-4")}>
          Newer
        </Link>
      ) : (
        <span />
      )}
      <span className="text-sm text-muted-foreground">
        Page {page + 1} of {last}
      </span>
      {page + 1 < last ? (
        <Link href={withParam(params, "page", String(page + 2))} className={cn(buttonVariants({ variant: "outline" }), "h-10 px-4")}>
          Older
        </Link>
      ) : (
        <span />
      )}
    </nav>
  );
}

function Empty({ title, text, children }: { title: string; text: string; children?: React.ReactNode }) {
  return (
    <section className="panel flex flex-col items-center gap-5 px-6 py-14 text-center motion-safe:animate-rise">
      <div className="flex max-w-md flex-col gap-2">
        <h2 className="font-heading text-2xl font-semibold">{title}</h2>
        <p className="text-pretty text-muted-foreground">{text}</p>
      </div>
      {children}
    </section>
  );
}
