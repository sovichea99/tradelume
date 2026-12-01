"use client";

import { useState } from "react";

import { Input } from "@/components/ui/input";

/** Two digits. What makes no sense goes back to the last value. */
export function TimePart({ name, last, value, onChange, onDone }: { name: string; last: number; value: string; onChange: (value: string) => void; onDone: () => void }) {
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
      // A caret between two digits leaves no room to type, so a click always selects both.
      onMouseDown={(event) => {
        event.preventDefault();
        event.currentTarget.focus();
        event.currentTarget.select();
      }}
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
