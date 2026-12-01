import type { Currency } from "@/lib/api";
import { UNIT } from "@/lib/accounts/labels";
import { centsToDollars, formatMoney, roundToCents } from "@/lib/format";
import { cn } from "@/lib/utils";

/** An amount with its unit. A cent amount also shows its dollar value. */
export function Amount({ value, currency, className }: { value: string; currency: Currency; className?: string }) {
  return (
    <span className="flex flex-col">
      <span className={cn("font-mono break-all tabular-nums", className)}>
        {formatMoney(value)} <span className="text-[0.5em] text-muted-foreground">{UNIT[currency]}</span>
      </span>
      {currency === "USC" && <span className="text-sm text-muted-foreground">{formatMoney(roundToCents(centsToDollars(value)))} USD</span>}
    </span>
  );
}
