import { useMutation } from "@tanstack/react-query";

import { api } from "@/lib/api";
import { announceLogout } from "@/lib/auth/logout-channel";

export function useLogout() {
  return useMutation({
    mutationFn: api.logout,
    onSuccess: () => {
      announceLogout();
      window.location.replace("/login");
    },
  });
}
