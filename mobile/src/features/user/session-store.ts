import { create } from "zustand";
import { queryClient } from "../../lib/query-client-provider";
import {
  getRoleFromJwt,
  getUserIdFromJwt,
  isJwtExpired,
  jwtExpiryMs,
} from "./jwt";
import { clearToken, getTokenSync, saveToken } from "./user-session";

function readStoredToken(): string | null {
  const stored = getTokenSync();
  if (!stored) return null;

  if (
    isJwtExpired(stored) ||
    getUserIdFromJwt(stored) === null ||
    getRoleFromJwt(stored) !== "RESIDENT"
  ) {
    void clearToken();
    return null;
  }

  return stored;
}

type SessionState = {
  token: string | null;
  signIn: (token: string) => Promise<void>;
  clearLocal: () => Promise<void>;
};

let expiryTimer: ReturnType<typeof setTimeout> | undefined;

function armExpiry(token: string | null) {
  clearTimeout(expiryTimer);
  const expMs = token ? jwtExpiryMs(token) : null;
  if (expMs === null) return;
  expiryTimer = setTimeout(
    () => {
      void useSessionStore.getState().clearLocal();
    },
    Math.max(0, expMs - Date.now()),
  );
}

export const useSessionStore = create<SessionState>((set) => ({
  token: readStoredToken(),
  signIn: async (token) => {
    await saveToken(token);
    set({ token });
    armExpiry(token);
  },
  clearLocal: async () => {
    armExpiry(null);
    queryClient.clear();
    await clearToken();
    set({ token: null });
  },
}));

armExpiry(useSessionStore.getState().token);
