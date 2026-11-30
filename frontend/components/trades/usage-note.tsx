"use client";

import { useUsage } from "@/lib/queries";

export function UsageNote() {
  const { data } = useUsage();
  if (!data || data.tradesThisMonth.limit === null) return null;
  const { used, limit } = data.tradesThisMonth;
  const full = used >= limit;
  return (
    <p className="text-sm text-muted-foreground" role={full ? "status" : undefined}>
      {used} of {limit} trades this month.
      {full && " You can add more next month. Editing your trades still works."}
    </p>
  );
}
