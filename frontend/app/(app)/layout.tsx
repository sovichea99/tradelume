import { AppHeader } from "@/components/app/app-header";
import { SessionGate } from "@/components/app/session-gate";
import { RiskBanner } from "@/components/risk/risk-banner";

export default function AppLayout({ children }: Readonly<{ children: React.ReactNode }>) {
  return (
    <SessionGate>
      <AppHeader />
      <RiskBanner />
      <main className="mx-auto max-w-6xl px-5 py-10 sm:px-8">{children}</main>
    </SessionGate>
  );
}
