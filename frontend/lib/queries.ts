import { useQuery, useQueryClient } from "@tanstack/react-query";

import { api, type BreakdownBy, type Trade, type TradeFilter } from "@/lib/api";

export const queryKeys = {
  me: ["me"],
  usage: ["usage"],
  accounts: ["accounts"],
  trades: ["trades"],
  trade: (id: string) => ["trade", id],
  tags: ["tags"],
  screenshot: (id: string) => ["screenshot", id],
} as const;

export function useMe() {
  return useQuery({ queryKey: queryKeys.me, queryFn: api.me });
}

export function useUsage() {
  return useQuery({ queryKey: queryKeys.usage, queryFn: api.usage });
}

export function useAccounts() {
  return useQuery({ queryKey: queryKeys.accounts, queryFn: api.accounts });
}

export function useTrades(filter: TradeFilter, enabled = true) {
  return useQuery({ queryKey: [...queryKeys.trades, filter], queryFn: () => api.trades(filter), enabled });
}

/** Below the key of the trades, so that every change of a trade also refreshes it. */
export function useMonth(accountId: string | undefined, month: string | undefined) {
  return useQuery({
    queryKey: [...queryKeys.trades, "month", accountId, month ?? "current"],
    queryFn: () => api.month(accountId!, month),
    enabled: accountId !== undefined,
  });
}

export function useOverview(accountId: string, from: string | undefined, enabled: boolean) {
  return useQuery({
    queryKey: [...queryKeys.trades, "overview", accountId, from ?? "all"],
    queryFn: () => api.overview(accountId, from),
    enabled,
    // Another period may keep the old numbers until the new ones are there. Another account must not.
    placeholderData: (previous) => (previous?.accountId === accountId ? previous : undefined),
  });
}

export function useBreakdown(accountId: string | undefined, by: BreakdownBy, from: string | undefined, enabled: boolean) {
  return useQuery({
    queryKey: [...queryKeys.trades, "breakdown", accountId, by, from ?? "all"],
    queryFn: () => api.breakdown(accountId!, by, from),
    enabled: enabled && accountId !== undefined,
    placeholderData: (previous) => (previous?.accountId === accountId && previous?.by === by ? previous : undefined),
  });
}

export function useEquityCurve(accountId: string, from: string | undefined, enabled: boolean) {
  return useQuery({
    queryKey: [...queryKeys.trades, "equity", accountId, from ?? "all"],
    queryFn: () => api.equityCurve(accountId, from),
    enabled,
    placeholderData: (previous) => (previous?.accountId === accountId ? previous : undefined),
  });
}

/** Below the key of the trades, so that every change of a trade or of the settings also refreshes it. */
export function useRiskStatus() {
  return useQuery({
    queryKey: [...queryKeys.trades, "risk"],
    queryFn: api.riskStatus,
    // At the latest when a new trading day starts.
    refetchInterval: ({ state }) => {
      if (!state.data) return false;
      const untilNextDay = Date.parse(state.data.nextDayAt) - Date.now() + 1_000;
      return Math.min(Math.max(untilNextDay, 5_000), 10 * 60_000);
    },
  });
}

export function useTags() {
  return useQuery({ queryKey: queryKeys.tags, queryFn: api.tags });
}

export function useTrade(id: string) {
  return useQuery({ queryKey: queryKeys.trade(id), queryFn: () => api.trade(id) });
}

export function useScreenshot(id: string, enabled: boolean) {
  return useQuery({ queryKey: queryKeys.screenshot(id), queryFn: () => api.screenshot(id), enabled, staleTime: Infinity });
}

/** Call after a trade was saved (with the result) or deleted. */
export function useTradeChanged() {
  const queryClient = useQueryClient();
  return (id: string, saved?: Trade) => {
    if (saved) queryClient.setQueryData(queryKeys.trade(id), saved);
    else queryClient.removeQueries({ queryKey: queryKeys.trade(id) });
    void queryClient.invalidateQueries({ queryKey: queryKeys.trades });
    void queryClient.invalidateQueries({ queryKey: queryKeys.usage });
    void queryClient.invalidateQueries({ queryKey: queryKeys.tags });
  };
}
