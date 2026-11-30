const INPUTS = [
  { label: "Balance", value: "10,000.00" },
  { label: "Risk", value: "1%" },
  { label: "Stop distance", value: "5.00" },
];

/** The worked example from docs/ARCHITECTURE.md. */
export function LotScale() {
  return (
    <div className="panel grid divide-y overflow-hidden sm:divide-x sm:divide-y-0 sm:grid-cols-[1fr_auto_1fr]">
      <dl className="flex flex-col justify-center gap-4 p-6 sm:p-8">
        {INPUTS.map((input) => (
          <div key={input.label} className="flex justify-between gap-6 font-mono text-sm tabular-nums">
            <dt className="text-muted-foreground">{input.label}</dt>
            <dd>{input.value}</dd>
          </div>
        ))}
      </dl>
      <div aria-hidden className="flex items-center justify-center px-6 py-2 font-heading text-4xl text-gold">
        =
      </div>
      <div className="flex flex-col items-center justify-center gap-1 p-6 sm:p-8">
        <span className="font-heading text-6xl font-semibold tabular-nums motion-safe:animate-stamp on-scroll sm:text-7xl">0.20</span>
        <span className="text-sm text-muted-foreground">lot, risking 100.00</span>
      </div>
    </div>
  );
}
