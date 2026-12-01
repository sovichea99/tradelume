"use client";

import { Plus } from "lucide-react";
import { useState } from "react";

import { CreateAccountForm } from "@/components/accounts/create-account-form";
import { EditAccountForm } from "@/components/accounts/edit-account-form";
import { LoadState } from "@/components/app/load-state";
import { TagSettings } from "@/components/tags/tag-settings";
import { SettingsForm } from "@/components/settings/settings-form";
import { Button } from "@/components/ui/button";
import { useAccounts, useMe } from "@/lib/queries";

export function SettingsPage() {
  const me = useMe();
  const accounts = useAccounts();
  const [adding, setAdding] = useState(false);

  return (
    <div className="@container flex flex-col gap-10">
      <h1 className="font-heading text-4xl font-semibold tracking-tight motion-safe:animate-rise">Settings</h1>
      <div className="grid gap-12 @4xl:grid-cols-2 @4xl:items-start @4xl:gap-8">
        <div className="flex min-w-0 flex-col gap-12">
          <Section title="You and your trading day" text="Your timezone and cutoff decide which day a trade belongs to.">
            {me.data ? <SettingsForm key={me.data.id} me={me.data} /> : <LoadState error={me.error} retry={() => void me.refetch()} />}
          </Section>
          <Section title="Tags" text="Your setups and mistakes. Add them while you enter a trade.">
            <TagSettings />
          </Section>
        </div>
        <Section title="Accounts" text="Nothing here connects to a broker or uses real money.">
          {accounts.data ? (
            <>
              {accounts.data.map((account) => (
                <EditAccountForm key={account.id} account={account} />
              ))}
              {adding ? (
                <div className="panel flex flex-col gap-6 p-6 motion-safe:animate-rise sm:p-8">
                  <h3 className="font-heading text-xl font-semibold">New account</h3>
                  <CreateAccountForm onCreated={() => setAdding(false)} onCancel={() => setAdding(false)} />
                </div>
              ) : (
                <Button variant="outline" className="h-11 self-start px-5 text-base" onClick={() => setAdding(true)}>
                  <Plus />
                  Add account
                </Button>
              )}
            </>
          ) : (
            <LoadState error={accounts.error} retry={() => void accounts.refetch()} />
          )}
        </Section>
      </div>
    </div>
  );
}

function Section({ title, text, children }: { title: string; text: string; children: React.ReactNode }) {
  return (
    <section className="flex min-w-0 flex-col gap-5 motion-safe:animate-rise">
      <div className="flex flex-col gap-1">
        <h2 className="font-heading text-2xl font-semibold">{title}</h2>
        <p className="text-muted-foreground">{text}</p>
      </div>
      {children}
    </section>
  );
}
