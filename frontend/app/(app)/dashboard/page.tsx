import type { Metadata } from "next";
import { Suspense } from "react";

import { LoadState } from "@/components/app/load-state";
import { Dashboard } from "@/components/dashboard/dashboard";

export const metadata: Metadata = { title: "Dashboard | Tradelume" };

export default function DashboardPage() {
  return (
    <Suspense fallback={<LoadState />}>
      <Dashboard />
    </Suspense>
  );
}
