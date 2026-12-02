"use client";

import { ChevronDown, LogOut, Monitor, Moon, Sun } from "lucide-react";
import Link from "next/link";

import { SETTINGS } from "@/components/app/links";
import {
  DropdownMenu,
  DropdownMenuContent,
  DropdownMenuGroup,
  DropdownMenuItem,
  DropdownMenuLabel,
  DropdownMenuRadioGroup,
  DropdownMenuRadioItem,
  DropdownMenuSeparator,
  DropdownMenuTrigger,
} from "@/components/ui/dropdown-menu";
import { useSession } from "@/lib/auth/session";
import { useLogout } from "@/lib/auth/use-logout";
import { setThemeChoice, useThemeChoice, type ThemeChoice } from "@/lib/theme";
import { describe } from "@/lib/form-error";

const ITEM = "min-h-10 gap-3 px-3 text-sm";
const THEMES = [
  { value: "dark", label: "Dark", icon: Moon },
  { value: "light", label: "Light", icon: Sun },
  { value: "system", label: "Same as device", icon: Monitor },
] as const;

export function ProfileMenu() {
  const session = useSession();
  const logout = useLogout();
  const theme = useThemeChoice();
  if (session.status !== "authenticated") return null;
  const { displayName, email } = session.user;

  return (
    <DropdownMenu>
      <DropdownMenuTrigger
        aria-label={`Profile: ${displayName}`}
        className="flex h-11 items-center gap-2.5 rounded-full p-1 transition-colors outline-none hover:bg-foreground/5 focus-visible:ring-3 focus-visible:ring-ring/50 data-popup-open:bg-foreground/5 md:pr-3"
      >
        <span aria-hidden className="flex size-9 shrink-0 items-center justify-center rounded-full bg-gold text-sm font-semibold text-primary-foreground">
          {initials(displayName)}
        </span>
        <span className="hidden max-w-40 truncate text-sm font-medium md:block">{displayName}</span>
        <ChevronDown aria-hidden className="hidden size-4 text-muted-foreground md:block" />
      </DropdownMenuTrigger>
      <DropdownMenuContent align="end" sideOffset={8} className="w-72 rounded-xl p-1.5">
        <DropdownMenuGroup>
          <DropdownMenuLabel className="flex flex-col gap-0.5 px-3 py-2">
            <span className="truncate text-sm font-medium text-foreground">{displayName}</span>
            <span className="truncate text-sm font-normal text-muted-foreground" title={email}>
              {email}
            </span>
          </DropdownMenuLabel>
        </DropdownMenuGroup>
        <DropdownMenuSeparator />
        <DropdownMenuGroup>
          <DropdownMenuLabel className="px-3">Theme</DropdownMenuLabel>
          <DropdownMenuRadioGroup value={theme} onValueChange={(value) => setThemeChoice(value as ThemeChoice)}>
            {THEMES.map(({ value, label, icon: Icon }) => (
              <DropdownMenuRadioItem key={value} value={value} className={ITEM} closeOnClick={false}>
                <Icon aria-hidden />
                {label}
              </DropdownMenuRadioItem>
            ))}
          </DropdownMenuRadioGroup>
        </DropdownMenuGroup>
        <DropdownMenuSeparator />
        <DropdownMenuItem className={ITEM} render={<Link href={SETTINGS.href} />}>
          <SETTINGS.icon aria-hidden />
          {SETTINGS.label}
        </DropdownMenuItem>
        {/* It stays open, so that a failure can be shown. */}
        <DropdownMenuItem className={ITEM} closeOnClick={false} disabled={logout.isPending || logout.isSuccess} onClick={() => logout.mutate()}>
          <LogOut aria-hidden />
          {logout.isPending ? "Logging out…" : "Log out"}
        </DropdownMenuItem>
        {logout.isError && (
          <p role="alert" className="px-3 py-2 text-sm break-words text-destructive">
            You are still logged in. {describe(logout.error)}
          </p>
        )}
      </DropdownMenuContent>
    </DropdownMenu>
  );
}

function initials(name: string): string {
  const words = name.trim().split(/\s+/);
  const chosen = words.length > 1 ? [words[0], words[words.length - 1]] : words;
  return chosen.map((word) => [...word][0] ?? "").join("").toUpperCase() || "?";
}
