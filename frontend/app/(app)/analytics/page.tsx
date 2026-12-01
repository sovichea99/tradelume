import type { Metadata } from "next";
import { Suspense } from "react";

import { AnalyticsPage } from "@/components/analytics/analytics-page";
import { LoadState } from "@/components/app/load-state";

export const metadata: Metadata = { title: "Analytics | Tradelume" };

export default function Page() {
  return (
    <Suspense fallback={<LoadState />}>
      <AnalyticsPage />
    </Suspense>
  );
}
