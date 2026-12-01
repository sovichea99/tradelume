"use client";

import { useMutation, useQueryClient } from "@tanstack/react-query";
import { Check, Plus } from "lucide-react";
import { useId, useState } from "react";

import { Button } from "@/components/ui/button";
import { FieldError } from "@/components/ui/field";
import { Input } from "@/components/ui/input";
import { api, type Tag, type TagType } from "@/lib/api";
import { describe } from "@/lib/form-error";
import { queryKeys, useTags } from "@/lib/queries";
import { MAX_TAGS } from "@/lib/trades/schema";
import { cn } from "@/lib/utils";

type Props = { value: string[]; onChange: (ids: string[]) => void; error?: string };

export function TagPicker({ value, onChange, error }: Props) {
  return (
    <div className="flex flex-col gap-6">
      <Group type="SETUP" label="Setup tags" placeholder="Type a setup, e.g. Breakout" value={value} onChange={onChange} />
      <Group type="MISTAKE" label="Mistake tags" placeholder="Type a mistake, e.g. Moved my stop" value={value} onChange={onChange} />
      <FieldError>{error}</FieldError>
    </div>
  );
}

function Group({ type, label, placeholder, value, onChange }: Omit<Props, "error"> & { type: TagType; label: string; placeholder: string }) {
  const id = useId();
  const queryClient = useQueryClient();
  const tags = useTags();
  const [text, setText] = useState("");
  const name = text.trim();
  const own = tags.data?.filter((tag) => tag.type === type) ?? [];
  const shown = own.filter((tag) => value.includes(tag.id) || tag.name.toLowerCase().includes(name.toLowerCase()));
  const existing = own.find((tag) => tag.name.toLowerCase() === name.toLowerCase());
  const full = value.length >= MAX_TAGS;

  const create = useMutation({
    mutationFn: () => api.createTag(type, name),
    onSuccess: (tag) => {
      queryClient.setQueryData<Tag[]>(queryKeys.tags, (current = []) => [...current, tag].sort((a, b) => b.type.localeCompare(a.type) || a.name.localeCompare(b.name)));
      onChange([...value, tag.id]);
      setText("");
    },
    // The name can exist by now, added somewhere else.
    onError: () => void tags.refetch(),
  });
  const toggle = (tagId: string) => onChange(value.includes(tagId) ? value.filter((other) => other !== tagId) : [...value, tagId]);
  const add = () => {
    if (!name || create.isPending || full) return;
    if (existing) {
      if (!value.includes(existing.id)) toggle(existing.id);
      setText("");
    } else {
      create.mutate();
    }
  };

  return (
    <div role="group" aria-labelledby={`${id}-label`} className="flex flex-col gap-3">
      <label id={`${id}-label`} htmlFor={id} className="text-sm font-medium">
        {label}
      </label>
      {shown.length > 0 && (
        <div className="flex max-h-40 flex-wrap gap-2 overflow-y-auto p-0.5">
          {shown.map((tag) => {
            const chosen = value.includes(tag.id);
            return (
              <button
                key={tag.id}
                type="button"
                aria-pressed={chosen}
                disabled={!chosen && full}
                onClick={() => toggle(tag.id)}
                className={cn(
                  "flex max-w-full items-center gap-1.5 rounded-full border px-3 py-1.5 text-sm transition-colors outline-none focus-visible:ring-3 focus-visible:ring-ring/50 disabled:opacity-50",
                  chosen ? "border-gold bg-gold/20" : "hover:bg-foreground/5",
                  type === "MISTAKE" && !chosen && "border-dashed",
                )}
              >
                {chosen && <Check aria-hidden className="size-3.5 shrink-0 text-gold" />}
                <span className="truncate">{tag.name}</span>
              </button>
            );
          })}
        </div>
      )}
      <div className="flex gap-2">
        <Input
          id={id}
          value={text}
          maxLength={50}
          autoComplete="off"
          placeholder={placeholder}
          className="h-11 px-3 text-base md:text-base"
          onChange={(event) => {
            setText(event.target.value);
            create.reset();
          }}
          onKeyDown={(event) => {
            // Enter adds the tag. It must not save the trade.
            if (event.key === "Enter") {
              event.preventDefault();
              add();
            }
          }}
        />
        <Button type="button" variant="outline" className="h-11 px-4" disabled={!name || create.isPending || full} onClick={add}>
          <Plus />
          Add
        </Button>
      </div>
      {full && <p className="text-sm text-muted-foreground">A trade can have {MAX_TAGS} tags.</p>}
      <FieldError>{create.error ? describe(create.error) : undefined}</FieldError>
    </div>
  );
}
