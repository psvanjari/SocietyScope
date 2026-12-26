"use client";

import {
  createContext,
  useCallback,
  useContext,
  useEffect,
  useMemo,
  useState,
  type ReactNode,
} from "react";
import {
  ApiClientError,
  fetchCurrentUser,
  loginUser,
  registerUser,
} from "@/lib/api";
import {
  AUTH_TOKEN_KEY,
  clearStoredToken,
  getStoredToken,
  setStoredToken,
} from "@/lib/auth-storage";
import type {
  AuthResponse,
  LoginRequest,
  RegisterRequest,
  UserSummary,
} from "@/types/auth";

interface AuthContextValue {
  user: UserSummary | null;
  token: string | null;
  isLoading: boolean;
  isAuthenticated: boolean;
  isModeratorOrAdmin: boolean;
  login: (payload: LoginRequest) => Promise<AuthResponse>;
  register: (payload: RegisterRequest) => Promise<AuthResponse>;
  logout: () => void;
  refreshUser: () => Promise<UserSummary | null>;
}

const AuthContext = createContext<AuthContextValue | null>(null);

export function AuthProvider({ children }: { children: ReactNode }) {
  const [user, setUser] = useState<UserSummary | null>(null);
  const [token, setToken] = useState<string | null>(null);
  const [isLoading, setIsLoading] = useState<boolean>(true);

  const hydrateFromToken = useCallback(
    async (candidateToken: string | null, signal?: AbortSignal) => {
      if (!candidateToken) {
        if (!signal?.aborted) {
          setToken(null);
          setUser(null);
          setIsLoading(false);
        }
        return null;
      }

      try {
        const profile = await fetchCurrentUser(candidateToken, signal);
        if (!signal?.aborted) {
          setToken(candidateToken);
          setUser(profile);
          setIsLoading(false);
        }
        return profile;
      } catch (err: unknown) {
        if (signal?.aborted) {
          return null;
        }

        if (
          err instanceof ApiClientError &&
          (err.status === 401 || err.status === 403)
        ) {
          clearStoredToken();
          setToken(null);
          setUser(null);
        }
        setIsLoading(false);
        return null;
      }
    },
    []
  );

  useEffect(() => {
    const controller = new AbortController();

    void Promise.resolve().then(() => {
      if (!controller.signal.aborted) {
        const storedToken = getStoredToken();
        return hydrateFromToken(storedToken, controller.signal);
      }
    });

    const handleStorage = (event: StorageEvent) => {
      if (event.key === AUTH_TOKEN_KEY) {
        const updatedToken = getStoredToken();
        void hydrateFromToken(updatedToken);
      }
    };

    window.addEventListener("storage", handleStorage);

    return () => {
      controller.abort();
      window.removeEventListener("storage", handleStorage);
    };
  }, [hydrateFromToken]);

  const applyAuthResponse = useCallback((auth: AuthResponse) => {
    setStoredToken(auth.accessToken);
    setToken(auth.accessToken);
    setUser(auth.user);
    setIsLoading(false);
    return auth;
  }, []);

  const login = useCallback(
    async (payload: LoginRequest) => {
      const response = await loginUser(payload);
      return applyAuthResponse(response);
    },
    [applyAuthResponse]
  );

  const register = useCallback(
    async (payload: RegisterRequest) => {
      const response = await registerUser(payload);
      return applyAuthResponse(response);
    },
    [applyAuthResponse]
  );

  const logout = useCallback(() => {
    clearStoredToken();
    setToken(null);
    setUser(null);
    setIsLoading(false);
  }, []);

  const refreshUser = useCallback(() => {
    return hydrateFromToken(token ?? getStoredToken());
  }, [hydrateFromToken, token]);

  const value = useMemo<AuthContextValue>(
    () => ({
      user,
      token,
      isLoading,
      isAuthenticated: Boolean(user && token),
      isModeratorOrAdmin:
        user?.role === "MODERATOR" || user?.role === "ADMIN",
      login,
      register,
      logout,
      refreshUser,
    }),
    [user, token, isLoading, login, register, logout, refreshUser]
  );

  return <AuthContext.Provider value={value}>{children}</AuthContext.Provider>;
}

export function useAuth(): AuthContextValue {
  const ctx = useContext(AuthContext);
  if (!ctx) {
    throw new Error("useAuth must be used inside AuthProvider");
  }
  return ctx;
}
