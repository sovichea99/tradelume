import type { FieldValues, Path, UseFormSetError } from "react-hook-form";

import { ApiError } from "@/lib/api";

/** Shows an API error next to its field, or above the submit button. */
export function showFormError<T extends FieldValues>(error: unknown, fields: Path<T>[], setError: UseFormSetError<T>) {
  if (error instanceof ApiError && error.code === "VALIDATION_ERROR") {
    const known = error.fieldErrors.filter(({ field }) => fields.includes(field as Path<T>));
    known.forEach(({ field, message }, index) => setError(field as Path<T>, { message: `This ${message}.` }, { shouldFocus: index === 0 }));
    if (known.length > 0) return;
  }
  setError("root", { message: describe(error) });
}

export function describe(error: unknown): string {
  if (!(error instanceof ApiError)) return "Something went wrong. Try again.";
  if (error.code === "RATE_LIMITED") return `Too many attempts. Try again in ${duration(error.retryAfter ?? 60)}.`;
  if (error.code === "INTERNAL_ERROR") return "Something went wrong on the server. Try again.";
  return error.message;
}

/** For data that could not be loaded. The user did nothing wrong, so server details would not help. */
export function describeLoadError(error: unknown): string {
  const explain = error instanceof ApiError && (error.code === "UNREACHABLE" || error.code === "RATE_LIMITED");
  return explain ? describe(error) : "This couldn't be loaded. Try again.";
}

function duration(seconds: number): string {
  if (seconds < 60) return seconds === 1 ? "1 second" : `${seconds} seconds`;
  const minutes = Math.ceil(seconds / 60);
  return minutes === 1 ? "1 minute" : `${minutes} minutes`;
}
