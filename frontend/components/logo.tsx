import { useId } from "react";

/** A T whose crossbar is a rising trend line that ends in a point of light. Keep app/icon.svg in step. */
export function LogoGlyph(props: React.ComponentProps<"g">) {
  return (
    <g fill="none" stroke="currentColor" strokeLinecap="round" strokeWidth="4.8" {...props}>
      <path d="M7.5 14.4 24.5 8.4" />
      <path d="M15.6 12v13" />
      <path d="M24.5 8.4h.01" strokeWidth="2.4" className="stroke-[#fff3c4]" />
    </g>
  );
}

export function LogoGradient({ id }: { id: string }) {
  return (
    <linearGradient id={id} gradientUnits="userSpaceOnUse" x1="3" y1="30" x2="29" y2="2">
      <stop stopColor="var(--mint)" />
      <stop offset="1" stopColor="var(--gold)" />
    </linearGradient>
  );
}

export function Logo({ className }: { className?: string }) {
  const id = useId();
  return (
    <svg viewBox="0 0 32 32" aria-hidden className={className}>
      <defs>
        <LogoGradient id={id} />
      </defs>
      <rect width="32" height="32" rx="9.5" fill={`url(#${id})`} />
      <LogoGlyph className="text-primary-foreground" />
    </svg>
  );
}
