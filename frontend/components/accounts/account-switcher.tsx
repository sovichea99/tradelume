"use client";

import { Wallet } from "lucide-react";

import { NativeSelect } from "@/components/ui/native-select";
import { CURRENCY_LABEL, TYPE_LABEL } from "@/lib/accounts/labels";
import { selectAccount, useSelectedAccount } from "@/lib/accounts/selected";
import { useAccounts } from "@/lib/queries";
import { cn } from "@/lib/utils";

/** As an icon it still opens the list, because the list itself lies invisibly over it. */
export function AccountSwitcher({ icon = false, className }: { icon?: boolean; className?: string }) {
  const accounts = useAccounts();
  const selected = useSelectedAccount();
  if (!accounts.data || !selected) return null;

  const name = `${selected.name} (${TYPE_LABEL[selected.type]}, ${CURRENCY_LABEL[selected.currency]})`;
  const options = accounts.data.map((account) => (
    <option key={account.id} value={account.id} className="bg-card">
      {account.name} ({TYPE_LABEL[account.type]}, {CURRENCY_LABEL[account.currency]})
    </option>
  ));
  const props = {
    "aria-label": "Account",
    value: selected.id,
    onChange: (event: React.ChangeEvent<HTMLSelectElement>) => selectAccount(event.target.value),
  };
  if (icon) {
    return (
      <div
        title={name}
        className={cn("relative flex size-11 items-center justify-center rounded-xl border transition-colors focus-within:ring-3 focus-within:ring-ring/50 hover:bg-foreground/5", className)}
      >
        <Wallet aria-hidden className="size-5 text-gold" />
        <select {...props} className="absolute inset-0 size-full cursor-pointer opacity-0">
          {options}
        </select>
      </div>
    );
  }
  return (
    <NativeSelect {...props} className={cn("min-w-0 [&>select]:h-10 [&>select]:truncate", className)}>
      {options}
    </NativeSelect>
  );
}
