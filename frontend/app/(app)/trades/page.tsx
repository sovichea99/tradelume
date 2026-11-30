import type { Metadata } from "next";
import { Suspense } from "react";

import { LoadState } from "@/components/app/load-state";
import { TradesPage } from "@/components/trades/trades-page";

export const metadata: Metadata = { title: "Trades | Tradelume" };

export default function Page() {
  return (
    <Suspense fallback={<LoadState />}>
      <TradesPage />
    </Suspense>
  );
}
