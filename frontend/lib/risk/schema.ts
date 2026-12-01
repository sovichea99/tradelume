import { z } from "zod";

import type { LotSizeInput } from "@/lib/api";

// Only the obvious mistakes. The server checks the limits and does all of the math.
export const isAboveZero = (value: string) => /^\d+(\.\d+)?$/.test(value) && /[1-9]/.test(value);
const aboveZero = (message: string) => z.string().trim().refine(isAboveZero, message);

export const lotSizeSchema = z
  .object({
    accountBalance: aboveZero("Enter a balance above 0, like 1000.50."),
    riskPercent: aboveZero("Enter a percent above 0, like 1."),
    entryPrice: aboveZero("Enter a price above 0, like 2650.00."),
    stopLoss: aboveZero("Enter a price above 0, like 2645.00."),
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
