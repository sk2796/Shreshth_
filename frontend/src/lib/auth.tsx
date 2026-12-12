import { createContext, useCallback, useContext, useEffect, useState, type ReactNode } from 'react';
import { apiFetch, getStoredAuth, setStoredAuth } from './api';
import type { AuthResponse, Role, UserSummary } from '../types/erp';

interface AuthContextValue {
  user: UserSummary | null;
  isAuthenticated: boolean;
  login: (tenantCode: string, username: string, password: string) => Promise<void>;
  logout: () => Promise<void>;
  hasAnyRole: (...roles: Role[]) => boolean;
}

const AuthContext = createContext<AuthContextValue | null>(null);

export function AuthProvider({ children }: { children: ReactNode }) {
  const [user, setUser] = useState<UserSummary | null>(() => getStoredAuth()?.user ?? null);

  useEffect(() => {
    const sync = () => setUser(getStoredAuth()?.user ?? null);
    window.addEventListener('storage', sync);
    return () => window.removeEventListener('storage', sync);
  }, []);

  const login = useCallback(async (tenantCode: string, username: string, password: string) => {
    const resp = await apiFetch<AuthResponse>(
      '/auth/login',
      {
        method: 'POST',
        body: JSON.stringify({ tenantCode, username, password }),
      },
      false
    );
    setStoredAuth({
      accessToken: resp.accessToken,
      refreshToken: resp.refreshToken,
      user: resp.user,
    });
    setUser(resp.user);
  }, []);

  const logout = useCallback(async () => {
    const stored = getStoredAuth();
    if (stored?.refreshToken) {
      try {
        await apiFetch<void>(
          '/auth/logout',
          {
            method: 'POST',
            body: JSON.stringify({ refreshToken: stored.refreshToken }),
          },
          false
        );
      } catch {
        // clear local session regardless
      }
    }
    setStoredAuth(null);
    setUser(null);
  }, []);

  const hasAnyRole = useCallback(
    (...roles: Role[]) => (user ? roles.includes(user.role) : false),
    [user]
  );

  return (
    <AuthContext.Provider value={{ user, isAuthenticated: Boolean(user), login, logout, hasAnyRole }}>
      {children}
    </AuthContext.Provider>
  );
}

export function useAuth(): AuthContextValue {
  const ctx = useContext(AuthContext);
  if (!ctx) {
    throw new Error('useAuth must be used inside AuthProvider');
  }
  return ctx;
}
