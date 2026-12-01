"use client";

import { zodResolver } from "@hookform/resolvers/zod";
import { useMutation, useQueryClient } from "@tanstack/react-query";
import { useController, useForm, useWatch } from "react-hook-form";

import { SaveRow } from "@/components/form/save-row";
import { SelectField } from "@/components/form/select-field";
import { TextField } from "@/components/form/text-field";
import { TimeField } from "@/components/form/time-field";
import { FieldGroup } from "@/components/ui/field";
import { api, type Me } from "@/lib/api";
import { showFormError } from "@/lib/form-error";
import { queryKeys } from "@/lib/queries";
import { settingsSchema, type SettingsForm as Values } from "@/lib/settings/schemas";
import { deviceTimezone, timezones } from "@/lib/settings/timezones";

function toValues(me: Me): Values {
  return {
    displayName: me.displayName,
    timezone: me.timezone,
    dayCutoff: me.dayCutoff,
    dailyLossLimit: me.dailyLossLimit ?? "",
    maxTradesPerDay: me.maxTradesPerDay?.toString() ?? "",
  };
}

export function SettingsForm({ me }: { me: Me }) {
  const queryClient = useQueryClient();
  const form = useForm<Values>({ resolver: zodResolver(settingsSchema), defaultValues: toValues(me) });
  const { errors, isDirty } = form.formState;
  const timezone = useWatch({ control: form.control, name: "timezone" });
  const cutoff = useController({ control: form.control, name: "dayCutoff" });
  const device = deviceTimezone();
  const save = useMutation({
    mutationFn: (values: Values) =>
      api.updateMe({
        ...values,
        dailyLossLimit: values.dailyLossLimit || null,
        maxTradesPerDay: values.maxTradesPerDay ? Number(values.maxTradesPerDay) : null,
      }),
    onSuccess: (updated) => {
      queryClient.setQueryData(queryKeys.me, updated);
      // A new timezone or cutoff moves trades to other days.
      void queryClient.invalidateQueries({ queryKey: queryKeys.trades });
      void queryClient.invalidateQueries({ queryKey: ["trade"] });
      form.reset(toValues(updated));
    },
    onError: (error) => showFormError(error, ["displayName", "timezone", "dayCutoff", "dailyLossLimit", "maxTradesPerDay"], form.setError),
  });

  return (
    <form noValidate onSubmit={form.handleSubmit((values) => save.mutate(values))} className="panel p-6 sm:p-8">
      <FieldGroup className="gap-6">
        <TextField id="settings-name" label="Name" autoComplete="name" error={errors.displayName?.message} {...form.register("displayName")} />
        <div className="grid gap-6 @md/field-group:grid-cols-2">
          <SelectField
            id="settings-timezone"
            label="Timezone"
            error={errors.timezone?.message}
            hint={
              timezone === device ? (
                "Same as this device."
              ) : (
                <button
                  type="button"
                  className="text-left underline decoration-gold underline-offset-4"
                  onClick={() => form.setValue("timezone", device, { shouldDirty: true, shouldValidate: true })}
                >
                  Use this device&apos;s timezone, {device}
                </button>
              )
            }
            {...form.register("timezone")}
          >
            {timezones(me.timezone).map((zone) => (
              <option key={zone} value={zone} className="bg-card">
                {zone.replaceAll("_", " ")}
              </option>
            ))}
          </SelectField>
          <TimeField
            id="settings-cutoff"
            label="Day cutoff"
            hint="Trades closed from this time count for the next day. 00:00 uses normal days. A change also moves your past trades."
            error={errors.dayCutoff?.message}
            value={cutoff.field.value}
            onChange={cutoff.field.onChange}
            onBlur={cutoff.field.onBlur}
            buttonRef={cutoff.field.ref}
          />
          <TextField
            id="settings-loss"
            label="Daily loss limit (USD)"
            inputMode="decimal"
            autoComplete="off"
            placeholder="No limit"
            error={errors.dailyLossLimit?.message}
            {...form.register("dailyLossLimit")}
          />
          <TextField
            id="settings-trades"
            label="Trades per day"
            inputMode="numeric"
            autoComplete="off"
            placeholder="No limit"
            error={errors.maxTradesPerDay?.message}
            {...form.register("maxTradesPerDay")}
          />
        </div>
        <SaveRow label="Save settings" pending={save.isPending} saved={save.isSuccess && !isDirty} error={errors.root?.message} />
      </FieldGroup>
    </form>
  );
}
