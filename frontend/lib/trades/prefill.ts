import type { TradeSide } from "@/lib/api";
import type { TradeForm } from "@/lib/trades/schema";

const LOT = /^\d{1,4}(\.\d{1,2})?$/;
const PRICE = /^\d{1,7}(\.\d{1,5})?$/;

export type Prefill = Partial<Pick<TradeForm, "side" | "lot" | "entryPrice" | "stopLoss">>;

/** The address of a new trade with some fields filled in. */
export function newTradeHref(values: { side: TradeSide; lot: string; entryPrice: string; stopLoss: string }): string {
  return `/trades/new?${new URLSearchParams({ side: values.side, lot: values.lot, entry: values.entryPrice, stop: values.stopLoss })}`;
}

/** Reads the fields from the address bar. Values that make no sense are left out; the form checks the rest. */
export function readPrefill(params: URLSearchParams): Prefill {
  const read = (name: string, pattern: RegExp) => {
    const value = params.get(name);
    return value !== null && pattern.test(value) ? value : undefined;
  };
  const side = params.get("side");
  const all = {
    side: side === "BUY" || side === "SELL" ? side : undefined,
    lot: read("lot", LOT),
    entryPrice: read("entry", PRICE),
    stopLoss: read("stop", PRICE),
  } as const;
  return Object.fromEntries(Object.entries(all).filter(([, value]) => value !== undefined)) as Prefill;
}
