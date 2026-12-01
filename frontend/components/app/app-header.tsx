"use client";

import { AccountSwitcher } from "@/components/accounts/account-switcher";
import { ProfileMenu } from "@/components/app/profile-menu";
import { Brand } from "@/components/brand";
import { useMe, useRiskStatus } from "@/lib/queries";
import { formatDate } from "@/lib/time";

/** Hidden on phones while the chart is expanded, which needs the room. On phones it also carries the logo and the account. Larger screens have them in the sidebar. */
export function AppHeader() {
  return (
    <header className="max-md:group-has-data-chart-expanded/content:hidden sticky top-0 z-10 border-b bg-background/60 backdrop-blur-xl">
      <div className="flex flex-wrap items-center gap-x-6 gap-y-2 px-5 py-2.5 sm:px-8">
        <div className="md:hidden">
          <Brand />
        </div>
        <TradingDay />
        <div className="ml-auto">
          <ProfileMenu />
        </div>
        <AccountSwitcher className="w-full md:hidden" />
      </div>
    </header>
  );
}

function TradingDay() {
  const me = useMe();
  const status = useRiskStatus();
  if (!me.data || !status.data) return null;
  return (
    <p className="hidden min-w-0 truncate text-sm text-muted-foreground md:block">
      Trading day <span className="font-medium text-foreground">{formatDate(status.data.today)}</span>
      <span className="hidden lg:inline"> in {me.data.timezone.replaceAll("_", " ")}</span>
    </p>
  );
}
