import { z } from "zod";

// These mirror docs/API.md. The server has the final say.
const NO_CONTROL = /^\P{Cc}*$/u;
const MONEY = /^\d{1,13}(\.\d{1,2})?$/;
const MONEY_MESSAGE = "Enter an amount like 10000 or 10000.50.";

const name = z.string().trim().min(1, "Enter a name.").max(100, "Use at most 100 characters.").regex(NO_CONTROL, "Remove the control characters.");

export const settingsSchema = z.object({
  displayName: name,
  timezone: z.string().min(1, "Choose a timezone."),
  dayCutoff: z.string().regex(/^([01]\d|2[0-3]):[0-5]\d$/, "Enter a time like 17:00."),
  dailyLossLimit: z
    .string()
    .trim()
    .refine((value) => value === "" || (MONEY.test(value) && /[1-9]/.test(value)), "Enter an amount above 0, or leave it empty."),
  maxTradesPerDay: z
    .string()
    .trim()
    .regex(/^(|[1-9]\d{0,2}|1000)$/, "Enter a number from 1 to 1000, or leave it empty."),
});

const broker = z.string().trim().max(100, "Use at most 100 characters.").regex(NO_CONTROL, "Remove the control characters.");
const balance = z.string().trim().regex(MONEY, MONEY_MESSAGE);

export const LEVERAGES = [100, 200, 400, 500, 1000, 2000] as const;
export const DEMO_BALANCE = {
  USD: { min: 10, max: 1000, presets: ["10", "100", "500", "1000"], hint: "10 to 1,000 dollars" },
  USC: { min: 1000, max: 10000, presets: ["1000", "2500", "5000", "10000"], hint: "1,000 to 10,000 cents (10 to 100 dollars)" },
} as const;

export const createAccountSchema = z
  .object({
    type: z.enum(["PERSONAL", "DEMO"]),
    currency: z.enum(["USD", "USC"]),
    name,
    broker,
    startBalance: balance,
    leverage: z.string(),
  })
  .refine(
    ({ type, currency, startBalance }) => {
      if (type === "PERSONAL") return true;
      const { min, max } = DEMO_BALANCE[currency];
      return Number(startBalance) >= min && Number(startBalance) <= max;
    },
    { path: ["startBalance"], error: ({ input }) => `Choose ${DEMO_BALANCE[(input as { currency: "USD" | "USC" }).currency].hint}.` },
  );

export const editAccountSchema = z.object({ name, broker, startBalance: balance });

export type SettingsForm = z.infer<typeof settingsSchema>;
export type CreateAccountForm = z.infer<typeof createAccountSchema>;
export type EditAccountForm = z.infer<typeof editAccountSchema>;
