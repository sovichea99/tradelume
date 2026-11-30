"use client";

import { useMutation } from "@tanstack/react-query";
import { useRouter } from "next/navigation";
import { useState } from "react";

import { Button } from "@/components/ui/button";
import { api, type Trade } from "@/lib/api";
import { describe } from "@/lib/form-error";
import { useTradeChanged } from "@/lib/queries";

export function DeleteTrade({ trade }: { trade: Trade }) {
  const router = useRouter();
  const changed = useTradeChanged();
  const [confirming, setConfirming] = useState(false);
  const remove = useMutation({
    mutationFn: () => api.deleteTrade(trade.id),
    onSuccess: () => {
      router.replace("/trades");
      changed(trade.id);
    },
  });

  if (!confirming) {
    return (
      <Button type="button" variant="ghost" className="h-11 px-4 text-base" onClick={() => setConfirming(true)}>
        Delete
      </Button>
    );
  }
  return (
    <div className="flex flex-wrap items-center gap-2">
      <span className="text-sm">Delete this trade? You can&apos;t undo it.</span>
      <Button type="button" variant="destructive" className="h-11 px-4" disabled={remove.isPending} onClick={() => remove.mutate()}>
        Delete trade
      </Button>
      <Button type="button" variant="ghost" className="h-11 px-4" disabled={remove.isPending} onClick={() => setConfirming(false)}>
        Cancel
      </Button>
      {remove.isError && (
        <span role="alert" className="text-sm text-destructive">
          {describe(remove.error)}
        </span>
      )}
    </div>
  );
}
