// Months are "yyyy-MM" and days "yyyy-MM-dd". They are plain dates, so no timezone applies.

const FIRST = "2000-01";
const LAST = "2100-12";

export function isMonth(value: string | null): value is string {
  return value !== null && /^\d{4}-(0[1-9]|1[0-2])$/.test(value) && value >= FIRST && value <= LAST;
}

/** Returns null outside the months the API knows. */
export function addMonths(month: string, count: number): string | null {
  const [year, number] = month.split("-").map(Number);
  const result = new Date(Date.UTC(year, number - 1 + count, 1)).toISOString().slice(0, 7);
  return isMonth(result) ? result : null;
}

export function formatMonth(month: string): string {
  return new Intl.DateTimeFormat("en-GB", { timeZone: "UTC", month: "long", year: "numeric" }).format(new Date(`${month}-01T00:00:00Z`));
}

/** The weeks of a month from Monday to Sunday. Days of the neighbouring months are null. */
export function weeksOf(month: string): (string | null)[][] {
  const [year, number] = month.split("-").map(Number);
  const length = new Date(Date.UTC(year, number, 0)).getUTCDate();
  const before = (new Date(Date.UTC(year, number - 1, 1)).getUTCDay() + 6) % 7;
  const cells: (string | null)[] = Array(before).fill(null);
  for (let day = 1; day <= length; day++) cells.push(`${month}-${String(day).padStart(2, "0")}`);
  while (cells.length % 7 !== 0) cells.push(null);
  return Array.from({ length: cells.length / 7 }, (_, week) => cells.slice(week * 7, week * 7 + 7));
}
