import Link from "next/link";

import { buttonVariants } from "@/components/ui/button";
import { PERIODS, type Period } from "@/lib/dashboard/period";
import { cn } from "@/lib/utils";

/** Keeps the other parameters of the address. */
export function PeriodNav({ period, path, params }: { period: Period; path: string; params?: URLSearchParams }) {
  return (
    <nav aria-label="Period" className="flex flex-wrap gap-1">
      {PERIODS.map(({ value, label }) => {
        const next = new URLSearchParams(params);
        if (value === "all") next.delete("period");
        else next.set("period", value);
        const query = next.toString();
        return (
          <Link
            key={value}
            href={query ? `${path}?${query}` : path}
            scroll={false}
            aria-current={value === period ? "true" : undefined}
            className={cn(buttonVariants({ variant: value === period ? "default" : "ghost" }), "h-10 px-4")}
          >
            {label}
          </Link>
        );
      })}
    </nav>
  );
}
