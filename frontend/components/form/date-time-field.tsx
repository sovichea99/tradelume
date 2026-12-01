"use client";

import { useState, type Ref } from "react";

import { DayPicker } from "@/components/form/day-picker";
import { PickerPopover } from "@/components/form/picker-popover";
import { Button } from "@/components/ui/button";
import { Field, FieldDescription, FieldError, FieldLabel } from "@/components/ui/field";
import { Input } from "@/components/ui/input";
import { formatDate, toLocalInput } from "@/lib/time";

type Props = {
  id: string;
  label: string;
  hint?: string;
  error?: string;
  /** Like "2026-12-01T03:11:05", in the timezone. Empty if there is none yet. */
  value: string;
  timezone: string;
  onChange: (value: string) => void;
  onBlur: () => void;
  buttonRef: Ref<HTMLButtonElement>;
};

const PARTS = [
  { name: "Hour", last: 23 },
  { name: "Minute", last: 59 },
  { name: "Second", last: 59 },
];

export function DateTimeField({ id, label, hint, error, value, timezone, onChange, onBlur, buttonRef }: Props) {
  const [open, setOpen] = useState(false);
  const [day, time] = value.split("T");
  const describedBy = [hint && `${id}-hint`, error && `${id}-error`].filter(Boolean).join(" ");
  return (
    <Field data-invalid={Boolean(error)}>
      <FieldLabel id={`${id}-label`} htmlFor={id}>
        {label}
      </FieldLabel>
      <PickerPopover
        id={id}
        labelledBy={`${id}-label`}
        describedBy={describedBy || undefined}
        invalid={Boolean(error)}
        buttonRef={buttonRef}
        text={time ? `${formatDate(day)}, ${time}` : null}
        placeholder="Choose a day and time"
        open={open}
        onOpenChange={(next) => {
          setOpen(next);
          if (!next) onBlur();
        }}
      >
        <Picker value={value} timezone={timezone} onChange={onChange} onDone={() => setOpen(false)} />
      </PickerPopover>
      {hint && <FieldDescription id={`${id}-hint`}>{hint}</FieldDescription>}
      <FieldError id={`${id}-error`}>{error}</FieldError>
    </Field>
  );
}

function Picker({ value, timezone, onChange, onDone }: { value: string; timezone: string; onChange: (value: string) => void; onDone: () => void }) {
  const [now] = useState(() => toLocalInput(new Date(), timezone));
  const [day, time] = (value || now).split("T");
  const times = `${time}:00`.split(":").slice(0, 3);
  const setTime = (part: number, text: string) => onChange(`${day}T${times.map((current, index) => (index === part ? text : current)).join(":")}`);

  // Without a choice, what is shown counts.
  const done = () => {
    if (!value) onChange(`${day}T${times.join(":")}`);
    onDone();
  };

  return (
    <>
      <DayPicker value={value ? day : ""} today={now.slice(0, 10)} onPick={(picked) => onChange(`${picked}T${times.join(":")}`)} />
      <div role="group" aria-label="Time" className="flex items-center gap-1.5 border-t pt-3">
        {PARTS.map(({ name, last }, index) => (
          <span key={name} className="flex items-center gap-1.5">
            {index > 0 && <span aria-hidden>:</span>}
            <TimePart name={name} last={last} value={times[index]} onChange={(text) => setTime(index, text)} onDone={done} />
          </span>
        ))}
        <div className="ml-auto flex gap-1">
          <Button type="button" variant="ghost" size="lg" onClick={() => onChange(toLocalInput(new Date(), timezone))}>
            Now
          </Button>
          <Button type="button" size="lg" onClick={done}>
            Done
          </Button>
        </div>
      </div>
    </>
  );
}

/** Two digits. What makes no sense goes back to the last value. */
function TimePart({ name, last, value, onChange, onDone }: { name: string; last: number; value: string; onChange: (value: string) => void; onDone: () => void }) {
  const [text, setText] = useState(value);
  const [seen, setSeen] = useState(value);
  if (seen !== value) {
    setSeen(value);
    setText(value);
  }
  const commit = () => {
    const number = Number(text);
    if (!/^\d{1,2}$/.test(text) || number > last) return setText(value);
    const next = String(number).padStart(2, "0");
    setText(next);
    if (next !== value) onChange(next);
  };
  const turn = (by: number) => onChange(String((Number(value) + by + last + 1) % (last + 1)).padStart(2, "0"));
  return (
    <Input
      aria-label={name}
      inputMode="numeric"
      autoComplete="off"
      maxLength={2}
      value={text}
      className="h-9 w-10 px-0 text-center font-mono text-base tabular-nums md:text-base"
      onFocus={(event) => event.target.select()}
      onChange={(event) => setText(event.target.value.replace(/\D/g, ""))}
      onBlur={commit}
      onKeyDown={(event) => {
        if (event.key === "Enter") {
          // Not the form around it.
          event.preventDefault();
          commit();
          onDone();
        } else if (event.key === "ArrowUp" || event.key === "ArrowDown") {
          event.preventDefault();
          turn(event.key === "ArrowUp" ? 1 : -1);
        }
      }}
    />
  );
}
