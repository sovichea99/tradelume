import { CalendarDays, ChartCandlestick, ChartColumn, LayoutDashboard, NotebookPen, Settings, type LucideIcon } from "lucide-react";

export type AppLink = { href: "/dashboard" | "/chart" | "/trades" | "/calendar" | "/analytics" | "/settings"; label: string; icon: LucideIcon };

export const SETTINGS: AppLink = { href: "/settings", label: "Settings", icon: Settings };

/** The order of the navigation. Five fit into the bar at the bottom of a phone; settings are in the profile menu there, and at the bottom of the sidebar. */
export const MAIN_LINKS: AppLink[] = [
  { href: "/dashboard", label: "Dashboard", icon: LayoutDashboard },
  { href: "/chart", label: "Chart", icon: ChartCandlestick },
  { href: "/trades", label: "Trades", icon: NotebookPen },
  { href: "/calendar", label: "Calendar", icon: CalendarDays },
  { href: "/analytics", label: "Analytics", icon: ChartColumn },
];

export function isActive(pathname: string, href: string): boolean {
  return pathname === href || pathname.startsWith(`${href}/`);
}
