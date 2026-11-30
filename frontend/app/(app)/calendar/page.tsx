import type { Metadata } from "next";
import { Suspense } from "react";

import { LoadState } from "@/components/app/load-state";
import { CalendarPage } from "@/components/calendar/calendar-page";

export const metadata: Metadata = { title: "Calendar | Tradelume" };

export default function Page() {
  return (
    <Suspense fallback={<LoadState />}>
      <CalendarPage />
    </Suspense>
  );
}
