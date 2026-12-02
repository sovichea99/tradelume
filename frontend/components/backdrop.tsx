/** The light or deep green gradient behind every page, with two slow pools of light. */
export function Backdrop() {
  return (
    <div
      aria-hidden
      className="pointer-events-none fixed inset-0 -z-10 overflow-hidden bg-[linear-gradient(155deg,oklch(0.99_0.008_150)_0%,oklch(0.97_0.016_155)_50%,oklch(0.945_0.026_158)_100%)] dark:bg-[linear-gradient(155deg,oklch(0.2_0.05_160)_0%,oklch(0.155_0.04_162)_50%,oklch(0.12_0.032_165)_100%)]"
    >
      <div className="absolute -top-1/3 -right-1/5 size-[60rem] rounded-full bg-[radial-gradient(closest-side,var(--glow),transparent)] opacity-15 motion-safe:animate-drift" />
      <div className="absolute -bottom-1/3 -left-1/4 size-[52rem] rounded-full bg-[radial-gradient(closest-side,var(--glow),transparent)] opacity-10 motion-safe:animate-drift motion-safe:[animation-direction:alternate-reverse]" />
    </div>
  );
}
