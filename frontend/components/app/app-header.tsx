"use client";

import { useMutation } from "@tanstack/react-query";
import { LogOut } from "lucide-react";
import Link from "next/link";
import { usePathname } from "next/navigation";

import { AccountSwitcher } from "@/components/accounts/account-switcher";
import { Brand } from "@/components/brand";
import { isActive, MAIN_LINKS, SETTINGS } from "@/components/app/links";
import { Button, buttonVariants } from "@/components/ui/button";
import { api } from "@/lib/api";
import { describe } from "@/lib/form-error";
import { announceLogout } from "@/lib/auth/logout-channel";
import { useSession } from "@/lib/auth/session";
import { cn } from "@/lib/utils";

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
      <div className="mx-auto flex max-w-6xl flex-wrap items-center gap-x-6 gap-y-3 px-5 py-3 sm:px-8 md:py-4 lg:gap-x-8">
        <Brand />
        <nav aria-label="Main" className="flex gap-1 max-md:hidden">
          {[...MAIN_LINKS, SETTINGS].map(({ href, label }) => {
            const active = isActive(pathname, href);
            return (
              <Link
                key={href}
                href={href}
                aria-current={active ? "page" : undefined}
                className={cn(
                  "border-b-2 px-2 py-1 text-sm font-medium transition-colors",
                  active ? "border-gold" : "border-transparent text-muted-foreground hover:text-foreground",
                )}
              >
                {label}
              </Link>
            );
          })}
        </nav>
        <AccountSwitcher />
        <div className="ml-auto flex min-w-0 items-center gap-2 md:gap-3">
          {session.status === "authenticated" && (
            <span className="max-w-40 truncate text-sm text-muted-foreground max-md:hidden">{session.user.displayName}</span>
          )}
          <Link
            href={SETTINGS.href}
            aria-label={SETTINGS.label}
            aria-current={isActive(pathname, SETTINGS.href) ? "page" : undefined}
            className={cn(buttonVariants({ variant: "outline" }), "size-10 aria-[current=page]:border-gold md:hidden")}
          >
            <SETTINGS.icon aria-hidden />
          </Link>
          <Button variant="outline" size="lg" className="max-md:size-10 max-md:p-0" disabled={logout.isPending || logout.isSuccess} onClick={() => logout.mutate()}>
            <LogOut aria-hidden />
            <span className="max-md:sr-only">Log out</span>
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
