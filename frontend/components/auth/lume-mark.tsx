import { useId } from "react";

import { LogoGlyph, LogoGradient } from "@/components/logo";
import { cn } from "@/lib/utils";

export type MarkState = "filling" | "sending" | "refused";

/** The logo, which fills with light as the form is completed. Decorative: the form itself reports every state. */
export function LumeMark({ level, state }: { level: number; state: MarkState }) {
  const id = useId();
  return (
    <svg
      viewBox="0 0 32 32"
      aria-hidden
      className={cn("w-full max-w-72 origin-bottom overflow-visible", state === "refused" && "motion-safe:animate-knock")}
    >
      <defs>
        <LogoGradient id={`${id}fill`} />
        <clipPath id={`${id}tile`}>
          <rect width="32" height="32" rx="9.5" />
        </clipPath>
      </defs>
      <g className={cn(state === "sending" && "motion-safe:animate-heat")}>
        <g clipPath={`url(#${id}tile)`}>
          <rect width="32" height="32" className="fill-foreground/15" />
          <g
            style={{ transform: `translateY(${32 - level * 32}px)` }}
            className="transition-transform duration-1000 ease-out motion-reduce:transition-none"
          >
            <rect width="32" height="32" fill={`url(#${id}fill)`} />
            <rect width="32" height="0.4" className="fill-foreground/70" />
          </g>
        </g>
        <LogoGlyph className={cn("transition-colors duration-700", level === 1 ? "text-primary-foreground" : "text-background")} />
      </g>
      <rect x="0.15" y="0.15" width="31.7" height="31.7" rx="9.35" fill="none" strokeWidth="0.3" className="stroke-foreground/30" />
    </svg>
  );
}
