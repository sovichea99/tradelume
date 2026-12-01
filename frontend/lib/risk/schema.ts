import { z } from "zod";

import type { LotSizeInput } from "@/lib/api";

// These mirror docs/API.md. The server has the final say and does all of the math.
export const isAboveZero = (value: string) => /^\d+(\.\d+)?$/.test(value) && /[1-9]/.test(value);

function amount(digits: number, decimals: number, max: number, message: string) {
  const pattern = new RegExp(`^\\d{1,${digits}}(\\.\\d{1,${decimals}})?$`);
  return z
    .string()
    .trim()
    .refine((value) => pattern.test(value) && isAboveZero(value) && Number(value) <= max, message);
}

const PRICE_MESSAGE = "Enter a price above 0 and up to 1,000,000, with at most 5 decimals.";

export const lotSizeSchema = z
  .object({
    accountBalance: amount(10, 5, 1_000_000_000, "Enter a balance above 0 and up to 1,000,000,000, with at most 5 decimals."),
    riskPercent: amount(3, 2, 100, "Enter a percent above 0 and up to 100, with at most 2 decimals."),
    entryPrice: amount(7, 5, 1_000_000, PRICE_MESSAGE),
    stopLoss: amount(7, 5, 1_000_000, PRICE_MESSAGE),
  })
  .superRefine(({ entryPrice, stopLoss }, context) => {
    // Comparing is not math with money: "2650" and "2650.00" are the same price.
    if (isAboveZero(entryPrice) && isAboveZero(stopLoss) && Number(entryPrice) === Number(stopLoss)) {
      context.addIssue({ code: "custom", path: ["stopLoss"], message: "The stop loss can't be the entry price." });
    }
  });

export type LotSizeForm = z.infer<typeof lotSizeSchema>;

export const EMPTY: LotSizeForm = { accountBalance: "", riskPercent: "", entryPrice: "", stopLoss: "" };

/** Whether the form still shows the numbers a result was calculated from. */
export function isSameInput(form: Partial<LotSizeForm>, input: LotSizeInput): boolean {
  return (Object.keys(EMPTY) as (keyof LotSizeForm)[]).every((name) => (form[name] ?? "").trim() === input[name]);
}
