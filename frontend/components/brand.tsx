import { Logo } from "@/components/logo";

export function Brand() {
  return (
    <span className="flex items-center gap-2.5">
      <Logo className="size-8" />
      <span className="font-heading text-xl font-semibold tracking-tight">Tradelume</span>
    </span>
  );
}
