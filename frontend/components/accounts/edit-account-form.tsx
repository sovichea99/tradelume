"use client";

import { zodResolver } from "@hookform/resolvers/zod";
import { useMutation, useQueryClient } from "@tanstack/react-query";
import { useForm } from "react-hook-form";

import { Amount } from "@/components/accounts/amount";
import { ArchiveAccount } from "@/components/accounts/archive-account";
import { SaveRow } from "@/components/form/save-row";
import { TextField } from "@/components/form/text-field";
import { FieldGroup } from "@/components/ui/field";
import { describeAccount, UNIT } from "@/lib/accounts/labels";
import { api, type Account } from "@/lib/api";
import { showFormError } from "@/lib/form-error";
import { queryKeys } from "@/lib/queries";
import { editAccountSchema, type EditAccountForm as Values } from "@/lib/settings/schemas";

function toValues(account: Account): Values {
  return { name: account.name, broker: account.broker ?? "", startBalance: account.startBalance };
}

export function EditAccountForm({ account }: { account: Account }) {
  const queryClient = useQueryClient();
  const form = useForm<Values>({ resolver: zodResolver(editAccountSchema), defaultValues: toValues(account) });
  const { errors, isDirty } = form.formState;
  const demo = account.type === "DEMO";
  const save = useMutation({
    mutationFn: ({ name, broker, startBalance }: Values) =>
      api.updateAccount(account.id, demo ? { name, broker: null, startBalance: null } : { name, broker: broker || null, startBalance }),
    onSuccess: (saved) => {
      form.reset(toValues(saved));
      // The starting balance moves the equity curve.
      void queryClient.invalidateQueries({ queryKey: queryKeys.trades });
      queryClient.setQueryData<Account[]>(queryKeys.accounts, (current = []) => current.map((item) => (item.id === saved.id ? saved : item)));
    },
    onError: (error) => showFormError(error, ["name", "broker", "startBalance"], form.setError),
  });

  return (
    <form noValidate onSubmit={form.handleSubmit((values) => save.mutate(values))} className="panel p-6 sm:p-8">
      <FieldGroup className="gap-6">
        <div className="flex flex-wrap items-end justify-between gap-4">
          <div className="flex min-w-0 flex-col gap-1">
            <h3 className="font-heading text-xl font-semibold break-words">{account.name}</h3>
            <p className="text-sm text-muted-foreground">{describeAccount(account)}</p>
          </div>
          {demo && <Amount value={account.startBalance} currency={account.currency} className="text-2xl" />}
        </div>
        <div className="grid gap-6 @md/field-group:grid-cols-2">
          <TextField id={`${account.id}-name`} label="Account name" autoComplete="off" error={errors.name?.message} {...form.register("name")} />
          {!demo && (
            <>
              <TextField
                id={`${account.id}-broker`}
                label="Broker"
                autoComplete="off"
                placeholder="Optional"
                error={errors.broker?.message}
                {...form.register("broker")}
              />
              <TextField
                id={`${account.id}-balance`}
                label={`Starting balance (${UNIT[account.currency]})`}
                inputMode="decimal"
                autoComplete="off"
                hint="Changing this moves your whole equity curve."
                error={errors.startBalance?.message}
                {...form.register("startBalance")}
              />
            </>
          )}
        </div>
        <SaveRow label="Save account" pending={save.isPending} saved={save.isSuccess && !isDirty} error={errors.root?.message}>
          <ArchiveAccount account={account} />
        </SaveRow>
      </FieldGroup>
    </form>
  );
}
