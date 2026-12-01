"use client";

import { ChevronDown, ChevronLeft, ChevronRight } from "lucide-react";
import { useRef, useState } from "react";
import { flushSync } from "react-dom";

import { Button } from "@/components/ui/button";
import { addDays, addMonths, FIRST_DAY, formatMonth, inMonth, isDay, LAST_DAY, weeksOf } from "@/lib/calendar/month";
import { cn } from "@/lib/utils";

const WEEKDAYS = ["Monday", "Tuesday", "Wednesday", "Thursday", "Friday", "Saturday", "Sunday"];
const MONTHS = Array.from({ length: 12 }, (_, index) => new Intl.DateTimeFormat("en-GB", { timeZone: "UTC", month: "short" }).format(Date.UTC(2000, index, 1)));
const FULL = new Intl.DateTimeFormat("en-GB", { timeZone: "UTC", weekday: "long", day: "numeric", month: "long", year: "numeric" });

type Props = {
  value: string;
  today: string;
  onPick: (day: string) => void;
  min?: string;
  max?: string;
  /** Days between these are tinted. */
  range?: { from?: string; to?: string };
};

/** Give it focus by its day with tabindex 0. Arrow keys move by days and weeks, Page Up and Page Down by months. */
export function DayPicker({ value, today, onPick, min = FIRST_DAY, max = LAST_DAY, range }: Props) {
  const clamp = (day: string) => (day < min ? min : day > max ? max : day);
  const [active, setActive] = useState(() => clamp(isDay(value) ? value : today));
  const [choosingMonth, setChoosingMonth] = useState(false);
  const grid = useRef<HTMLTableElement>(null);
  const month = active.slice(0, 7);
  const year = active.slice(0, 4);

  const weeks = weeksOf(month);
  // Always six, so that the buttons stay in place from month to month.
  while (weeks.length < 6) weeks.push(Array(7).fill(null));

  const step = (months: number): string | null => {
    const target = addMonths(month, months);
    return target && target >= min.slice(0, 7) && target <= max.slice(0, 7) ? target : null;
  };
  const show = (target: string | null) => target && setActive(clamp(inMonth(active, target)));
  const previous = step(choosingMonth ? -12 : -1);
  const next = step(choosingMonth ? 12 : 1);

  const onKey = (event: React.KeyboardEvent) => {
    const weekday = (new Date(`${active}T00:00:00Z`).getUTCDay() + 6) % 7;
    const days: Record<string, number> = { ArrowLeft: -1, ArrowRight: 1, ArrowUp: -7, ArrowDown: 7, Home: -weekday, End: 6 - weekday };
    let target: string;
    if (event.key in days) target = addDays(active, days[event.key]);
    else if (event.key === "PageUp" || event.key === "PageDown") {
      target = inMonth(active, addMonths(month, (event.key === "PageUp" ? -1 : 1) * (event.shiftKey ? 12 : 1)) ?? month);
    } else return;
    event.preventDefault();
    flushSync(() => setActive(clamp(target)));
    grid.current?.querySelector<HTMLElement>("[tabindex='0']")?.focus();
  };

  return (
    <div className="flex flex-col gap-2">
      <div className="flex items-center justify-between">
        <Button type="button" variant="ghost" size="icon-lg" aria-label={choosingMonth ? "Previous year" : "Previous month"} disabled={!previous} onClick={() => show(previous)}>
          <ChevronLeft aria-hidden />
        </Button>
        <Button type="button" variant="ghost" size="lg" className="font-heading text-base font-semibold" aria-expanded={choosingMonth} onClick={() => setChoosingMonth(!choosingMonth)}>
          <span aria-live="polite">{choosingMonth ? year : formatMonth(month)}</span>
          <ChevronDown aria-hidden className={cn("transition-transform motion-reduce:transition-none", choosingMonth && "rotate-180")} />
        </Button>
        <Button type="button" variant="ghost" size="icon-lg" aria-label={choosingMonth ? "Next year" : "Next month"} disabled={!next} onClick={() => show(next)}>
          <ChevronRight aria-hidden />
        </Button>
      </div>

      {choosingMonth ? (
        <div className="grid h-[16.125rem] grid-cols-3 gap-2">
          {MONTHS.map((name, index) => {
            const target = `${year}-${String(index + 1).padStart(2, "0")}`;
            return (
              <Button
                key={name}
                type="button"
                variant={target === month ? "default" : "ghost"}
                className="h-full text-base"
                aria-label={formatMonth(target)}
                aria-pressed={target === month}
                disabled={target < min.slice(0, 7) || target > max.slice(0, 7)}
                onClick={() => {
                  show(target);
                  setChoosingMonth(false);
                }}
              >
                {name}
              </Button>
            );
          })}
        </div>
      ) : (
        <table ref={grid} aria-label={formatMonth(month)} className="w-full table-fixed border-separate border-spacing-y-0.5" onKeyDown={onKey}>
          <thead>
            <tr>
              {WEEKDAYS.map((name) => (
                <th key={name} scope="col" className="h-7 text-xs font-medium text-muted-foreground">
                  <abbr title={name} className="no-underline">
                    {name.slice(0, 2)}
                  </abbr>
                </th>
              ))}
            </tr>
          </thead>
          <tbody>
            {weeks.map((week, index) => (
              <tr key={index}>
                {week.map((day, column) => {
                  const within = day && range?.from && range.to && day >= range.from && day <= range.to;
                  return (
                    <td
                      key={column}
                      className={cn("h-9 p-0", within && "bg-gold/15", within && day === range?.from && "rounded-l-full", within && day === range?.to && "rounded-r-full")}
                    >
                      {day && (
                        <button
                          type="button"
                          tabIndex={day === active ? 0 : -1}
                          aria-label={FULL.format(new Date(`${day}T00:00:00Z`))}
                          aria-pressed={day === value}
                          aria-current={day === today ? "date" : undefined}
                          disabled={day < min || day > max}
                          onClick={() => onPick(day)}
                          className={cn(
                            "mx-auto flex size-9 items-center justify-center rounded-full text-sm tabular-nums transition-colors outline-none hover:bg-foreground/10 focus-visible:ring-3 focus-visible:ring-ring/60 disabled:pointer-events-none disabled:opacity-35",
                            day === today && "font-semibold ring-1 ring-gold/70",
                            (day === value || day === range?.from || day === range?.to) && "bg-gold font-semibold text-primary-foreground hover:bg-gold",
                          )}
                        >
                          {Number(day.slice(8))}
                        </button>
                      )}
                    </td>
                  );
                })}
              </tr>
            ))}
          </tbody>
        </table>
      )}
    </div>
  );
}
