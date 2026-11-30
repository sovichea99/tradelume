"use client";

import { Button } from "@/components/ui/button";
import { describeLoadError } from "@/lib/form-error";

/** What to show while a query has no data yet. */
export function LoadState({ error, retry }: { error?: unknown; retry?: () => void }) {
  if (!error) {
    return (
      <div role="status" className="panel h-48 motion-safe:animate-pulse">
        <span className="sr-only">Loading</span>
      </div>
    );
  }
  return (
    <div role="alert" className="panel flex flex-col items-start gap-4 p-6">
      <p>{describeLoadError(error)}</p>
      <Button onClick={retry}>Try again</Button>
    </div>
  );
}
