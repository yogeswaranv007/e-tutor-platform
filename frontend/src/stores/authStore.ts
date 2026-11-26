import { create } from "zustand";
import type { UserResponse } from "@/types/auth";

interface AuthState {
  accessToken: string | null;
  user: UserResponse | null;
  initialized: boolean;
  setSession: (accessToken: string, user: UserResponse) => void;
  clearSession: () => void;
  setInitialized: (initialized: boolean) => void;
}

/**
 * Access token is stored strictly in JS memory (never localStorage) to prevent XSS exfiltration.
 * Persistent sessions use the HttpOnly refresh_token cookie via /api/v1/auth/refresh.
 */
export const useAuthStore = create<AuthState>((set) => ({
  accessToken: null,
  user: null,
  initialized: false,
  setSession: (accessToken, user) => set({ accessToken, user, initialized: true }),
  clearSession: () => set({ accessToken: null, user: null, initialized: true }),
  setInitialized: (initialized) => set({ initialized }),
}));
