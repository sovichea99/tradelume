/** The dark green gradient behind every page, with two slow pools of light. */
export function Backdrop() {
  return (
    <div
      aria-hidden
      className="pointer-events-none fixed inset-0 -z-10 overflow-hidden bg-[linear-gradient(155deg,oklch(0.29_0.065_160)_0%,oklch(0.235_0.055_161)_50%,oklch(0.195_0.048_164)_100%)]"
    >
      <div className="absolute -top-1/3 -right-1/5 size-[60rem] rounded-full bg-[radial-gradient(closest-side,var(--glow),transparent)] opacity-25 motion-safe:animate-drift" />
      <div className="absolute -bottom-1/3 -left-1/4 size-[52rem] rounded-full bg-[radial-gradient(closest-side,var(--glow),transparent)] opacity-20 motion-safe:animate-drift motion-safe:[animation-direction:alternate-reverse]" />
    </div>
  );
}
