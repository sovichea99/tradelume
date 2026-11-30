import type { Metadata } from "next";

import { ChartPage } from "@/components/chart/chart-page";

export const metadata: Metadata = { title: "Chart | Tradelume" };

export default function Page() {
  return <ChartPage />;
}
