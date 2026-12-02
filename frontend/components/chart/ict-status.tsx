import { Check, Minus, X } from "lucide-react";

import { Button } from "@/components/ui/button";

import { currentSetups, isSwing, STATE_NAMES, type Analysis, type State } from "@/lib/price/ict";
import { formatDateTime } from "@/lib/time";
import { cn } from "@/lib/utils";

const STATE: Record<State, string> = {
  waiting: "Waiting: the price has not reached the entry.",
  entered: "The price has reached the entry.",
  target: "Over: the target was reached.",
  stopped: "Over: the stop was reached.",
  missed: "Over: the target came before the entry.",
  expired: "Over: no entry within 24 candles.",
  cancelled: "Cancelled: a newer setup formed the other way.",
};

/** The newest setup with its levels, to be checked by hand. */
export function IctStatus({ analysis, timezone, intraday, onClose, className }: { analysis: Analysis; timezone: string; intraday: boolean; onClose: () => void; className?: string }) {
  const setup = currentSetups(analysis).at(-1);
  const count = (state: State) => analysis.setups.filter((known) => known.state === state).length;
  return (
    <section aria-label="ICT setup" className={cn("relative flex flex-col gap-2 rounded-xl border p-3 pr-10 text-sm", className, "max-sm:group-has-data-chart-expanded/content:max-h-24 max-sm:group-has-data-chart-expanded/content:shrink-0 max-sm:group-has-data-chart-expanded/content:overflow-y-auto max-sm:group-has-data-chart-expanded/content:p-2 max-sm:group-has-data-chart-expanded/content:text-xs")}>
      <Button variant="ghost" size="icon-sm" aria-label="Hide the ICT entry" title="Hide" onClick={onClose} className="absolute top-1.5 right-1.5">
        <X aria-hidden />
      </Button>
      {!intraday ? (
        <p>ICT setups need a timeframe of 1h or less.</p>
      ) : !setup ? (
        <>
          <p className="font-medium">No ICT entry now.{analysis.trend !== null && <span className="font-normal text-muted-foreground"> 4h direction {analysis.trend ? "up" : "down"}.</span>}</p>
          {analysis.watch && (
            <p className="text-gold">
              Watching: {analysis.watch.bull ? "bullish" : "bearish"} sweep of {analysis.watch.sweep.level.name}. A {analysis.watch.bull ? "buy" : "sell"} setup may form if a
              candle closes {analysis.watch.bull ? "above" : "below"} {analysis.watch.price.toFixed(2)}, while {analysis.watch.extreme.toFixed(2)} holds, until{" "}
              {formatDateTime(new Date(analysis.watch.until * 1000).toISOString(), timezone).split(", ").at(-1)}. Not an entry yet.
            </p>
          )}
        </>
      ) : (
        <>
          <div className="flex flex-wrap items-baseline justify-between gap-x-6 gap-y-1">
            <p className="flex flex-wrap items-baseline gap-x-3">
              <span className="text-base font-semibold">
                {setup.bull ? "Buy" : "Sell"} by the ICT rules
              </span>
              <span className="text-muted-foreground">{formatDateTime(new Date(setup.at * 1000).toISOString(), timezone)}</span>
            </p>
            <p className={cn("font-medium", setup.endedAt === null ? "text-gold" : "text-muted-foreground")}>{STATE[setup.state]}</p>
          </div>
          <dl className={cn("flex flex-wrap gap-x-8 gap-y-1", setup.endedAt !== null && "opacity-60")}>
            <Price label="Entry" value={setup.entry} />
            <Price label="Stop" value={setup.stop} />
            <Price label="Target, 2R" value={setup.target} />
            <Price label="Risk" value={Math.abs(setup.entry - setup.stop)} />
          </dl>
          <ul className="flex flex-wrap gap-x-5 gap-y-1">
            <Item met={!isSwing(setup.sweep.level)} text={isSwing(setup.sweep.level) ? `Sweep of a ${setup.sweep.level.name} only, weaker` : `Sweep of ${setup.sweep.level.name}`} />
            <Item met text="MSS" />
            <Item met text="FVG" />
            <Item
              met={setup.trend === setup.bull}
              text={setup.trend === null ? "4h direction unknown" : `4h direction ${setup.trend ? "up" : "down"}${setup.trend === setup.bull ? "" : ", against this entry"}`}
            />
            <Item met={setup.session !== null && setup.session !== "Asia"} text={setup.session ? `${setup.session} session` : "Outside of the sessions"} />
          </ul>
        </>
      )}
      <p className="text-xs text-muted-foreground">
        {analysis.setups.length > 0 &&
          `On these candles: ${(["target", "stopped", "entered", "waiting", "missed", "expired", "cancelled"] as const)
            .filter((state) => count(state) > 0)
            .map((state) => `${count(state)} ${STATE_NAMES[state].toLowerCase()}`)
            .join(", ")}. Too few to mean anything. `}
        Fixed rules on bid prices without spread, not tested for profit and not advice. Check the trend, the news and your broker&apos;s price yourself.
      </p>
    </section>
  );
}

function Price({ label, value }: { label: string; value: number }) {
  return (
    <div className="flex items-baseline gap-2">
      <dt className="text-muted-foreground">{label}</dt>
      <dd className="font-mono text-base font-medium tabular-nums">{value.toFixed(2)}</dd>
    </div>
  );
}

function Item({ met, text }: { met: boolean; text: string }) {
  return (
    <li className="flex items-center gap-1.5">
      {met ? <Check aria-hidden className="size-4 text-mint" /> : <Minus aria-hidden className="size-4 text-muted-foreground" />}
      <span className="sr-only">{met ? "Yes: " : "No: "}</span>
      {text}
    </li>
  );
}
