"use client";

import { zodResolver } from "@hookform/resolvers/zod";
import { useMutation } from "@tanstack/react-query";
import { useRouter } from "next/navigation";
import { useId, useLayoutEffect } from "react";
import { useController, useForm, useWatch, type Control } from "react-hook-form";

import { ChoiceField } from "@/components/form/choice-field";
import { DateTimeField } from "@/components/form/date-time-field";
import { SaveRow } from "@/components/form/save-row";
import { SelectField } from "@/components/form/select-field";
import { TextField } from "@/components/form/text-field";
import { TagPicker } from "@/components/tags/tag-picker";
import { Field, FieldError, FieldGroup, FieldLabel } from "@/components/ui/field";
import { Textarea } from "@/components/ui/textarea";
import { UNIT } from "@/lib/accounts/labels";
import { api, ApiError, type Account, type Trade } from "@/lib/api";
import { showFormError } from "@/lib/form-error";
import { useTags, useTradeChanged } from "@/lib/queries";
import { toLocalInput } from "@/lib/time";
import type { Prefill } from "@/lib/trades/prefill";
import { tradeSchema, toFields, toForm, toMoment, type TradeForm as Values } from "@/lib/trades/schema";

const SIDES = [
  { value: "BUY", title: "Buy", text: "Profits when the price rises." },
  { value: "SELL", title: "Sell", text: "Profits when the price falls." },
];
const SKIPPED = "This time doesn't exist: the clock skips it that day.";

type Props = {
  account: Account;
  timezone: string;
  /** Null to add a trade. */
  trade: Trade | null;
  /** For a new trade. Give the form another key when it changes. */
  prefill?: Prefill;
  onSaved?: (saved: Trade) => void;
  onConflict?: () => void;
  children?: React.ReactNode;
};

export function TradeForm({ account, timezone, trade, prefill, onSaved, onConflict, children }: Props) {
  // Next.js can keep another trade form in the page, hidden. Equal ids would mix up their labels.
  const id = useId();
  const router = useRouter();
  const changed = useTradeChanged();
  const tags = useTags();
  const form = useForm<Values>({ resolver: zodResolver(tradeSchema), defaultValues: toForm(trade, timezone, prefill) });
  const { errors } = form.formState;
  const [closed, tagIds] = useWatch({ control: form.control, name: ["closed", "tagIds"] });
  const { reset } = form;

  // Next.js keeps hidden pages in memory. A finished new trade must not come back as a draft.
  useLayoutEffect(() => () => reset(toForm(trade, timezone, prefill)), [reset, trade, timezone, prefill]);

  const save = useMutation({
    mutationFn: ({ values, openedAt, closedAt }: { values: Values; openedAt: string; closedAt: string | null }) => {
      // A tag that was deleted somewhere else meanwhile must not stop the trade from being saved.
      const known = new Set(tags.data?.map((tag) => tag.id));
      const fields = toFields(tags.data ? { ...values, tagIds: values.tagIds.filter((tagId) => known.has(tagId)) } : values, openedAt, closedAt);
      return trade ? api.updateTrade(trade.id, trade.version, fields) : api.createTrade(account.id, fields);
    },
    onSuccess: (saved) => {
      changed(saved.id, saved);
      onSaved?.(saved);
      router.push("/trades");
    },
    onError: (error) => {
      if (error instanceof ApiError && error.code === "CONFLICT") onConflict?.();
      if (error instanceof ApiError && error.fieldErrors.some(({ field }) => field === "tagIds")) {
        void tags.refetch();
        form.setError("tagIds", { message: "One of the tags was deleted somewhere else. It was taken away here, so save again." });
        return;
      }
      showFormError(
        error,
        ["side", "lot", "entryPrice", "exitPrice", "stopLoss", "takeProfit", "fees", "openedAt", "closedAt", "notes", "emotion", "rating", "tagIds"],
        form.setError,
      );
    },
  });

  const submit = form.handleSubmit((values) => {
    const openedAt = toMoment(values.openedAt, trade?.openedAt, timezone);
    const closedAt = values.closed ? toMoment(values.closedAt, trade?.closedAt, timezone) : null;
    if (!openedAt) form.setError("openedAt", { message: SKIPPED }, { shouldFocus: true });
    else if (values.closed && !closedAt) form.setError("closedAt", { message: SKIPPED }, { shouldFocus: true });
    else save.mutate({ values, openedAt, closedAt });
  });

  const price = { inputMode: "decimal", autoComplete: "off" } as const;
  const closedField = form.register("closed", {
    onChange: (event: { target: { checked: boolean } }) => {
      if (event.target.checked && !form.getValues("closedAt")) form.setValue("closedAt", toLocalInput(new Date(), timezone));
    },
  });

  return (
    <form noValidate onSubmit={submit} className="panel p-6 sm:p-8">
      <FieldGroup className="gap-7">
        <div className="grid gap-7 @5xl/field-group:grid-cols-2 @5xl/field-group:gap-x-12">
          <FieldGroup className="gap-7">
            <ChoiceField legend="Side" options={SIDES} {...form.register("side")} />
            <div className="grid gap-6 @md/field-group:grid-cols-2">
              <TextField id={`${id}-lot`} label={account.currency === "USC" ? "Lot (cent lots)" : "Lot"} {...price} placeholder="0.10" error={errors.lot?.message} {...form.register("lot")} />
              <TextField id={`${id}-entry`} label="Entry price" {...price} placeholder="2650.00" error={errors.entryPrice?.message} {...form.register("entryPrice")} />
              <TextField id={`${id}-sl`} label="Stop loss" {...price} placeholder="Optional" error={errors.stopLoss?.message} {...form.register("stopLoss")} />
              <TextField id={`${id}-tp`} label="Take profit" {...price} placeholder="Optional" error={errors.takeProfit?.message} {...form.register("takeProfit")} />
              <MomentField control={form.control} name="openedAt" id={`${id}-opened`} label="Opened" timezone={timezone} />
              <TextField
                id={`${id}-fees`}
                label={`Fees (${UNIT[account.currency]})`}
                {...price}
                inputMode="text"
                placeholder="0.00"
                hint="Costs are positive. A credit, such as positive swap, is negative."
                error={errors.fees?.message}
                {...form.register("fees")}
              />
            </div>

            <div className="flex flex-col gap-6 border-t pt-6">
              <label className="flex w-fit cursor-pointer items-center gap-3 font-medium">
                <input type="checkbox" className="size-5 accent-gold" {...closedField} />
                This trade is closed
              </label>
              {closed && (
                <div className="grid gap-6 motion-safe:animate-rise @md/field-group:grid-cols-2">
                  <TextField id={`${id}-exit`} label="Exit price" {...price} placeholder="2655.50" error={errors.exitPrice?.message} {...form.register("exitPrice")} />
                  <MomentField control={form.control} name="closedAt" id={`${id}-closed`} label="Closed" timezone={timezone} />
                </div>
              )}
            </div>
          </FieldGroup>
          <FieldGroup className="gap-7 @5xl/field-group:border-l @5xl/field-group:pl-12">
            <Field data-invalid={Boolean(errors.notes)}>
              <FieldLabel htmlFor={`${id}-notes`}>Notes</FieldLabel>
              <Textarea id={`${id}-notes`} rows={4} placeholder="Why did you take this trade?" className="text-base min-h-32 md:text-base" aria-invalid={Boolean(errors.notes)} {...form.register("notes")} />
              <FieldError>{errors.notes?.message}</FieldError>
            </Field>
            <TagPicker value={tagIds} onChange={(next) => form.setValue("tagIds", next, { shouldDirty: true, shouldValidate: form.formState.isSubmitted })} error={errors.tagIds?.message} />
            <div className="grid gap-6 @md/field-group:grid-cols-2">
              <TextField id={`${id}-emotion`} label="Emotion" autoComplete="off" placeholder="Calm, rushed, unsure" error={errors.emotion?.message} {...form.register("emotion")} />
              <SelectField id={`${id}-rating`} label="How well did you follow your plan?" error={errors.rating?.message} {...form.register("rating")}>
                <option value="" className="bg-card">
                  No rating
                </option>
                {["1, not at all", "2", "3", "4", "5, completely"].map((text, index) => (
                  <option key={text} value={index + 1} className="bg-card">
                    {text}
                  </option>
                ))}
              </SelectField>
            </div>
          </FieldGroup>
        </div>
        <SaveRow label={trade ? "Save trade" : "Add trade"} pending={save.isPending} error={errors.root?.message}>
          {children}
        </SaveRow>
      </FieldGroup>
    </form>
  );
}

function MomentField({ control, name, timezone, ...props }: { control: Control<Values>; name: "openedAt" | "closedAt"; id: string; label: string; timezone: string }) {
  const { field, fieldState } = useController({ control, name });
  return (
    <DateTimeField
      {...props}
      timezone={timezone}
      hint={`Time in ${timezone.replaceAll("_", " ")}.`}
      value={field.value}
      error={fieldState.error?.message}
      onChange={field.onChange}
      onBlur={field.onBlur}
      buttonRef={field.ref}
    />
  );
}
