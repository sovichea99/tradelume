"use client";

import { Bell, BellOff, ChartSpline, Crosshair, Eraser, Maximize, Minimize, Minus, RectangleHorizontal, Trash2, TrendingUp, Triangle, type LucideIcon } from "lucide-react";
import { useState } from "react";

import { Button } from "@/components/ui/button";
import { DropdownMenu, DropdownMenuCheckboxItem, DropdownMenuContent, DropdownMenuGroup, DropdownMenuLabel, DropdownMenuTrigger } from "@/components/ui/dropdown-menu";
import { MAX_DRAWINGS, type Drawing, type Tool } from "@/lib/price/drawings";
import { ICT, type IctId } from "@/lib/price/ict";
import { INDICATORS, type IndicatorId } from "@/lib/price/indicators";

const TOOLS: { tool: Tool; label: string; icon: LucideIcon }[] = [
  { tool: "trend", label: "Trend line", icon: TrendingUp },
  { tool: "triangle", label: "Triangle", icon: Triangle },
  { tool: "rectangle", label: "Rectangle", icon: RectangleHorizontal },
  { tool: "horizontal", label: "Horizontal line", icon: Minus },
  { tool: "erase", label: "Erase a drawing", icon: Eraser },
];

const DELETE: Record<Drawing["type"], string> = { trend: "Delete line", horizontal: "Delete line", triangle: "Delete triangle", rectangle: "Delete rectangle" };

type Props = {
  indicators: IndicatorId[];
  onIndicators: (change: (current: IndicatorId[]) => IndicatorId[]) => void;
  ict: IctId[];
  focus: boolean;
  onFocus: (on: boolean) => void;
  onIct: (change: (current: IctId[]) => IctId[]) => void;
  tool: Tool | null;
  onTool: (tool: Tool | null) => void;
  lines: number;
  onClear: () => void;
  selected: Drawing["type"] | null;
  onDelete: () => void;
  /** Null while the ICT entry is not chosen. */
  ictBox: { open: boolean; entries: number } | null;
  onIctBox: (open: boolean) => void;
  alerts: boolean;
  onAlerts: (on: boolean) => void;
  expanded: boolean;
  onExpanded: (expanded: boolean) => void;
};

export function ChartTools({ indicators, onIndicators, ict, onIct, focus, onFocus, tool, onTool, lines, onClear, selected, onDelete, ictBox, onIctBox, alerts, onAlerts, expanded, onExpanded }: Props) {
  const toggle = (id: IndicatorId, on: boolean) =>
    onIndicators((current) => INDICATORS.map((item) => item.id).filter((item) => (item === id ? on : current.includes(item))));
  const toggleIct = (id: IctId, on: boolean) => onIct((current) => ICT.map((item) => item.id).filter((item) => (item === id ? on : current.includes(item))));
  const active = indicators.length + ict.length;

  return (
    <div className="flex flex-wrap items-center gap-1">
      <DropdownMenu>
        <DropdownMenuTrigger render={<Button variant="ghost" size="lg" />}>
          <ChartSpline aria-hidden />
          <span className="max-sm:sr-only">Indicators</span>
          {active > 0 && <span className="rounded-full bg-gold px-1.5 text-xs text-primary-foreground tabular-nums">{active}</span>}
        </DropdownMenuTrigger>
        {/* Side by side, because a list that has to be scrolled hides its end. */}
        <DropdownMenuContent align="end" className="grid w-72 rounded-xl p-1.5 sm:w-[34rem] sm:grid-cols-2 sm:gap-x-1.5">
          <DropdownMenuGroup>
            <DropdownMenuLabel className="px-3">Indicators</DropdownMenuLabel>
            {INDICATORS.map(({ id, name, text }) => (
              <Option key={id} name={name} text={text} checked={indicators.includes(id)} onChange={(on) => toggle(id, on)} />
            ))}
          </DropdownMenuGroup>
          <DropdownMenuGroup className="max-sm:mt-1.5 max-sm:border-t max-sm:pt-1.5 sm:border-l sm:pl-1.5">
            <DropdownMenuLabel className="px-3">ICT patterns</DropdownMenuLabel>
            {ICT.map(({ id, name, text }) => (
              <Option key={id} name={name} text={text} checked={ict.includes(id)} onChange={(on) => toggleIct(id, on)} />
            ))}
            <Option name="Only 4h direction + London/NY" text="Entries of the kind that held up in the test" checked={focus} onChange={onFocus} />
          </DropdownMenuGroup>
        </DropdownMenuContent>
      </DropdownMenu>

      <span aria-hidden className="mx-1 h-5 w-px bg-border max-sm:hidden" />
      <div role="group" aria-label="Drawing tools" className="flex items-center gap-1">
        {TOOLS.map(({ tool: value, label, icon: Icon }) => {
          const disabled = value === "erase" ? lines === 0 : lines >= MAX_DRAWINGS;
          return (
            <Button
              key={value}
              variant={tool === value ? "default" : "ghost"}
              size="icon-lg"
              className="max-sm:size-8"
              title={disabled && value !== "erase" ? `${label} (at most ${MAX_DRAWINGS})` : label}
              aria-label={label}
              aria-pressed={tool === value}
              disabled={disabled && tool !== value}
              onClick={() => onTool(tool === value ? null : value)}
            >
              <Icon aria-hidden />
            </Button>
          );
        })}
        {selected ? (
          <Button variant="destructive" size="icon-lg"
              className="max-sm:size-8" title={DELETE[selected]} aria-label={DELETE[selected]} onClick={onDelete}>
            <Trash2 aria-hidden />
          </Button>
        ) : (
          <ClearButton lines={lines} onClear={onClear} />
        )}
      </div>

      {ictBox && (
        <Button
          variant={alerts ? "default" : "ghost"}
          size="icon-lg"
          className="max-sm:size-8"
          title={alerts ? "Alerts on: a sound and a notification for each new ICT entry, while this page is open" : "Alert me about new ICT entries"}
          aria-label={alerts ? "Turn off ICT entry alerts" : "Turn on ICT entry alerts"}
          aria-pressed={alerts}
          onClick={() => onAlerts(!alerts)}
        >
          {alerts ? <Bell aria-hidden /> : <BellOff aria-hidden />}
        </Button>
      )}
      {ictBox && (
        <Button
          variant={ictBox.open ? "default" : "ghost"}
          size="icon-lg"
          className="relative max-sm:size-8"
          title={ictBox.open ? "Hide the ICT entry" : "Show the ICT entry"}
          aria-label={`${ictBox.open ? "Hide" : "Show"} the ICT entry${ictBox.entries > 0 ? `, ${ictBox.entries} open` : ""}`}
          aria-pressed={ictBox.open}
          onClick={() => onIctBox(!ictBox.open)}
        >
          <Crosshair aria-hidden />
          {ictBox.entries > 0 && <span aria-hidden className="absolute -top-0.5 -right-0.5 size-2.5 rounded-full bg-gold ring-2 ring-background" />}
        </Button>
      )}
      <span aria-hidden className="mx-1 h-5 w-px bg-border max-sm:hidden" />
      <Button variant="ghost" size="icon-lg"
              className="max-sm:size-8" title={expanded ? "Shrink chart" : "Expand chart"} aria-label={expanded ? "Shrink chart" : "Expand chart"} onClick={() => onExpanded(!expanded)}>
        {expanded ? <Minimize aria-hidden /> : <Maximize aria-hidden />}
      </Button>
    </div>
  );
}

function Option({ name, text, checked, onChange }: { name: string; text: string; checked: boolean; onChange: (on: boolean) => void }) {
  return (
    <DropdownMenuCheckboxItem className="min-h-11 px-3" checked={checked} onCheckedChange={onChange}>
      <span className="flex flex-col">
        <span className="font-medium">{name}</span>
        <span className="text-xs text-muted-foreground">{text}</span>
      </span>
    </DropdownMenuCheckboxItem>
  );
}

/** Asks first, because drawings can't be brought back. The question must not move the button away. */
function ClearButton({ lines, onClear }: { lines: number; onClear: () => void }) {
  const [asking, setAsking] = useState(false);
  return (
    <span className="relative">
      <Button
        variant={asking ? "destructive" : "ghost"}
        size="icon-lg"
              className="max-sm:size-8"
        title="Remove all drawings"
        aria-label={asking ? `Yes, remove all drawings (${lines})` : "Remove all drawings"}
        disabled={lines === 0}
        onBlur={() => setAsking(false)}
        onClick={() => {
          if (asking) onClear();
          setAsking(!asking);
        }}
      >
        <Trash2 aria-hidden />
      </Button>
      <span role="status">
        {asking && (
          <span className="absolute top-full right-0 z-20 mt-2 rounded-lg bg-popover px-3 py-1.5 text-sm whitespace-nowrap ring-1 ring-foreground/10">
            {lines === 1 ? "Press again to remove it." : `Press again to remove all ${lines}.`}
          </span>
        )}
      </span>
    </span>
  );
}
