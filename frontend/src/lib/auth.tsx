"use client";

import { createContext, useCallback, useContext, useEffect, useMemo, useState } from "react";
import { ApiError, api, setAccessToken } from "./api";
import { ADMIN_TOKEN_KEY } from "./constants";

type AuthStatus = "loading" | "authenticated" | "anonymous";

interface AuthContextValue {
  status: AuthStatus;
  token: string | null;
  login: (email: string, password: string) => Promise<void>;
  logout: () => Promise<void>;
}

const AuthContext = createContext<AuthContextValue | null>(null);

export function AuthProvider({ children }: { children: React.ReactNode }) {
  const [status, setStatus] = useState<AuthStatus>("loading");
  const [token, setToken] = useState<string | null>(null);

  const applyToken = useCallback((next: string | null) => {
    setAccessToken(next);
    setToken(next);
    if (typeof window !== "undefined") {
      if (next) window.sessionStorage.setItem(ADMIN_TOKEN_KEY, next);
      else window.sessionStorage.removeItem(ADMIN_TOKEN_KEY);
    }
  }, []);

  useEffect(() => {
    const cached = typeof window !== "undefined" ? window.sessionStorage.getItem(ADMIN_TOKEN_KEY) : null;
    if (cached) {
      applyToken(cached);
      setStatus("authenticated");
    }
    // Rotate the short-lived access token using the httpOnly refresh cookie.
    api
      .refresh()
      .then((response) => {
        applyToken(response.accessToken);
        setStatus("authenticated");
      })
      .catch((error: unknown) => {
        if (error instanceof ApiError && cached) {
          setStatus("authenticated");
          return;
        }
        applyToken(null);
        setStatus("anonymous");
      });
  }, [applyToken]);

  const login = useCallback(
    async (email: string, password: string) => {
      const response = await api.login(email, password);
      applyToken(response.accessToken);
      setStatus("authenticated");
    },
    [applyToken],
  );

  const logout = useCallback(async () => {
    try {
      await api.logout();
    } catch {
      // Logging out locally is best-effort; the refresh cookie is cleared server-side when reachable.
    }
    applyToken(null);
    setStatus("anonymous");
  }, [applyToken]);

  const value = useMemo<AuthContextValue>(
    () => ({ status, token, login, logout }),
    [status, token, login, logout],
  );

  return <AuthContext.Provider value={value}>{children}</AuthContext.Provider>;
}

export function useAuth(): AuthContextValue {
  const context = useContext(AuthContext);
  if (!context) {
    throw new Error("useAuth must be used within an AuthProvider");
  }
  return context;
}
