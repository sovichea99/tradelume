"use client";

import { NativeSelect } from "@/components/ui/native-select";
import { CURRENCY_LABEL, TYPE_LABEL } from "@/lib/accounts/labels";
import { selectAccount, useSelectedAccount } from "@/lib/accounts/selected";
import { useAccounts } from "@/lib/queries";

export function AccountSwitcher() {
  const accounts = useAccounts();
  const selected = useSelectedAccount();
  if (!accounts.data || !selected) return null;
  return (
    <NativeSelect
      aria-label="Account"
      value={selected.id}
      onChange={(event) => selectAccount(event.target.value)}
      className="min-w-0 max-sm:order-last max-sm:w-full sm:max-w-64 [&>select]:h-9 [&>select]:truncate"
    >
      {accounts.data.map((account) => (
        <option key={account.id} value={account.id} className="bg-card">
          {account.name} ({TYPE_LABEL[account.type]}, {CURRENCY_LABEL[account.currency]})
        </option>
      ))}
    </NativeSelect>
  );
}
