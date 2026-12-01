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
        {/* An expanded chart takes the height that the header and the banner leave. */}
        <div className="group/content min-w-0 flex-1 has-data-chart-expanded:flex has-data-chart-expanded:h-dvh has-data-chart-expanded:min-h-[26rem] sm:has-data-chart-expanded:min-h-[32rem] has-data-chart-expanded:flex-col">
          <AppHeader />
          <RiskBanner />
          <main
            id="content"
            tabIndex={-1}
            className="mx-auto max-w-[88rem] px-5 pt-8 pb-[calc(6rem+env(safe-area-inset-bottom))] outline-none has-data-chart-expanded:flex has-data-chart-expanded:min-h-0 has-data-chart-expanded:w-full has-data-chart-expanded:max-w-none has-data-chart-expanded:flex-1 has-data-chart-expanded:flex-col has-data-chart-expanded:px-2 has-data-chart-expanded:pt-1.5 has-data-chart-expanded:pb-[calc(4.5rem+env(safe-area-inset-bottom))] sm:px-8 md:py-10 md:has-data-chart-expanded:p-3"
          >
            {children}
          </main>
        </div>
      </div>
      <BottomNav />
    </SessionGate>
  );
}
