"use client";

import { useSession } from "@/lib/auth/session";

export function EmptyDashboard() {
  const session = useSession();
  const name = session.status === "authenticated" ? session.user.displayName : "";
  return (
    <div className="flex flex-col gap-10">
      <h1 className="font-heading text-4xl font-semibold tracking-tight text-balance break-words motion-safe:animate-rise">Welcome, {name}</h1>
      <section className="flex flex-col items-center gap-6 panel px-6 py-16 text-center motion-safe:animate-rise motion-safe:[animation-delay:120ms]">
        <svg viewBox="0 0 120 60" aria-hidden className="w-48 overflow-visible">
          <path
            d="M4 50 34 34 56 42 108 10"
            fill="none"
            strokeWidth="5"
            strokeLinecap="round"
            strokeLinejoin="round"
            pathLength="100"
            className="stroke-mint [stroke-dasharray:100] motion-safe:animate-draw"
          />
          <circle cx="108" cy="10" r="6" className="origin-center fill-gold [transform-box:fill-box] motion-safe:animate-stamp motion-safe:[animation-delay:1.3s]" />
        </svg>
        <div className="flex max-w-md flex-col gap-2">
          <h2 className="font-heading text-2xl font-semibold">No trades yet</h2>
          <p className="text-pretty text-muted-foreground">
            Your equity curve, win rate and best days will appear here once trades can be recorded. That part is still being built.
          </p>
        </div>
      </section>
    </div>
  );
}
