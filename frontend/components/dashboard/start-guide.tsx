import Link from "next/link";

import { buttonVariants } from "@/components/ui/button";
import type { Me } from "@/lib/api";
import { deviceTimezone } from "@/lib/settings/timezones";
import { cn } from "@/lib/utils";

export function StartGuide({ me }: { me: Me }) {
  const differs = me.timezone !== deviceTimezone();
  const steps = [
    {
      title: "Check your trading day",
      text: differs
        ? `Your timezone is set to ${me.timezone.replaceAll("_", " ")}, but this device uses ${deviceTimezone().replaceAll("_", " ")}.`
        : `Your timezone is ${me.timezone.replaceAll("_", " ")}, and a new day starts at ${me.dayCutoff}.`,
      href: "/settings",
      action: "Open settings",
    },
    { title: "Add your first trade", text: "Profit and loss is worked out for you.", href: "/trades/new", action: "Add trade" },
    { title: "See how you are doing", text: "Your equity curve and statistics appear here after the first closed trade." },
  ];
  return (
    <section className="panel flex flex-col gap-6 p-6 motion-safe:animate-rise sm:p-8">
      <h2 className="font-heading text-2xl font-semibold">Start here</h2>
      <ol className="grid gap-6 lg:grid-cols-3">
        {steps.map(({ title, text, href, action }, index) => (
          <li key={title} className="flex flex-col items-start gap-3">
            <span aria-hidden className="flex size-8 items-center justify-center rounded-full border border-gold font-mono text-sm">
              {index + 1}
            </span>
            <h3 className="text-lg font-medium">{title}</h3>
            <p className="text-pretty text-muted-foreground">{text}</p>
            {href && (
              <Link href={href} className={cn(buttonVariants({ variant: index === 1 ? "default" : "outline" }), "h-10 px-4")}>
                {action}
              </Link>
            )}
          </li>
        ))}
      </ol>
    </section>
  );
}
