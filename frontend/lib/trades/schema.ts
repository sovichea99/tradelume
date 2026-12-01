import { z } from "zod";

import type { Trade, TradeFields } from "@/lib/api";
import { fromLocalInput, toLocalInput } from "@/lib/time";

// These mirror docs/API.md. The server has the final say.
const MAX = 1_000_000;
export const MAX_TAGS = 10;
const PRICE = /^\d{1,7}(\.\d{1,5})?$/;
const isPrice = (value: string) => PRICE.test(value) && Number(value) > 0 && Number(value) <= MAX;
const PRICE_MESSAGE = "Enter a price like 2650.00.";

const price = z.string().trim().refine(isPrice, PRICE_MESSAGE);
const optionalPrice = z
  .string()
  .trim()
  .refine((value) => value === "" || isPrice(value), PRICE_MESSAGE);

export const tradeSchema = z
  .object({
    side: z.enum(["BUY", "SELL"]),
    lot: z
      .string()
      .trim()
      .refine((value) => /^\d{1,4}(\.\d{1,2})?$/.test(value) && Number(value) >= 0.01 && Number(value) <= 1000, "Enter a lot from 0.01 to 1000."),
    entryPrice: price,
    stopLoss: optionalPrice,
    takeProfit: optionalPrice,
    openedAt: z.string().min(1, "Enter when the trade was opened."),
    closed: z.boolean(),
    exitPrice: optionalPrice,
    closedAt: z.string(),
    fees: z
      .string()
      .trim()
      .refine((value) => value === "" || (/^-?\d{1,7}(\.\d{1,5})?$/.test(value) && Math.abs(Number(value)) <= MAX), "Enter an amount like 0.70, or -0.70 for a credit."),
    notes: z.string().max(5000, "Use at most 5000 characters."),
    emotion: z.string().trim().max(100, "Use at most 100 characters."),
    rating: z.string(),
    tagIds: z.array(z.string()).max(MAX_TAGS, `Choose at most ${MAX_TAGS} tags.`),
  })
  .superRefine((values, context) => {
    if (!values.closed) return;
    if (values.exitPrice === "") context.addIssue({ code: "custom", path: ["exitPrice"], message: "Enter the price the trade closed at." });
    if (values.closedAt === "") context.addIssue({ code: "custom", path: ["closedAt"], message: "Enter when the trade was closed." });
    else if (values.closedAt < values.openedAt && values.openedAt !== "") {
      context.addIssue({ code: "custom", path: ["closedAt"], message: "The trade can't close before it was opened." });
    }
  });

export type TradeForm = z.infer<typeof tradeSchema>;

export function toForm(trade: Trade | null, timezone: string, prefill?: Partial<TradeForm>): TradeForm {
  return {
    side: trade?.side ?? "BUY",
    lot: trade?.lot ?? "",
    entryPrice: trade?.entryPrice ?? "",
    stopLoss: trade?.stopLoss ?? "",
    takeProfit: trade?.takeProfit ?? "",
    openedAt: trade ? toLocalInput(trade.openedAt, timezone) : toLocalInput(new Date(), timezone),
    closed: trade?.status === "CLOSED",
    exitPrice: trade?.exitPrice ?? "",
    closedAt: trade?.closedAt ? toLocalInput(trade.closedAt, timezone) : "",
    fees: trade?.fees ?? "",
    notes: trade?.notes ?? "",
    emotion: trade?.emotion ?? "",
    rating: trade?.rating?.toString() ?? "",
    tagIds: trade?.tags.map(({ id }) => id) ?? [],
    ...prefill,
  };
}

/** The moment of a time field, or null if the clock skips it. An unchanged time keeps its exact original value. */
export function toMoment(local: string, original: string | null | undefined, timezone: string): string | null {
  if (original && toLocalInput(original, timezone) === (local.length === 16 ? `${local}:00` : local)) return original;
  return fromLocalInput(local, timezone);
}

export function toFields(form: TradeForm, openedAt: string, closedAt: string | null): TradeFields {
  return {
    side: form.side,
    lot: form.lot,
    entryPrice: form.entryPrice,
    exitPrice: form.closed ? form.exitPrice : null,
    stopLoss: form.stopLoss || null,
    takeProfit: form.takeProfit || null,
    fees: form.fees || "0",
    openedAt,
    closedAt,
    notes: form.notes || null,
    emotion: form.emotion || null,
    rating: form.rating ? Number(form.rating) : null,
    tagIds: form.tagIds,
  };
}
