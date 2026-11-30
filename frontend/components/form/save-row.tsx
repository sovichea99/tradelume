import { Check } from "lucide-react";

import { Button } from "@/components/ui/button";
import { FieldError } from "@/components/ui/field";

type Props = { label: string; pending: boolean; saved?: boolean; error?: string; children?: React.ReactNode };

export function SaveRow({ label, pending, saved = false, error, children }: Props) {
  return (
    <div className="flex flex-col gap-3">
      <FieldError>{error}</FieldError>
      <div className="flex flex-wrap items-center gap-x-4 gap-y-2">
        <Button type="submit" disabled={pending} className="h-11 px-5 text-base">
          {pending ? "Saving…" : label}
        </Button>
        {children}
        <span role="status" className="text-sm text-muted-foreground">
          {saved && (
            <span className="flex items-center gap-1.5 motion-safe:animate-rise">
              <Check className="size-4 text-mint" />
              Saved
            </span>
          )}
        </span>
      </div>
    </div>
  );
}
