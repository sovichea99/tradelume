"use client";

import { zodResolver } from "@hookform/resolvers/zod";
import { useMutation, useQueryClient } from "@tanstack/react-query";
import { useId } from "react";
import { useForm, useWatch } from "react-hook-form";

import { ChoiceField } from "@/components/form/choice-field";
import { SaveRow } from "@/components/form/save-row";
import { SelectField } from "@/components/form/select-field";
import { TextField } from "@/components/form/text-field";
import { Button } from "@/components/ui/button";
import { FieldGroup } from "@/components/ui/field";
import { UNIT } from "@/lib/accounts/labels";
import { selectAccount } from "@/lib/accounts/selected";
import { api, type Account, type AccountType } from "@/lib/api";
import { showFormError } from "@/lib/form-error";
import { formatMoney } from "@/lib/format";
import { queryKeys } from "@/lib/queries";
import { createAccountSchema, DEMO_BALANCE, LEVERAGES, type CreateAccountForm as Values } from "@/lib/settings/schemas";

const TYPES = [
  { value: "PERSONAL", title: "Personal", text: "Track trades you made elsewhere, typed in by hand." },
  { value: "DEMO", title: "Demo", text: "Virtual money. Practice trading comes later." },
];
const CURRENCIES = [
  { value: "USD", title: "Dollar", text: "Balance and profit in US dollars." },
  { value: "USC", title: "Cent", text: "Balance and profit in US cents. 100 cents is 1 dollar." },
];

type Props = { type?: AccountType; onCreated?: () => void; onCancel?: () => void };

export function CreateAccountForm({ type: initialType = "PERSONAL", onCreated, onCancel }: Props) {
  const id = useId();
  const queryClient = useQueryClient();
  const form = useForm<Values>({
    resolver: zodResolver(createAccountSchema),
    defaultValues: { type: initialType, currency: "USD", name: "", broker: "", startBalance: "", leverage: "100" },
  });
  const { errors } = form.formState;
  const [type, currency] = useWatch({ control: form.control, name: ["type", "currency"] });
  const demo = type === "DEMO";
  const create = useMutation({
    mutationFn: (values: Values) =>
      api.createAccount({
        ...values,
        broker: values.type === "DEMO" ? null : values.broker || null,
        leverage: values.type === "DEMO" ? Number(values.leverage) : null,
      }),
    onSuccess: (created) => {
      selectAccount(created.id);
      queryClient.setQueryData<Account[]>(queryKeys.accounts, (current = []) => [...current, created]);
      onCreated?.();
    },
    onError: (error) => showFormError(error, ["type", "currency", "name", "broker", "startBalance", "leverage"], form.setError),
  });

  return (
    <form noValidate onSubmit={form.handleSubmit((values) => create.mutate(values))}>
      <FieldGroup className="gap-7">
        <ChoiceField legend="What is it for?" options={TYPES} {...form.register("type")} />
        <ChoiceField legend="Dollar or cent?" options={CURRENCIES} {...form.register("currency")} />
        <div className="grid gap-6 @md/field-group:grid-cols-2">
          <TextField
            id={`${id}-name`}
            label="Account name"
            autoComplete="off"
            placeholder={demo ? "Practice" : "Main account"}
            error={errors.name?.message}
            {...form.register("name")}
          />
          {demo ? (
            <SelectField id={`${id}-leverage`} label="Leverage" error={errors.leverage?.message} {...form.register("leverage")}>
              {LEVERAGES.map((leverage) => (
                <option key={leverage} value={leverage} className="bg-card">
                  1:{leverage}
                </option>
              ))}
            </SelectField>
          ) : (
            <TextField id={`${id}-broker`} label="Broker" autoComplete="off" placeholder="Optional" error={errors.broker?.message} {...form.register("broker")} />
          )}
        </div>
        <div className="flex flex-col gap-3">
          <TextField
            id={`${id}-balance`}
            label={`Starting balance (${UNIT[currency]})`}
            inputMode="decimal"
            autoComplete="off"
            hint={demo ? `From ${DEMO_BALANCE[currency].hint}. You can't change it later.` : "Your balance before the first trade you record."}
            error={errors.startBalance?.message}
            {...form.register("startBalance")}
          />
          {demo && (
            <div className="flex flex-wrap gap-2">
              {DEMO_BALANCE[currency].presets.map((preset) => (
                <Button
                  key={preset}
                  type="button"
                  variant="outline"
                  size="lg"
                  className="font-mono"
                  onClick={() => form.setValue("startBalance", preset, { shouldDirty: true, shouldValidate: form.formState.isSubmitted })}
                >
                  {formatMoney(preset)}
                </Button>
              ))}
            </div>
          )}
        </div>
        <SaveRow label="Create account" pending={create.isPending} error={errors.root?.message}>
          {onCancel && (
            <Button type="button" variant="ghost" className="h-11 px-4 text-base" onClick={onCancel}>
              Cancel
            </Button>
          )}
        </SaveRow>
      </FieldGroup>
    </form>
  );
}
