"use client";

import { LogOut } from "lucide-react";
import Link from "next/link";
import { usePathname } from "next/navigation";

import { AccountSwitcher } from "@/components/accounts/account-switcher";
import { isActive, SETTINGS } from "@/components/app/links";
import { Brand } from "@/components/brand";
import { Button, buttonVariants } from "@/components/ui/button";
import { describe } from "@/lib/form-error";
import { useLogout } from "@/lib/auth/use-logout";
import { cn } from "@/lib/utils";

/** Only on phones. Larger screens have the sidebar. */
export function AppHeader() {
  const pathname = usePathname();
  const logout = useLogout();

  return (
    <header className="sticky top-0 z-10 border-b bg-background/60 backdrop-blur-xl md:hidden">
      <div className="flex flex-wrap items-center gap-x-6 gap-y-3 px-5 py-3">
        <Brand />
        <div className="ml-auto flex items-center gap-2">
          <Link
            href={SETTINGS.href}
            aria-label={SETTINGS.label}
            aria-current={isActive(pathname, SETTINGS.href) ? "page" : undefined}
            className={cn(buttonVariants({ variant: "outline" }), "size-10 aria-[current=page]:border-gold")}
          >
            <SETTINGS.icon aria-hidden />
          </Link>
          <Button variant="outline" aria-label="Log out" className="size-10 p-0" disabled={logout.isPending || logout.isSuccess} onClick={() => logout.mutate()}>
            <LogOut aria-hidden />
          </Button>
        </div>
        <AccountSwitcher className="w-full" />
      </div>
      {logout.isError && (
        <p role="alert" className="px-5 pb-3 text-sm text-destructive">
          You are still logged in. {describe(logout.error)}
        </p>
      )}
    </header>
  );
}
