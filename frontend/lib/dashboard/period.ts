export const PERIODS = [
  { value: "all", label: "All time" },
  { value: "year", label: "This year" },
  { value: "month", label: "This month" },
  { value: "30d", label: "Last 30 days" },
] as const;

export type Period = (typeof PERIODS)[number]["value"];

export function readPeriod(value: string | null): Period {
  return PERIODS.find((period) => period.value === value)?.value ?? "all";
}

/** The first trading date of a period. Today is the trading date of the user, from the server. */
export function periodStart(period: Period, today: string): string | undefined {
  switch (period) {
    case "all":
      return undefined;
    case "year":
      return `${today.slice(0, 4)}-01-01`;
    case "month":
      return `${today.slice(0, 7)}-01`;
    case "30d":
      return new Date(Date.parse(`${today}T00:00:00Z`) - 29 * 24 * 60 * 60 * 1000).toISOString().slice(0, 10);
  }
}
