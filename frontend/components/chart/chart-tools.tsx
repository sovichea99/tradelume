"use client";

import { ChartSpline, Eraser, Maximize, Minimize, Minus, Trash2, TrendingUp, type LucideIcon } from "lucide-react";
import { useState } from "react";

import { Button } from "@/components/ui/button";
import { DropdownMenu, DropdownMenuCheckboxItem, DropdownMenuContent, DropdownMenuTrigger } from "@/components/ui/dropdown-menu";
import { MAX_DRAWINGS, type Tool } from "@/lib/price/drawings";
import { INDICATORS, type IndicatorId } from "@/lib/price/indicators";

const TOOLS: { tool: Tool; label: string; icon: LucideIcon }[] = [
  { tool: "trend", label: "Trend line", icon: TrendingUp },
  { tool: "horizontal", label: "Horizontal line", icon: Minus },
  { tool: "erase", label: "Erase a line", icon: Eraser },
];

type Props = {
  indicators: IndicatorId[];
  onIndicators: (change: (current: IndicatorId[]) => IndicatorId[]) => void;
  tool: Tool | null;
  onTool: (tool: Tool | null) => void;
  lines: number;
  onClear: () => void;
  expanded: boolean;
  onExpanded: (expanded: boolean) => void;
};

export function ChartTools({ indicators, onIndicators, tool, onTool, lines, onClear, expanded, onExpanded }: Props) {
  const toggle = (id: IndicatorId, on: boolean) =>
    onIndicators((current) => INDICATORS.map((item) => item.id).filter((item) => (item === id ? on : current.includes(item))));

  return (
    <div className="flex flex-wrap items-center gap-1">
      <DropdownMenu>
        <DropdownMenuTrigger render={<Button variant="ghost" size="lg" />}>
          <ChartSpline aria-hidden />
          Indicators
          {indicators.length > 0 && <span className="rounded-full bg-gold px-1.5 text-xs text-primary-foreground tabular-nums">{indicators.length}</span>}
        </DropdownMenuTrigger>
        <DropdownMenuContent align="end" className="w-72 rounded-xl p-1.5">
          {INDICATORS.map(({ id, name, text }) => (
            <DropdownMenuCheckboxItem key={id} className="min-h-11 px-3" checked={indicators.includes(id)} onCheckedChange={(on) => toggle(id, on)}>
              <span className="flex flex-col">
                <span className="font-medium">{name}</span>
                <span className="text-xs text-muted-foreground">{text}</span>
              </span>
            </DropdownMenuCheckboxItem>
          ))}
        </DropdownMenuContent>
      </DropdownMenu>

      <span aria-hidden className="mx-1 h-5 w-px bg-border" />
      <div role="group" aria-label="Drawing tools" className="flex items-center gap-1">
        {TOOLS.map(({ tool: value, label, icon: Icon }) => {
          const disabled = value === "erase" ? lines === 0 : lines >= MAX_DRAWINGS;
          return (
            <Button
              key={value}
              variant={tool === value ? "default" : "ghost"}
              size="icon-lg"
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
        <ClearButton lines={lines} onClear={onClear} />
      </div>

      <span aria-hidden className="mx-1 h-5 w-px bg-border" />
      <Button variant="ghost" size="icon-lg" title={expanded ? "Shrink chart" : "Expand chart"} aria-label={expanded ? "Shrink chart" : "Expand chart"} onClick={() => onExpanded(!expanded)}>
        {expanded ? <Minimize aria-hidden /> : <Maximize aria-hidden />}
      </Button>
    </div>
  );
}

/** Asks first, because lines can't be brought back. */
function ClearButton({ lines, onClear }: { lines: number; onClear: () => void }) {
  const [asking, setAsking] = useState(false);
  return (
    <Button
      variant={asking ? "destructive" : "ghost"}
      size={asking ? "lg" : "icon-lg"}
      title="Remove all lines"
      disabled={lines === 0}
      aria-label={asking ? undefined : "Remove all lines"}
      onBlur={() => setAsking(false)}
      onClick={() => {
        if (asking) onClear();
        setAsking(!asking);
      }}
    >
      {asking ? lines === 1 ? "Remove the line?" : `Remove ${lines} lines?` : <Trash2 aria-hidden />}
    </Button>
  );
}
