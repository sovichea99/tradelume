import type { Metadata } from "next";

import { EmptyDashboard } from "@/components/dashboard/empty-dashboard";

export const metadata: Metadata = { title: "Dashboard | Gold Trading Manager" };

export default function DashboardPage() {
  return <EmptyDashboard />;
}
