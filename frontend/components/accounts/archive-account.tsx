"use client";

import { useMutation, useQueryClient } from "@tanstack/react-query";
import { useState } from "react";

import { Button } from "@/components/ui/button";
import { api, type Account } from "@/lib/api";
import { describe } from "@/lib/form-error";
import { queryKeys } from "@/lib/queries";

export function ArchiveAccount({ account }: { account: Account }) {
  const queryClient = useQueryClient();
  const [confirming, setConfirming] = useState(false);
  const archive = useMutation({
    mutationFn: () => api.archiveAccount(account.id),
    onSuccess: () =>
      queryClient.setQueryData<Account[]>(queryKeys.accounts, (current = []) => current.filter((item) => item.id !== account.id)),
  });

  if (!confirming) {
    return (
      <Button type="button" variant="ghost" className="h-11 px-4 text-base" onClick={() => setConfirming(true)}>
        Archive
      </Button>
    );
  }
  return (
    <div className="flex flex-wrap items-center gap-2">
      <span className="text-sm">Archive {account.name}? It is hidden, and its history is kept.</span>
      <Button type="button" variant="destructive" className="h-11 px-4" disabled={archive.isPending} onClick={() => archive.mutate()}>
        Archive account
      </Button>
      <Button type="button" variant="ghost" className="h-11 px-4" disabled={archive.isPending} onClick={() => setConfirming(false)}>
        Cancel
      </Button>
      {archive.isError && (
        <span role="alert" className="text-sm text-destructive">
          {describe(archive.error)}
        </span>
      )}
    </div>
  );
}
