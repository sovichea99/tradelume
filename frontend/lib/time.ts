// The user's timezone comes from Settings, never from the browser.

const formatters = new Map<string, Intl.DateTimeFormat>();

function partsFormatter(timezone: string): Intl.DateTimeFormat {
  let formatter = formatters.get(timezone);
  if (!formatter) {
    formatter = new Intl.DateTimeFormat("en-US", {
      timeZone: timezone,
      calendar: "gregory",
      numberingSystem: "latn",
      hourCycle: "h23",
      year: "numeric",
      month: "2-digit",
      day: "2-digit",
      hour: "2-digit",
      minute: "2-digit",
      second: "2-digit",
    });
    formatters.set(timezone, formatter);
  }
  return formatter;
}

/** The local time of a moment, as the value of an <input type="datetime-local" step="1">. */
export function toLocalInput(moment: string | Date, timezone: string): string {
  const parts = Object.fromEntries(
    partsFormatter(timezone)
      .formatToParts(new Date(moment))
      .map(({ type, value }) => [type, value]),
  );
  return `${parts.year.padStart(4, "0")}-${parts.month}-${parts.day}T${parts.hour}:${parts.minute}:${parts.second}`;
}

const LOCAL = /^\d{4}-\d{2}-\d{2}T\d{2}:\d{2}(:\d{2})?$/;

/**
 * The moment of a local time in UTC, or null if there is none: the value is not a time, or the clock
 * skips it when daylight saving time starts. A time that happens twice means the first one.
 */
export function fromLocalInput(local: string, timezone: string): string | null {
  if (!LOCAL.test(local)) return null;
  const value = local.length === 16 ? `${local}:00` : local;
  const asUtc = Date.parse(`${value}Z`);
  if (Number.isNaN(asUtc)) return null;
  const offsetAt = (time: number) => Date.parse(`${toLocalInput(new Date(time), timezone)}Z`) - time;
  // Any clock change near the moment lies between these two.
  const day = 24 * 60 * 60 * 1000;
  const candidates = [asUtc - offsetAt(asUtc - day), asUtc - offsetAt(asUtc + day)].sort((a, b) => a - b);
  const match = candidates.find((time) => toLocalInput(new Date(time), timezone) === value);
  return match === undefined ? null : new Date(match).toISOString();
}

export function formatDateTime(moment: string, timezone: string): string {
  return new Intl.DateTimeFormat("en-GB", { timeZone: timezone, day: "numeric", month: "short", year: "numeric", hour: "2-digit", minute: "2-digit" }).format(
    new Date(moment),
  );
}

/** A trading date is a plain date, so no timezone applies. */
export function formatDate(date: string): string {
  return new Intl.DateTimeFormat("en-GB", { timeZone: "UTC", day: "numeric", month: "short", year: "numeric" }).format(new Date(`${date}T00:00:00Z`));
}
