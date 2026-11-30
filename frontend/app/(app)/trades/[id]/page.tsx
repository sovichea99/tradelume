import type { Metadata } from "next";
import { Suspense } from "react";

import { LoadState } from "@/components/app/load-state";
import { EditTradePage } from "@/components/trades/edit-trade-page";

export const metadata: Metadata = { title: "Trade | Tradelume" };

export default function Page() {
  return (
    <Suspense fallback={<LoadState />}>
      <EditTradePage />
    </Suspense>
  );
}
