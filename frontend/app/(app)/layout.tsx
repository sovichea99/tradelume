import { AppHeader } from "@/components/app/app-header";
import { AppSidebar } from "@/components/app/app-sidebar";
import { BottomNav } from "@/components/app/bottom-nav";
import { SessionGate } from "@/components/app/session-gate";
import { RiskBanner } from "@/components/risk/risk-banner";

export default function AppLayout({ children }: Readonly<{ children: React.ReactNode }>) {
  return (
    <SessionGate>
      <a
        href="#content"
        className="sr-only z-30 rounded-lg bg-gold px-4 py-2 font-medium text-primary-foreground focus:not-sr-only focus:fixed focus:top-3 focus:left-3"
      >
        Skip to the content
      </a>
      <div className="md:flex">
        <AppSidebar />
        <div className="min-w-0 flex-1">
          <AppHeader />
          <RiskBanner />
          <main
            id="content"
            tabIndex={-1}
            className="mx-auto max-w-[88rem] px-5 pt-8 pb-[calc(6rem+env(safe-area-inset-bottom))] outline-none sm:px-8 md:py-10"
          >
            {children}
          </main>
        </div>
      </div>
      <BottomNav />
    </SessionGate>
  );
}
