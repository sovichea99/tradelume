import { cn } from "@/lib/utils";

const WEEKDAYS = ["Mon", "Tue", "Wed", "Thu", "Fri"];

/** Example month, weekdays of November 2026. The bar height is relative to the largest day. */
const DAYS = [
  { day: 2, pnl: "+54.30", size: 30 },
  { day: 3, pnl: "+18.75", size: 10 },
  { day: 4, pnl: "-42.10", size: 23 },
  { day: 5, pnl: "+96.40", size: 53 },
  { day: 6, pnl: "0.00", size: 0 },
  { day: 9, pnl: "+120.00", size: 66 },
  { day: 10, pnl: "-65.20", size: 36 },
  { day: 11, pnl: "+33.60", size: 18 },
  { day: 12, pnl: "+74.15", size: 41 },
  { day: 13, pnl: "-28.90", size: 16 },
  { day: 16, pnl: "+182.40", size: 100 },
  { day: 17, pnl: "+41.00", size: 22 },
  { day: 18, pnl: "-88.35", size: 48 },
  { day: 19, pnl: "+59.80", size: 33 },
  { day: 20, pnl: "+12.25", size: 7 },
  { day: 23, pnl: "-36.45", size: 20 },
  { day: 24, pnl: "+110.70", size: 61 },
  { day: 25, pnl: "+67.90", size: 37 },
  { day: 26, pnl: "0.00", size: 0 },
  { day: 27, pnl: "+45.55", size: 25 },
];

export function MonthTray() {
  return (
    <figure className="panel p-3 sm:p-6">
      <figcaption className="flex items-baseline justify-between gap-4 pb-4">
        <span className="text-sm text-muted-foreground">November 2026, example</span>
        <span className="font-mono text-2xl font-medium tabular-nums">+655.80</span>
      </figcaption>
      <div className="grid grid-cols-5 gap-1 sm:gap-1.5">
        {WEEKDAYS.map((weekday) => (
          <span key={weekday} className="pb-1 text-xs text-muted-foreground">
            {weekday}
          </span>
        ))}
        {DAYS.map(({ day, pnl, size }) => (
          <div
            key={day}
            className="flex h-24 flex-col rounded-lg border bg-background/40 p-1.5 transition-transform duration-300 hover:-translate-y-1 motion-reduce:transition-none motion-reduce:hover:translate-y-0 sm:h-28 sm:p-2.5"
          >
            <span className="text-xs text-muted-foreground">{day}</span>
            <span className="font-mono text-[0.6875rem] font-medium tabular-nums sm:text-sm">{pnl}</span>
            <span aria-hidden className="mt-2 flex min-h-0 flex-1 items-end">
              {size > 0 && (
                <span
                  style={{ height: `${size}%` }}
                  className={cn(
                    "block min-h-1 w-full rounded-[3px] motion-safe:animate-cast on-scroll",
                    pnl.startsWith("+") ? "bg-gold" : "border border-muted-foreground",
                  )}
                />
              )}
            </span>
          </div>
        ))}
      </div>
    </figure>
  );
}
