import Link from "next/link";

import { UNIT } from "@/lib/accounts/labels";
import type { DaySummary, MonthSummary } from "@/lib/api";
import { weeksOf } from "@/lib/calendar/month";
import { formatCompactPnl, formatPnl } from "@/lib/format";
import { formatDate } from "@/lib/time";
import { cn } from "@/lib/utils";

const WEEKDAYS = ["Monday", "Tuesday", "Wednesday", "Thursday", "Friday", "Saturday", "Sunday"];

/** Gains are solid bars, losses hollow ones, and the sign is always written out. */
export function MonthGrid({ summary }: { summary: MonthSummary }) {
  const days = new Map(summary.days.map((day) => [day.date, day]));
  // Only for the size of the bars.
  const largest = Math.max(...summary.days.map((day) => Math.abs(Number(day.pnl))), 0);
  return (
    <div className="panel p-2 sm:p-5">
      <table className="w-full table-fixed border-separate border-spacing-0.5 sm:border-spacing-1.5">
        <thead>
          <tr>
            {WEEKDAYS.map((weekday) => (
              <th key={weekday} scope="col" className="pb-1 text-left text-xs font-normal text-muted-foreground sm:pl-1 sm:text-sm">
                <abbr title={weekday} className="no-underline">
                  {weekday.slice(0, 3)}
                </abbr>
              </th>
            ))}
          </tr>
        </thead>
        <tbody>
          {weeksOf(summary.month).map((week, index) => (
            <tr key={index}>
              {week.map((date, weekday) => (
                <td key={date ?? `empty ${weekday}`} className="p-0 align-top">
                  {date && <Day date={date} today={date === summary.today} day={days.get(date)} unit={UNIT[summary.currency]} largest={largest} />}
                </td>
              ))}
            </tr>
          ))}
        </tbody>
      </table>
    </div>
  );
}

type DayProps = { date: string; today: boolean; day?: DaySummary; unit: string; largest: number };

function Day({ date, today, day, unit, largest }: DayProps) {
  const box = cn("flex h-20 flex-col rounded-lg border p-1 sm:h-28 sm:p-2.5", today ? "border-gold" : "border-border/60", day && "bg-background/40");
  const number = (
    <span className={cn("text-xs text-muted-foreground sm:text-sm", today && "font-semibold text-gold")}>
      {Number(date.slice(-2))}
      {today && <span className="sr-only"> (today)</span>}
    </span>
  );
  if (!day) return <div className={box}>{number}</div>;

  const pnl = formatPnl(day.pnl);
  // However small, a gain or loss has a visible bar.
  const size = pnl === "0.00" ? 0 : Math.max(1, Math.round((Math.abs(Number(day.pnl)) / largest) * 100));
  const trades = day.tradeCount === 1 ? "1 trade" : `${day.tradeCount} trades`;
  return (
    <Link
      href={`/trades?status=CLOSED&from=${date}&to=${date}`}
      aria-label={`${formatDate(date)}${today ? ", today" : ""}: ${pnl} ${unit}, ${trades}`}
      className={cn(box, "transition-transform duration-300 outline-none hover:-translate-y-0.5 hover:border-gold focus-visible:border-gold focus-visible:ring-3 focus-visible:ring-ring/50 motion-reduce:transition-none motion-reduce:hover:translate-y-0")}
    >
      {number}
      <span className={cn("truncate font-mono text-[0.625rem] font-medium tabular-nums sm:text-sm", pnl.startsWith("+") && "text-gold", pnl.startsWith("-") && "text-destructive")}>
        <span className="lg:hidden">{formatCompactPnl(day.pnl)}</span>
        <span className="max-lg:hidden">{pnl}</span>
      </span>
      <span className="truncate text-xs text-muted-foreground max-sm:hidden">{trades}</span>
      <span className="mt-1 flex min-h-0 flex-1 items-end">
        {size > 0 && (
          <span
            style={{ height: `${size}%` }}
            className={cn("block min-h-1 w-full rounded-[3px] motion-safe:animate-cast", pnl.startsWith("-") ? "border border-foreground/60" : "bg-gold")}
          />
        )}
      </span>
    </Link>
  );
}
