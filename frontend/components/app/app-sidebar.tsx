"use client";

import { ChevronRight, PanelLeftClose } from "lucide-react";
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
    <div className="sticky top-0 z-20 hidden h-dvh shrink-0 md:block">
      {/* Outside of the part that scrolls, so that it can float over the edge, next to the logo. */}
      <button
        type="button"
        title={toggle}
        aria-label={toggle}
        onClick={() => setSidebarCollapsed(!collapsed)}
        className={cn(
          "absolute z-10 flex items-center justify-center outline-none transition-colors focus-visible:ring-3 focus-visible:ring-ring/50 max-xl:hidden",
          collapsed ? "top-6 -right-3.5 size-7 rounded-full border bg-popover text-foreground shadow-md hover:border-gold hover:text-gold" : cn("top-4 right-4 size-11 rounded-xl", QUIET),
        )}
      >
        {collapsed ? <ChevronRight aria-hidden className="size-4" /> : <PanelLeftClose aria-hidden className="size-5" />}
      </button>
      <aside
        className={cn(
          "flex h-full w-[4.75rem] flex-col gap-5 overflow-y-auto border-r bg-background/50 p-4 backdrop-blur-xl transition-[width] duration-300 motion-reduce:transition-none",
          !collapsed && "xl:w-60",
        )}
      >
        <Link href="/dashboard" title="Tradelume" className={cn(ITEM, "shrink-0 px-1.5", !collapsed && "xl:mr-12")}>
          <Logo className="size-8 shrink-0" />
          <span className={cn(label, "font-heading text-xl font-semibold tracking-tight")}>Tradelume</span>
        </Link>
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
    </div>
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
