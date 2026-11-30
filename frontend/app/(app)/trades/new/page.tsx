import type { Metadata } from "next";
import { Suspense } from "react";

import { LoadState } from "@/components/app/load-state";
import { NewTradePage } from "@/components/trades/new-trade-page";

export const metadata: Metadata = { title: "Add trade | Tradelume" };

export default function Page() {
  return (
    <Suspense fallback={<LoadState />}>
      <NewTradePage />
    </Suspense>
  );
}
