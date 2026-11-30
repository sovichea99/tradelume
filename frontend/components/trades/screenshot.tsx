"use client";

import { useMutation, useQueryClient } from "@tanstack/react-query";
import { ImageUp } from "lucide-react";
import { useEffect, useId, useState } from "react";

import { LoadState } from "@/components/app/load-state";
import { Button } from "@/components/ui/button";
import { api, ApiError, type Trade } from "@/lib/api";
import { describe } from "@/lib/form-error";
import { queryKeys, useScreenshot } from "@/lib/queries";
import { cn } from "@/lib/utils";

const MAX_BYTES = 5 * 1024 * 1024;

class FileProblem extends Error {}

export function Screenshot({ trade, readOnly = false }: { trade: Trade; readOnly?: boolean }) {
  const id = useId();
  const queryClient = useQueryClient();
  const [confirming, setConfirming] = useState(false);
  const [dragging, setDragging] = useState(false);
  const image = useScreenshot(trade.id, trade.hasScreenshot);
  const changed = async (hasScreenshot: boolean) => {
    setConfirming(false);
    // Only this field: a newer version of the trade must still show up as a change made elsewhere.
    queryClient.setQueryData<Trade>(queryKeys.trade(trade.id), (current) => current && { ...current, hasScreenshot });
    await queryClient.resetQueries({ queryKey: queryKeys.screenshot(trade.id) });
  };
  const upload = useMutation({
    mutationFn: async (file: File) => {
      if (file.type !== "image/png" && file.type !== "image/jpeg") throw new FileProblem("Choose a PNG or JPEG image.");
      if (file.size > MAX_BYTES) throw new FileProblem("Choose an image of at most 5 MB.");
      return api.uploadScreenshot(trade.id, file);
    },
    onSuccess: () => changed(true),
  });
  const remove = useMutation({ mutationFn: () => api.removeScreenshot(trade.id), onSuccess: () => changed(false) });
  const busy = upload.isPending || remove.isPending;
  const choose = (files: FileList | null) => {
    const file = files?.[0];
    if (file && !busy) upload.mutate(file);
  };
  const error = upload.error ?? remove.error;

  return (
    <section className="panel flex flex-col gap-5 p-6 sm:p-8" aria-label="Screenshot">
      <h2 className="font-heading text-xl font-semibold">Screenshot</h2>
      {trade.hasScreenshot && (image.data ? <Preview image={image.data} /> : <LoadState error={image.error} retry={() => void image.refetch()} />)}
      {!readOnly && (
        <>
          <div className="flex flex-wrap items-center gap-3">
            <label
              htmlFor={id}
              onDragOver={(event) => {
                event.preventDefault();
                setDragging(true);
              }}
              onDragLeave={() => setDragging(false)}
              onDrop={(event) => {
                event.preventDefault();
                setDragging(false);
                choose(event.dataTransfer.files);
              }}
              className={cn(
                "flex cursor-pointer items-center gap-3 rounded-xl border border-dashed transition-colors hover:bg-foreground/5 has-focus-visible:ring-3 has-focus-visible:ring-ring/50",
                trade.hasScreenshot ? "px-4 py-2.5" : "w-full flex-col px-6 py-10 text-center",
                dragging && "border-gold bg-gold/10",
                busy && "pointer-events-none opacity-60",
              )}
            >
              <ImageUp className="size-5 text-gold" />
              <span>
                {upload.isPending ? "Uploading…" : trade.hasScreenshot ? "Replace" : "Choose an image, or drop one here"}
                {!trade.hasScreenshot && <span className="block text-sm text-muted-foreground">PNG or JPEG, up to 5 MB</span>}
              </span>
              <input
                id={id}
                type="file"
                accept="image/png,image/jpeg"
                className="sr-only"
                disabled={busy}
                onChange={(event) => {
                  choose(event.target.files);
                  // So that choosing the same file again is noticed.
                  event.target.value = "";
                }}
              />
            </label>
            {trade.hasScreenshot &&
              (confirming ? (
                <>
                  <span className="text-sm">Remove this screenshot?</span>
                  <Button variant="destructive" className="h-11 px-4" disabled={busy} onClick={() => remove.mutate()}>
                    Remove screenshot
                  </Button>
                  <Button variant="ghost" className="h-11 px-4" disabled={busy} onClick={() => setConfirming(false)}>
                    Cancel
                  </Button>
                </>
              ) : (
                <Button variant="ghost" className="h-11 px-4 text-base" disabled={busy} onClick={() => setConfirming(true)}>
                  Remove
                </Button>
              ))}
          </div>
          {error && (
            <p role="alert" className="text-sm text-destructive">
              {explain(error)}
            </p>
          )}
        </>
      )}
    </section>
  );
}

function Preview({ image }: { image: Blob }) {
  const [url, setUrl] = useState<string | null>(null);
  useEffect(() => {
    const created = URL.createObjectURL(image);
    // eslint-disable-next-line react-hooks/set-state-in-effect -- the address must be released again in the cleanup
    setUrl(created);
    return () => URL.revokeObjectURL(created);
  }, [image]);
  if (!url) return null;
  return (
    <a href={url} target="_blank" rel="noreferrer" className="block overflow-hidden rounded-xl border outline-none focus-visible:ring-3 focus-visible:ring-ring/50">
      {/* eslint-disable-next-line @next/next/no-img-element -- a private image that only exists in this browser tab */}
      <img src={url} alt="Screenshot of this trade. Opens in a new tab." className="max-h-[32rem] w-full object-contain motion-safe:animate-rise" />
    </a>
  );
}

function explain(error: Error): string {
  if (error instanceof FileProblem) return error.message;
  if (error instanceof ApiError) {
    if (error.status === 413) return "Choose an image of at most 5 MB.";
    const problem = error.fieldErrors.find(({ field }) => field === "file");
    if (problem) return `The image ${problem.message}.`;
  }
  return describe(error);
}
