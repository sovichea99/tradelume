"use client";

import { CalendarDays, type LucideIcon } from "lucide-react";
import { useId, useRef, type Ref } from "react";

import { Popover, PopoverContent, PopoverTrigger } from "@/components/ui/popover";
import { cn } from "@/lib/utils";

type Props = {
  id: string;
  /** The id of the element with the name of the field. */
  labelledBy: string;
  describedBy?: string;
  invalid?: boolean;
  buttonRef?: Ref<HTMLButtonElement>;
  text: string | null;
  placeholder: string;
  icon?: LucideIcon;
  className?: string;
  popupClassName?: string;
  open: boolean;
  onOpenChange: (open: boolean) => void;
  children: React.ReactNode;
};

/** A field that looks like the other inputs and opens a calendar or something similar. */
export function PickerPopover({ id, labelledBy, describedBy, invalid, buttonRef, text, placeholder, icon: Icon = CalendarDays, className, popupClassName, open, onOpenChange, children }: Props) {
  const valueId = useId();
  const popup = useRef<HTMLDivElement>(null);
  return (
    <Popover open={open} onOpenChange={onOpenChange}>
      <PopoverTrigger
        id={id}
        ref={buttonRef}
        aria-labelledby={`${labelledBy} ${valueId}`}
        aria-describedby={describedBy}
        data-invalid={invalid || undefined}
        className={cn(
          "flex h-11 w-full min-w-0 items-center justify-between gap-2 rounded-lg border border-input bg-input/30 px-3 text-left text-base text-foreground transition-colors outline-none hover:bg-input/50 focus-visible:border-ring focus-visible:ring-3 focus-visible:ring-ring/50 data-invalid:border-destructive/50 data-popup-open:border-ring",
          className,
        )}
      >
        <span id={valueId} className={cn("truncate tabular-nums", text === null && "text-muted-foreground")}>
          {text ?? placeholder}
        </span>
        <Icon aria-hidden className="size-4 shrink-0 text-gold" />
      </PopoverTrigger>
      <PopoverContent
        ref={popup}
        align="start"
        sideOffset={6}
        aria-labelledby={labelledBy}
        initialFocus={() => popup.current?.querySelector<HTMLElement>("table [tabindex='0'], [data-slot=input]") ?? true}
        className={cn("max-h-(--available-height) w-80 max-w-[calc(100vw-1.5rem)] gap-3 overflow-y-auto rounded-2xl p-3 shadow-xl", popupClassName)}
      >
        {children}
      </PopoverContent>
    </Popover>
  );
}
