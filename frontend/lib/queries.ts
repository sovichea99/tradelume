import { useQuery } from "@tanstack/react-query";

import { api } from "@/lib/api";

export const queryKeys = { me: ["me"], accounts: ["accounts"] } as const;

export function useMe() {
  return useQuery({ queryKey: queryKeys.me, queryFn: api.me });
}

export function useAccounts() {
  return useQuery({ queryKey: queryKeys.accounts, queryFn: api.accounts });
}
