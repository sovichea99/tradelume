import type { TradeFilter } from "@/lib/api";

export const PAGE_SIZE = 20;
const UUID = /^[0-9a-f]{8}(-[0-9a-f]{4}){3}-[0-9a-f]{12}$/;
const DATE = /^\d{4}-\d{2}-\d{2}$/;

/** Reads the filter from the address bar. Values that make no sense are left out. */
export function readFilter(params: URLSearchParams): Omit<TradeFilter, "accountId" | "size"> {
  const status = params.get("status");
  const side = params.get("side");
  const from = params.get("from") ?? "";
  const to = params.get("to") ?? "";
  const tagId = params.get("tag") ?? "";
  const page = Number(params.get("page") ?? "1");
  return {
    status: status === "OPEN" || status === "CLOSED" ? status : undefined,
    side: side === "BUY" || side === "SELL" ? side : undefined,
    from: DATE.test(from) ? from : undefined,
    to: DATE.test(to) ? to : undefined,
    tagId: UUID.test(tagId) ? tagId : undefined,
    page: Number.isInteger(page) && page >= 1 && page <= 100_000 ? page - 1 : 0,
  };
}

/** The address with one part of the filter changed. Changing anything but the page starts at page 1. */
export function withParam(params: URLSearchParams, name: string, value: string): string {
  const next = new URLSearchParams(params);
  if (name !== "page") next.delete("page");
  if (value) next.set(name, value);
  else next.delete(name);
  const query = next.toString();
  return query ? `/trades?${query}` : "/trades";
}
