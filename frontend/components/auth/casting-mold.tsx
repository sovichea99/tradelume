import { cn } from "@/lib/utils";

export type MoldState = "filling" | "pouring" | "refused";

/** A bar mold that fills as the form is completed. Decorative: the form itself reports every state. */
export function CastingMold({ level, state }: { level: number; state: MoldState }) {
  return (
    <svg
      viewBox="0 0 320 190"
      aria-hidden
      className={cn("w-full max-w-md overflow-visible", state === "refused" && "motion-safe:animate-knock")}
    >
      <defs>
        <clipPath id="mold">
          <path d="M72 20h176l56 150H16z" />
        </clipPath>
      </defs>
      <g clipPath="url(#mold)">
        <rect width="320" height="190" className="fill-muted" />
        <g
          style={{ transform: `translateY(${170 - level * 150}px)` }}
          className={cn("transition-transform duration-1000 ease-out motion-reduce:transition-none", state === "pouring" && "motion-safe:animate-heat")}
        >
          <rect width="320" height="190" className={cn("transition-[fill] duration-700", state === "pouring" ? "fill-molten" : "fill-gold")} />
          <rect width="320" height="4" className="fill-molten" />
        </g>
      </g>
      <path d="M72 20h176l56 150H16z" fill="none" strokeWidth="2" className="stroke-foreground" />
      <text
        x="160"
        y="112"
        textAnchor="middle"
        className={cn("fill-[oklch(0.25_0.03_225)] font-mono text-[22px] font-medium transition-opacity duration-700", level < 1 && "opacity-0")}
      >
        999.9
      </text>
    </svg>
  );
}
