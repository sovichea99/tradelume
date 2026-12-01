"use client";

import { useId, useState } from "react";

import { DayPicker } from "@/components/form/day-picker";
import { PickerPopover } from "@/components/form/picker-popover";
import { Button } from "@/components/ui/button";
import { isDay } from "@/lib/calendar/month";
import { formatDate } from "@/lib/time";

type Props = {
  label: string;
  value: string;
  today: string;
  min?: string;
  max?: string;
  range?: { from?: string; to?: string };
  onChange: (value: string) => void;
};

/** A day that may be left out. */
export function DateField({ label, value, today, min, max, range, onChange }: Props) {
  const id = useId();
  const [open, setOpen] = useState(false);
  const pick = (day: string) => {
    setOpen(false);
    if (day !== value) onChange(day);
  };
  const known = isDay(value);
  return (
    <div className="flex min-w-0 flex-col gap-1.5 text-sm text-muted-foreground sm:w-44">
      <label id={`${id}-label`} htmlFor={id}>
        {label}
      </label>
      <PickerPopover
        id={id}
        labelledBy={`${id}-label`}
        text={known ? formatDate(value) : null}
        placeholder="Any day"
        className="h-10 px-2.5 text-sm"
        open={open}
        onOpenChange={setOpen}
      >
        <DayPicker value={value} today={today} min={min} max={max} range={range} onPick={pick} />
        <div className="flex justify-between border-t pt-2">
          <Button type="button" variant="ghost" size="lg" disabled={!value} onClick={() => pick("")}>
            Clear
          </Button>
          <Button type="button" variant="ghost" size="lg" disabled={(min !== undefined && today < min) || (max !== undefined && today > max)} onClick={() => pick(today)}>
            Today
          </Button>
        </div>
      </PickerPopover>
    </div>
  );
}
