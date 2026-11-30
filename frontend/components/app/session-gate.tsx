"use client";

import { useEffect } from "react";

import { Brand } from "@/components/brand";
import { Button } from "@/components/ui/button";
import { api } from "@/lib/api";
import { useSession } from "@/lib/auth/session";
import { onLogout } from "@/lib/auth/logout-channel";

/** Shows its children only to a logged-in user. The server protects the data; this only protects the view. */
export function SessionGate({ children }: { children: React.ReactNode }) {
  const { status } = useSession();

  useEffect(() => {
    if (status === "unknown") void api.restoreSession();
    if (status === "anonymous") {
      // A full page load drops everything the previous session left in memory.
      const next = window.location.pathname + window.location.search;
      window.location.replace(`/login?next=${encodeURIComponent(next)}`);
    }
  }, [status]);

  useEffect(() => onLogout(() => window.location.replace("/login")), []);

  if (status === "authenticated") return children;
  return (
    <div className="flex min-h-dvh flex-col items-center justify-center gap-6 px-5 text-center">
      <div className={status === "unavailable" ? undefined : "motion-safe:animate-pulse"}>
        <Brand />
      </div>
      {status === "unavailable" ? (
        <div role="alert" className="flex flex-col items-center gap-4">
          <p className="text-muted-foreground">The server can&apos;t be reached, so your journal could not be opened.</p>
          <Button onClick={() => void api.restoreSession()}>Try again</Button>
        </div>
      ) : (
        <p role="status" className="text-muted-foreground">
          Opening your journal…
        </p>
      )}
    </div>
  );
}
