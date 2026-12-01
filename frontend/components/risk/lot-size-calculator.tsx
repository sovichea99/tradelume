"use client";

import { zodResolver } from "@hookform/resolvers/zod";
import { useMutation } from "@tanstack/react-query";
import { TriangleAlert } from "lucide-react";
import Link from "next/link";
import { useEffect, useId, useRef, useState } from "react";
import { useForm, useWatch } from "react-hook-form";

import { Amount } from "@/components/accounts/amount";
import { TextField } from "@/components/form/text-field";
import { Button, buttonVariants } from "@/components/ui/button";
import { FieldError, FieldGroup } from "@/components/ui/field";
import { UNIT } from "@/lib/accounts/labels";
import { useSelectedAccount } from "@/lib/accounts/selected";
import { api, type Currency, type LotSize, type LotSizeInput, type LotSizeWarning } from "@/lib/api";
import { showFormError } from "@/lib/form-error";
import { formatMoney, roundToCents } from "@/lib/format";
import { usePrices } from "@/lib/price/socket";
import { useAccounts, useOverview } from "@/lib/queries";
import { EMPTY, isAboveZero, isSameInput, lotSizeSchema, type LotSizeForm as Values } from "@/lib/risk/schema";
import { newTradeHref } from "@/lib/trades/prefill";
import { cn } from "@/lib/utils";

/** A result belongs to the account it was calculated for, because the unit comes from that account. */
type Calculation = { input: LotSizeInput; accountId?: string; currency?: Currency };
type Shown = Calculation & { result: LotSize };

/** Finds the lot that loses the chosen risk at the stop loss. The server does the math and saves nothing. */
export function LotSizeCalculator() {
  // Next.js can keep another copy of this page in memory, hidden. Equal ids would mix up their labels.
  const id = useId();
  const accounts = useAccounts();
  const account = useSelectedAccount();
  // Without a period this is the balance after every closed trade, as on the dashboard.
  const overview = useOverview(account?.id ?? "", undefined, account !== undefined);
  const loaded = account && overview.data?.accountId === account.id ? roundToCents(overview.data.endBalance) : undefined;
  const balance = loaded !== undefined && isAboveZero(loaded) ? loaded : "";

  const form = useForm<Values>({ resolver: zodResolver(lotSizeSchema), defaultValues: EMPTY });
  const { errors } = form.formState;
  const values = useWatch({ control: form.control });
  const [shown, setShown] = useState<Shown | null>(null);
  const calculate = useMutation({
    mutationFn: ({ input }: Calculation) => api.lotSize(input),
    onSuccess: (result, calculation) => setShown({ ...calculation, result }),
    onError: (error) => showFormError(error, ["accountBalance", "riskPercent", "entryPrice", "stopLoss"], form.setError),
  });

  // The balance follows the account until the user types another one. Another account may count in cents,
  // so switching replaces a typed balance too.
  const filled = useRef<{ accountId?: string; balance: string }>({ balance: "" });
  useEffect(() => {
    const switched = filled.current.accountId !== account?.id;
    const typed = form.getValues("accountBalance") !== filled.current.balance;
    filled.current = { accountId: account?.id, balance };
    if (switched || !typed) form.resetField("accountBalance", { defaultValue: balance });
  }, [account?.id, balance, form]);

  const submit = form.handleSubmit((input) => calculate.mutate({ input, accountId: account?.id, currency: account?.currency }));
  const result = shown?.accountId === account?.id ? shown : null;
  const price = { inputMode: "decimal", autoComplete: "off" } as const;

  let balanceHint: React.ReactNode;
  if (!account) balanceHint = accounts.isPending ? "Loading your balance…" : "Type the balance of your account.";
  else if (loaded === undefined) balanceHint = overview.isError ? `The balance of ${account.name} couldn't be loaded. Type it in.` : `Loading the balance of ${account.name}…`;
  else if (!balance) balanceHint = `The balance of ${account.name} isn't above 0. Type the balance to use.`;
  else if ((values.accountBalance ?? "").trim() !== balance) {
    balanceHint = (
      <button
        type="button"
        className="text-left break-words underline decoration-gold underline-offset-4"
        onClick={() => form.resetField("accountBalance", { defaultValue: balance })}
      >
        Use the balance of {account.name}, {formatMoney(balance)} {UNIT[account.currency]}
      </button>
    );
  } else balanceHint = `The balance of ${account.name} after its closed trades.`;

  return (
    <section aria-labelledby={`${id}-title`} className="panel flex min-w-0 flex-col gap-6 p-5 motion-safe:animate-rise sm:p-6">
      <div className="flex flex-col gap-1">
        <h2 id={`${id}-title`} className="font-heading text-xl font-semibold">
          Lot size
        </h2>
        <p className="text-sm text-pretty text-muted-foreground">The lot that loses your chosen risk at the stop loss. Nothing is saved.</p>
      </div>

      <form noValidate onSubmit={submit} className="flex flex-col gap-6">
        <FieldGroup className="gap-6">
          <div className="grid gap-5 sm:grid-cols-2 lg:grid-cols-1">
            <TextField
              id={`${id}-balance`}
              label={account ? `Account balance (${UNIT[account.currency]})` : "Account balance"}
              {...price}
              hint={balanceHint}
              error={errors.accountBalance?.message}
              {...form.register("accountBalance")}
            />
            <TextField
              id={`${id}-risk`}
              label="Risk (%)"
              {...price}
              hint="The part of the balance you accept to lose."
              error={errors.riskPercent?.message}
              {...form.register("riskPercent")}
            />
            <TextField
              id={`${id}-entry`}
              label="Entry price"
              {...price}
              hint={<LivePrice onUse={(live) => form.setValue("entryPrice", live, { shouldDirty: true, shouldValidate: true })} />}
              error={errors.entryPrice?.message}
              {...form.register("entryPrice")}
            />
            <TextField id={`${id}-stop`} label="Stop loss" {...price} error={errors.stopLoss?.message} {...form.register("stopLoss")} />
          </div>
          <div className="flex flex-col gap-3">
            <FieldError>{errors.root?.message}</FieldError>
            <Button type="submit" disabled={calculate.isPending} className="h-11 w-full px-5 text-base sm:w-fit lg:w-full">
              {calculate.isPending ? "Calculating…" : "Calculate"}
            </Button>
          </div>
        </FieldGroup>
      </form>

      <div aria-live="polite">{result && <Result shown={result} outdated={!isSameInput(values, result.input)} canTrade={account?.type === "PERSONAL"} />}</div>
    </section>
  );
}

/** Fills in the entry from the price the chart already has. Buying pays the ask, selling gets the bid. */
function LivePrice({ onUse }: { onUse: (price: string) => void }) {
  const { connection, update } = usePrices();
  if (connection !== "open" || update?.status !== "LIVE" || !update.bid || !update.ask) return "No live price right now.";
  const { bid, ask } = update;
  return (
    <span className="flex flex-col gap-1.5">
      Use the live price:
      <span className="flex flex-wrap gap-2">
        <Button type="button" variant="outline" size="lg" className="font-mono" onClick={() => onUse(ask)}>
          Buy {formatMoney(ask)}
        </Button>
        <Button type="button" variant="outline" size="lg" className="font-mono" onClick={() => onUse(bid)}>
          Sell {formatMoney(bid)}
        </Button>
      </span>
    </span>
  );
}

function Result({ shown, outdated, canTrade }: { shown: Shown; outdated: boolean; canTrade: boolean }) {
  const { input, result, currency } = shown;
  const lots = currency === "USC" ? "cent lots" : "lots";
  return (
    <div className={cn("flex flex-col gap-4 transition-opacity motion-safe:animate-rise", outdated && "opacity-60")}>
      <dl className="grid gap-px overflow-hidden rounded-[1.1rem] border bg-border sm:grid-cols-3 lg:grid-cols-2">
        <Figure label={currency === "USC" ? "Lot (cent lots)" : "Lot"} note="Rounded down to 0.01." className="lg:col-span-2">
          <span className="font-mono text-4xl font-medium tabular-nums">{formatMoney(result.lot)}</span>
        </Figure>
        <Figure label="Risk amount" note={`${input.riskPercent}% of ${formatMoney(input.accountBalance)}.`}>
          <Money value={result.riskAmount} currency={currency} />
        </Figure>
        <Figure label="Actual risk" note="What this lot loses at the stop loss.">
          <Money value={result.actualRisk} currency={currency} />
        </Figure>
      </dl>
      {result.warnings.length > 0 && (
        <ul className="flex flex-col gap-2">
          {result.warnings.map((code) => (
            <li key={code} className="flex gap-2.5 rounded-xl border border-molten/50 bg-molten/10 p-3 text-sm text-pretty">
              <TriangleAlert aria-hidden className="mt-0.5 size-4 shrink-0 text-molten" />
              <span>{WARNINGS[code]?.(input, lots)}</span>
            </li>
          ))}
        </ul>
      )}
      {canTrade && !outdated && isAboveZero(result.lot) && (
        <Link
          href={newTradeHref({
            // A stop below the entry protects a buy, a stop above it a sell.
            side: Number(input.stopLoss) < Number(input.entryPrice) ? "BUY" : "SELL",
            lot: result.lot,
            entryPrice: input.entryPrice,
            stopLoss: input.stopLoss,
          })}
          className={cn(buttonVariants({ variant: "outline" }), "h-11 px-5 text-base")}
        >
          Use for a trade
        </Link>
      )}
      {outdated && <p className="text-sm text-muted-foreground">These numbers are for the earlier inputs. Calculate again to update them.</p>}
    </div>
  );
}

// The minimum lot copy must not suggest that the shown risk amount pays for 0.01 lot: rounded, it can look like it does.
const WARNINGS: Record<LotSizeWarning, (input: LotSizeInput, lots: string) => React.ReactNode> = {
  BELOW_MIN_LOT: () => (
    <>
      <strong className="font-medium">Below the smallest lot.</strong> The risk is too small for 0.01, the smallest lot, at this stop loss.
    </>
  ),
  ABOVE_MAX_LOT: (_, lots) => (
    <>
      <strong className="font-medium">Capped at 1000 {lots}.</strong> That is the largest lot. The actual risk is for 1000 {lots}.
    </>
  ),
  HIGH_RISK: ({ riskPercent }) => (
    <>
      <strong className="font-medium">High risk.</strong> You are risking {riskPercent}% of the balance, more than 2%.
    </>
  ),
};

function Figure({ label, note, className, children }: { label: string; note: string; className?: string; children: React.ReactNode }) {
  return (
    <div className={cn("flex min-w-0 flex-col gap-1 bg-card/90 p-4", className)}>
      <dt className="text-sm text-muted-foreground">{label}</dt>
      <dd className="break-words">{children}</dd>
      <dd className="text-xs text-pretty text-muted-foreground">{note}</dd>
    </div>
  );
}

/** Without an account the unit is whatever the typed balance was in. */
function Money({ value, currency }: { value: string; currency?: Currency }) {
  if (currency) return <Amount value={value} currency={currency} className="text-xl font-medium" />;
  return <span className="font-mono text-xl font-medium break-all tabular-nums">{formatMoney(value)}</span>;
}
