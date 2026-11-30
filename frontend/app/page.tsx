import { ArrowDown } from "lucide-react";
import Link from "next/link";

import { Brand } from "@/components/brand";
import { CastingChart } from "@/components/landing/casting-chart";
import { LotScale } from "@/components/landing/lot-scale";
import { MonthTray } from "@/components/landing/month-tray";
import { PnlTicket } from "@/components/landing/pnl-ticket";
import { buttonVariants } from "@/components/ui/button";
import { cn } from "@/lib/utils";

export default function Home() {
  return (
    <div className="mx-auto flex max-w-6xl flex-col px-5 sm:px-8">
      <header className="flex items-center justify-between gap-4 py-6">
        <Brand />
        <nav className="flex items-center gap-1 sm:gap-2">
          <Link href="/login" className={cn(buttonVariants({ variant: "ghost", size: "lg" }), "px-3")}>
            Log in
          </Link>
          <Link href="/register" className={cn(buttonVariants({ size: "lg" }), "px-4 max-sm:hidden")}>
            Create account
          </Link>
        </nav>
      </header>

      <main className="flex flex-col gap-28 pb-28 sm:gap-40 sm:pb-40">
        <section className="flex flex-col gap-10 pt-8 sm:gap-14 sm:pt-14">
          <div className="flex flex-col gap-8 lg:flex-row lg:items-end lg:justify-between">
            <h1 className="max-w-3xl font-heading text-5xl leading-[0.98] font-semibold tracking-tight text-balance motion-safe:animate-rise sm:text-7xl lg:text-8xl">
              Every trade, weighed to the cent.
            </h1>
            <div className="flex max-w-sm flex-col items-start gap-6 motion-safe:animate-rise motion-safe:[animation-delay:120ms]">
              <p className="text-lg text-pretty text-muted-foreground">
                Record your trades, see what each day made or lost, and size the next one before you take it.
              </p>
              <div className="flex flex-wrap gap-2">
                <Link href="/register" className={cn(buttonVariants({ size: "lg" }), "h-11 px-5 text-base")}>
                  Create account
                </Link>
                <a href="#pnl" className={cn(buttonVariants({ variant: "ghost", size: "lg" }), "group h-11 px-4 text-base")}>
                  See how it works
                  <ArrowDown className="transition-transform group-hover:translate-y-0.5" />
                </a>
              </div>
            </div>
          </div>
          <div className="motion-safe:animate-rise motion-safe:[animation-delay:240ms]">
            <CastingChart />
          </div>
        </section>

        <Feature
          id="pnl"
          title="Profit and loss you can check by hand"
          text="This one is XAU/USD, where one lot is 100 ounces. Fees come off the gross and credits are added, with exact decimals all the way."
        >
          <PnlTicket />
        </Feature>

        <Feature
          id="month"
          title="Your month in one tray"
          text="Each day follows your timezone and your cutoff time. A solid bar is a gain, a hollow bar is a loss, and the sign is always written out."
        >
          <MonthTray />
        </Feature>

        <Feature
          id="risk"
          title="Size the trade before you take it"
          text="Enter your balance, the risk you accept and your stop. The lot is rounded down, so the planned risk stays within your limit."
        >
          <LotScale />
        </Feature>
      </main>

      <footer className="border-t py-8 text-sm text-muted-foreground">
        A trading journal with virtual demo accounts. It never places real orders, connects to a broker or gives trading advice.
      </footer>
    </div>
  );
}

function Feature({ id, title, text, children }: { id: string; title: string; text: string; children: React.ReactNode }) {
  return (
    <section id={id} className="grid scroll-mt-12 gap-8 lg:grid-cols-[2fr_3fr] lg:items-center lg:gap-16">
      <div className="flex flex-col gap-4">
        <h2 className="font-heading text-3xl font-semibold tracking-tight text-balance sm:text-4xl">{title}</h2>
        <p className="max-w-prose text-base text-pretty text-muted-foreground">{text}</p>
      </div>
      <div className="min-w-0">{children}</div>
    </section>
  );
}
