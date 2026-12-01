import { AppHeader } from "@/components/app/app-header";
import { BottomNav } from "@/components/app/bottom-nav";
import { SessionGate } from "@/components/app/session-gate";
import { RiskBanner } from "@/components/risk/risk-banner";

export default function AppLayout({ children }: Readonly<{ children: React.ReactNode }>) {
  return (
    <SessionGate>
      <AppHeader />
      <RiskBanner />
      <main className="mx-auto max-w-6xl px-5 pt-8 pb-[calc(6rem+env(safe-area-inset-bottom))] sm:px-8 md:py-10">{children}</main>
      <BottomNav />
    </SessionGate>
  );
}
