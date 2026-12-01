import { Check, Minus } from "lucide-react";

import type { Analysis, Setup } from "@/lib/price/ict";
import { formatDateTime } from "@/lib/time";

const STATE: Record<Setup["state"], string> = {
  waiting: "The price has not returned to the gap yet.",
  returned: "The price has returned to the gap.",
  failed: "Failed: the price went beyond the sweep.",
};

/** What the newest setup consists of, to be checked by hand. */
export function IctStatus({ analysis, timezone, intraday }: { analysis: Analysis; timezone: string; intraday: boolean }) {
  const newest = analysis.setups.at(-1);
  // An older one says nothing about now.
  const setup = newest && analysis.until - newest.at <= 86_400 ? newest : undefined;
  return (
    <section aria-label="ICT setup" className="flex flex-col gap-2 rounded-xl border p-3 text-sm">
      {!intraday ? (
        <p>ICT setups need a timeframe of 1h or less.</p>
      ) : !setup ? (
        <p>No ICT setup in the last 24 hours.</p>
      ) : (
        <>
          <p className="flex flex-wrap items-baseline gap-x-3">
            <span className="font-semibold">Newest: {setup.bull ? "bullish" : "bearish"} setup</span>
            <span className="text-muted-foreground">{formatDateTime(new Date(setup.at * 1000).toISOString(), timezone)}</span>
          </p>
          <ul className="flex flex-wrap gap-x-5 gap-y-1">
            <Item met text={`Sweep of ${setup.sweep.level.name} to ${setup.extreme.toFixed(2)}`} />
            <Item met text={`MSS beyond ${setup.shift.price.toFixed(2)}`} />
            <Item met text={`FVG ${setup.gap.bottom.toFixed(2)} – ${setup.gap.top.toFixed(2)}`} />
            <Item met={setup.session !== null && setup.session !== "Asia"} text={setup.session ? `${setup.session} session` : "Outside of the sessions"} />
          </ul>
          <p className={setup.state === "failed" ? "font-medium text-destructive" : undefined}>{STATE[setup.state]}</p>
        </>
      )}
      <p className="text-xs text-muted-foreground">Patterns on closed bid candles. Not tested for profit and not advice: check the trend, the news and the spread yourself.</p>
    </section>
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
