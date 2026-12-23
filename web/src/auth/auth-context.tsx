import { createContext, useContext, useState } from "react";
import type { ReactNode } from "react";
import { ApiError, login, logout } from "../api/auth";
import type { Session, User } from "../api/auth";

interface AuthState {
  user: User | null;
  signIn: (email: string, password: string) => Promise<void>;
  signOut: () => Promise<void>;
}

const AuthContext = createContext<AuthState | null>(null);

const PANEL_ROLES = ["ADMIN", "STAFF"];
const STORAGE_KEY = "eakademik.session";

function loadSession(): User | null {
  try {
    const raw = localStorage.getItem(STORAGE_KEY);
    if (!raw) return null;
    const session = JSON.parse(raw) as Session;
    if (session.exp * 1000 <= Date.now()) {
      localStorage.removeItem(STORAGE_KEY);
      return null;
    }
    return session.role && PANEL_ROLES.includes(session.role) ? session : null;
  } catch {
    return null;
  }
}

export function AuthProvider({ children }: { children: ReactNode }) {
  const [user, setUser] = useState<User | null>(loadSession);

  async function signIn(email: string, password: string) {
    const session = await login(email, password);
    if (!session.role || !PANEL_ROLES.includes(session.role)) {
      await logout().catch(() => {});
      throw new ApiError(403, "Brak uprawnień");
    }
    localStorage.setItem(STORAGE_KEY, JSON.stringify(session));
    setUser(session);
  }

  async function signOut() {
    await logout().catch(() => {});
    localStorage.removeItem(STORAGE_KEY);
    setUser(null);
  }

  return (
    <AuthContext.Provider value={{ user, signIn, signOut }}>
      {children}
    </AuthContext.Provider>
  );
}

// eslint-disable-next-line react-refresh/only-export-components
export function useAuth() {
  const ctx = useContext(AuthContext);
  if (!ctx) throw new Error("useAuth must be used inside AuthProvider");
  return ctx;
}
