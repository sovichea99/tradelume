import type { Metadata } from "next";

import { EmptyDashboard } from "@/components/dashboard/empty-dashboard";

export const metadata: Metadata = { title: "Dashboard | Tradelume" };

export default function DashboardPage() {
  return <EmptyDashboard />;
}
