"use client";

import { useMutation, useQueryClient } from "@tanstack/react-query";
import { useId, useState } from "react";

import { LoadState } from "@/components/app/load-state";
import { Button } from "@/components/ui/button";
import { FieldError } from "@/components/ui/field";
import { Input } from "@/components/ui/input";
import { api, type Tag } from "@/lib/api";
import { describe } from "@/lib/form-error";
import { queryKeys, useTags } from "@/lib/queries";

export function TagSettings() {
  const tags = useTags();
  if (!tags.data) return <LoadState error={tags.error} retry={() => void tags.refetch()} />;
  if (tags.data.length === 0) return <p className="panel p-6 text-muted-foreground">You have no tags yet.</p>;
  return (
    <div className="panel flex flex-col gap-8 p-6 sm:p-8">
      <Group title="Setups" tags={tags.data.filter(({ type }) => type === "SETUP")} />
      <Group title="Mistakes" tags={tags.data.filter(({ type }) => type === "MISTAKE")} />
    </div>
  );
}

function Group({ title, tags }: { title: string; tags: Tag[] }) {
  if (tags.length === 0) return null;
  return (
    <div className="flex flex-col gap-3">
      <h3 className="font-heading text-lg font-semibold">{title}</h3>
      <ul className="divide-y">
        {tags.map((tag) => (
          <Row key={tag.id} tag={tag} />
        ))}
      </ul>
    </div>
  );
}

function Row({ tag }: { tag: Tag }) {
  const id = useId();
  const queryClient = useQueryClient();
  const [mode, setMode] = useState<"show" | "rename" | "delete">("show");
  const [name, setName] = useState(tag.name);
  const changed = () => {
    void queryClient.invalidateQueries({ queryKey: queryKeys.tags });
    void queryClient.invalidateQueries({ queryKey: queryKeys.trades });
    void queryClient.invalidateQueries({ queryKey: ["trade"] });
  };
  const rename = useMutation({
    mutationFn: () => api.renameTag(tag.id, name.trim()),
    onSuccess: () => {
      setMode("show");
      changed();
    },
  });
  const remove = useMutation({ mutationFn: () => api.deleteTag(tag.id), onSuccess: changed });
  const close = () => {
    setMode("show");
    setName(tag.name);
    rename.reset();
    remove.reset();
  };
  const trades = tag.tradeCount === 1 ? "1 trade" : `${tag.tradeCount} trades`;
  const error = rename.error ?? remove.error;

  return (
    <li className="flex flex-col gap-2 py-3">
      {mode === "rename" ? (
        <form
          className="flex flex-wrap items-center gap-2"
          onSubmit={(event) => {
            event.preventDefault();
            if (name.trim()) rename.mutate();
          }}
        >
          <label htmlFor={id} className="sr-only">
            New name for {tag.name}
          </label>
          <Input id={id} value={name} maxLength={50} autoComplete="off" autoFocus className="h-10 min-w-40 flex-1 text-base md:text-base" onChange={(event) => setName(event.target.value)} />
          <Button type="submit" className="h-10 px-4" disabled={!name.trim() || rename.isPending}>
            Save
          </Button>
          <Button type="button" variant="ghost" className="h-10 px-4" onClick={close}>
            Cancel
          </Button>
        </form>
      ) : (
        <div className="flex flex-wrap items-center gap-x-3 gap-y-2">
          <span className="min-w-0 flex-1 basis-40 break-words">
            {tag.name} <span className="text-sm text-muted-foreground">{trades}</span>
          </span>
          {mode === "delete" ? (
            <>
              <span className="text-sm">{tag.tradeCount > 0 ? `Remove it from ${trades}? The trades stay.` : "Delete this tag?"}</span>
              <Button type="button" variant="destructive" className="h-10 px-4" disabled={remove.isPending} onClick={() => remove.mutate()}>
                Delete tag
              </Button>
              <Button type="button" variant="ghost" className="h-10 px-4" disabled={remove.isPending} onClick={close}>
                Cancel
              </Button>
            </>
          ) : (
            <>
              <Button type="button" variant="ghost" className="h-10 px-3" aria-label={`Rename ${tag.name}`} onClick={() => setMode("rename")}>
                Rename
              </Button>
              <Button type="button" variant="ghost" className="h-10 px-3" aria-label={`Delete ${tag.name}`} onClick={() => setMode("delete")}>
                Delete
              </Button>
            </>
          )}
        </div>
      )}
      <FieldError>{error ? describe(error) : undefined}</FieldError>
    </li>
  );
}
