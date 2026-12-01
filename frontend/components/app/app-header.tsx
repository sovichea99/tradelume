"use client";

import { useMutation } from "@tanstack/react-query";
import { LogOut } from "lucide-react";
import Link from "next/link";
import { usePathname } from "next/navigation";

import { AccountSwitcher } from "@/components/accounts/account-switcher";
import { Brand } from "@/components/brand";
import { Button } from "@/components/ui/button";
import { api } from "@/lib/api";
import { describe } from "@/lib/form-error";
import { announceLogout } from "@/lib/auth/logout-channel";
import { useSession } from "@/lib/auth/session";
import { cn } from "@/lib/utils";

const LINKS = [
  { href: "/dashboard", label: "Dashboard" },
  { href: "/chart", label: "Chart" },
  { href: "/trades", label: "Trades" },
  { href: "/calendar", label: "Calendar" },
  { href: "/analytics", label: "Analytics" },
  { href: "/settings", label: "Settings" },
] as const;

export function AppHeader() {
  const session = useSession();
  const pathname = usePathname();
  const logout = useMutation({
    mutationFn: api.logout,
    onSuccess: () => {
      announceLogout();
      window.location.replace("/login");
    },
  });

  return (
    <header className="sticky top-0 z-10 border-b bg-background/60 backdrop-blur-xl">
      <div className="mx-auto flex max-w-6xl flex-wrap items-center gap-x-8 gap-y-3 px-5 py-4 sm:px-8">
        <Brand />
        <nav aria-label="Main" className="flex gap-1 max-sm:order-last max-sm:w-full max-sm:justify-between max-sm:gap-0 max-sm:overflow-x-auto">
          {LINKS.map(({ href, label }) => {
            const active = pathname === href || pathname.startsWith(`${href}/`);
            return (
            <Link
              key={href}
              href={href}
              aria-current={active ? "page" : undefined}
              className={cn(
                "shrink-0 border-b-2 px-1 py-1 text-[0.8125rem] sm:px-2 sm:text-sm font-medium transition-colors",
                active ? "border-gold" : "border-transparent text-muted-foreground hover:text-foreground",
              )}
            >
              {label}
            </Link>
            );
          })}
        </nav>
        <AccountSwitcher />
        <div className="ml-auto flex min-w-0 items-center gap-3">
          {session.status === "authenticated" && (
            <span className="max-w-40 truncate text-sm text-muted-foreground max-sm:hidden">{session.user.displayName}</span>
          )}
          <Button variant="outline" size="lg" disabled={logout.isPending || logout.isSuccess} onClick={() => logout.mutate()}>
            <LogOut />
            Log out
          </Button>
        </div>
      </div>
      {logout.isError && (
        <p role="alert" className="mx-auto max-w-6xl px-5 pb-3 text-sm text-destructive sm:px-8">
          You are still logged in. {describe(logout.error)}
        </p>
      )}
    </header>
  );
}
