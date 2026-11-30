import type { Account, AccountType, Currency } from "@/lib/api";

export const TYPE_LABEL: Record<AccountType, string> = { PERSONAL: "Personal", DEMO: "Demo" };
export const CURRENCY_LABEL: Record<Currency, string> = { USD: "Dollar", USC: "Cent" };
/** The unit after an amount. */
export const UNIT: Record<Currency, string> = { USD: "USD", USC: "cents" };

export function describeAccount({ type, currency, leverage }: Account): string {
  const kind = type === "DEMO" ? "Demo, virtual money" : "Personal";
  return [kind, `${CURRENCY_LABEL[currency]} account`, leverage && `Leverage 1:${leverage}`].filter(Boolean).join(", ");
}
