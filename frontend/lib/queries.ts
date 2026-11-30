import { useQuery, useQueryClient } from "@tanstack/react-query";

import { api, type Trade, type TradeFilter } from "@/lib/api";

export const queryKeys = {
  me: ["me"],
  usage: ["usage"],
  accounts: ["accounts"],
  trades: ["trades"],
  trade: (id: string) => ["trade", id],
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
  };
}
