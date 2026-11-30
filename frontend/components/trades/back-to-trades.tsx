import { ArrowLeft } from "lucide-react";
import Link from "next/link";

export function BackToTrades() {
  return (
    <Link href="/trades" className="flex w-fit items-center gap-1.5 text-sm text-muted-foreground transition-colors hover:text-foreground">
      <ArrowLeft className="size-4" />
      Trades
    </Link>
  );
}
