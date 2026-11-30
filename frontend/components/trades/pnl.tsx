import type { Currency } from "@/lib/api";
import { UNIT } from "@/lib/accounts/labels";
import { formatPnl } from "@/lib/format";
import { cn } from "@/lib/utils";

export function Pnl({ value, currency, className }: { value: string; currency: Currency; className?: string }) {
  const text = formatPnl(value);
  return (
    <span
      className={cn(
        "font-mono whitespace-nowrap tabular-nums",
        text.startsWith("+") && "text-gold",
        text.startsWith("-") && "text-destructive",
        className,
      )}
    >
      {text} <span className="text-[0.75em] text-muted-foreground">{UNIT[currency]}</span>
    </span>
  );
}
