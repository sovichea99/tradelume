const ROWS = [
  { label: "Bought", value: "0.10 lot at 2650.00" },
  { label: "Closed", value: "2655.50" },
  { label: "Move", value: "+5.50 × 10 oz" },
  { label: "Gross", value: "+55.00" },
  { label: "Fees", value: "-0.70" },
];

/** The worked example from docs/ARCHITECTURE.md. */
export function PnlTicket() {
  return (
    <div className="relative border bg-card p-6 sm:p-8">
      <dl className="font-mono text-sm tabular-nums">
        {ROWS.map((row) => (
          <div key={row.label} className="flex justify-between gap-4 border-b border-dashed py-3 motion-safe:animate-rise on-scroll">
            <dt className="text-muted-foreground">{row.label}</dt>
            <dd className="text-right">{row.value}</dd>
          </div>
        ))}
        <div className="flex items-center justify-between gap-4 pt-6">
          <dt className="text-muted-foreground">Net P/L</dt>
          <dd className="-rotate-3 border-2 border-gold px-4 py-2 text-3xl font-semibold motion-safe:animate-stamp on-scroll sm:text-4xl">
            +54.30
          </dd>
        </div>
      </dl>
    </div>
  );
}
