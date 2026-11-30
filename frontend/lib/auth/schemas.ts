import { z } from "zod";

// These mirror docs/API.md. The server has the final say.
const MAX_PASSWORD_BYTES = 72;

const fitsBcrypt = (value: string) => new TextEncoder().encode(value).length <= MAX_PASSWORD_BYTES;

const email = z.string().trim().min(1, "Enter your email.").max(254, "This email is too long.").pipe(z.email("Enter an email like name@example.com."));

export const loginSchema = z.object({
  email,
  password: z.string().min(1, "Enter your password.").refine(fitsBcrypt, "This password is too long."),
});

export const registerSchema = z.object({
  displayName: z
    .string()
    .trim()
    .min(1, "Enter a name.")
    .max(100, "Use at most 100 characters.")
    .regex(/^\P{Cc}*$/u, "Remove the control characters."),
  email,
  password: z.string().min(8, "Use at least 8 characters.").refine(fitsBcrypt, "This password is too long."),
});
