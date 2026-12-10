import { useCallback, useEffect, useState } from "react";
import { api } from "./api/index.js";

/** Current account (null for guests) and whether Google sign-in is configured on the server. */
export function useAuth() {
  const [state, setState] = useState({
    user: null,
    googleEnabled: false,
    ready: false,
  });
  const refresh = useCallback(async () => {
    try {
      const session = await api("/auth/me");
      setState({
        user: session?.user ?? null,
        googleEnabled: !!session?.googleEnabled,
        ready: true,
      });
    } catch {
      // Practising still works as a guest when the account service is unreachable.
      setState((current) => ({ ...current, ready: true }));
    }
  }, []);
  useEffect(() => {
    void refresh();
  }, [refresh]);
  const signedIn = useCallback(
    (session) => {
      setState({
        user: session?.user ?? null,
        googleEnabled: !!session?.googleEnabled,
        ready: true,
      });
      // Sign-in rotates the CSRF token; this request picks up the new cookie.
      void refresh();
    },
    [refresh],
  );
  const logout = useCallback(async () => {
    await api("/auth/logout", { method: "POST" });
    setState((current) => ({ ...current, user: null }));
    void refresh();
  }, [refresh]);
  return { ...state, refresh, signedIn, logout };
}
