"use client";

import { Clock } from "lucide-react";
import { useState, type Ref } from "react";

import { PickerPopover } from "@/components/form/picker-popover";
import { TimePart } from "@/components/form/time-part";
import { Button } from "@/components/ui/button";
import { Field, FieldDescription, FieldError, FieldLabel } from "@/components/ui/field";

type Props = {
  id: string;
  label: string;
  hint?: string;
  error?: string;
  /** Like "05:30". */
  value: string;
  onChange: (value: string) => void;
  onBlur: () => void;
  buttonRef: Ref<HTMLButtonElement>;
};

export function TimeField({ id, label, hint, error, value, onChange, onBlur, buttonRef }: Props) {
  const [open, setOpen] = useState(false);
  const [hour, minute] = value.split(":");
  const describedBy = [hint && `${id}-hint`, error && `${id}-error`].filter(Boolean).join(" ");
  const close = () => setOpen(false);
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
        text={value}
        placeholder=""
        icon={Clock}
        popupClassName="w-auto"
        open={open}
        onOpenChange={(next) => {
          setOpen(next);
          if (!next) onBlur();
        }}
      >
        <div role="group" aria-label="Time" className="flex items-center gap-1.5">
          <TimePart name="Hour" last={23} value={hour} onChange={(text) => onChange(`${text}:${minute}`)} onDone={close} />
          <span aria-hidden>:</span>
          <TimePart name="Minute" last={59} value={minute} onChange={(text) => onChange(`${hour}:${text}`)} onDone={close} />
          <Button type="button" variant="ghost" size="lg" className="ml-3" onClick={() => onChange("00:00")}>
            Midnight
          </Button>
          <Button type="button" size="lg" onClick={close}>
            Done
          </Button>
        </div>
      </PickerPopover>
      {hint && <FieldDescription id={`${id}-hint`}>{hint}</FieldDescription>}
      <FieldError id={`${id}-error`}>{error}</FieldError>
    </Field>
  );
}
