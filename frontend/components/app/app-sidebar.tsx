"use client";

import { PanelLeftClose, PanelLeftOpen } from "lucide-react";
import Link from "next/link";
import { usePathname } from "next/navigation";

import { AccountSwitcher } from "@/components/accounts/account-switcher";
import { isActive, MAIN_LINKS, SETTINGS, type AppLink } from "@/components/app/links";
import { Logo } from "@/components/logo";
import { setSidebarCollapsed, useSidebarCollapsed } from "@/lib/sidebar";
import { cn } from "@/lib/utils";

const ITEM = "flex h-11 items-center gap-3 rounded-xl px-3 text-sm font-medium transition-colors outline-none focus-visible:ring-3 focus-visible:ring-ring/50";
const QUIET = "text-muted-foreground hover:bg-foreground/5 hover:text-foreground";

/** From tablets on. Icons only on tablets and small laptops, or when collapsed. */
export function AppSidebar() {
  const collapsed = useSidebarCollapsed();
  // Names stay readable for screen readers when only the icons are shown.
  const label = cn("truncate", collapsed ? "sr-only" : "max-xl:sr-only");
  const onlyOpen = collapsed ? "hidden" : "max-xl:hidden";
  const onlyIcons = collapsed ? "" : "xl:hidden";
  const toggle = collapsed ? "Expand sidebar" : "Collapse sidebar";

  return (
    <aside
      className={cn(
        "sticky top-0 z-10 hidden h-dvh w-[4.75rem] shrink-0 flex-col gap-5 overflow-y-auto border-r bg-background/50 p-4 backdrop-blur-xl transition-[width] duration-300 motion-reduce:transition-none md:flex",
        !collapsed && "xl:w-60",
      )}
    >
      <div className={cn("flex shrink-0 gap-1", collapsed ? "flex-col" : "flex-col xl:flex-row")}>
        <Link href="/dashboard" title="Tradelume" className={cn(ITEM, "min-w-0 flex-1 px-1.5")}>
          <Logo className="size-8 shrink-0" />
          <span className={cn(label, "font-heading text-xl font-semibold tracking-tight")}>Tradelume</span>
        </Link>
        <button
          type="button"
          title={toggle}
          aria-label={toggle}
          onClick={() => setSidebarCollapsed(!collapsed)}
          className={cn(ITEM, QUIET, "w-11 shrink-0 justify-center px-0 max-xl:hidden")}
        >
          {collapsed ? <PanelLeftOpen aria-hidden className="size-5" /> : <PanelLeftClose aria-hidden className="size-5" />}
        </button>
      </div>
      <AccountSwitcher className={cn("w-full shrink-0", onlyOpen)} />
      <AccountSwitcher icon className={cn("shrink-0", onlyIcons)} />
      <nav aria-label="Main" className="flex flex-col gap-1">
        {MAIN_LINKS.map((link) => (
          <Item key={link.href} link={link} label={label} />
        ))}
      </nav>
      <div className="mt-auto flex flex-col gap-1">
        <Item link={SETTINGS} label={label} />
      </div>
    </aside>
  );
}

function Item({ link: { href, label: name, icon: Icon }, label }: { link: AppLink; label: string }) {
  const active = isActive(usePathname(), href);
  return (
    <Link href={href} title={name} aria-current={active ? "page" : undefined} className={cn(ITEM, active ? "bg-gold text-primary-foreground" : QUIET)}>
      <Icon aria-hidden className="size-5 shrink-0" />
      <span className={label}>{name}</span>
    </Link>
  );
}
