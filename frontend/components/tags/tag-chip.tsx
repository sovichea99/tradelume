import type { TagRef } from "@/lib/api";
import { cn } from "@/lib/utils";

/** A setup is solid, a mistake is dashed and says so, so color is never the only signal. */
export function TagChip({ tag }: { tag: TagRef }) {
  const mistake = tag.type === "MISTAKE";
  return (
    <span className={cn("max-w-full truncate rounded-full border px-2.5 py-0.5 text-xs", mistake ? "border-dashed border-foreground/50" : "border-gold/60 bg-gold/10")}>
      {mistake && <span className="sr-only">Mistake: </span>}
      {tag.name}
    </span>
  );
}
