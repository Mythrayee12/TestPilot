import React, { createContext, useContext, useEffect, useState } from 'react';
import { api, tokenStore } from '../api/client';
import type { RoleName, UserResponse } from '../api/types';

interface AuthContextValue {
  user: UserResponse | null;
  loading: boolean;
  isAdmin: boolean;
  login: (identifier: string, password: string) => Promise<void>;
  verifyLoginOtp: (identifier: string, password: string, code: string) => Promise<void>;
  register: (payload: {
    email: string;
    username: string;
    password: string;
    fullName: string;
    role?: RoleName;
  }) => Promise<{ verificationRequired: boolean }>;
  logout: () => Promise<void>;
  refreshUser: () => Promise<void>;
}

const AuthContext = createContext<AuthContextValue | null>(null);

export const AuthProvider: React.FC<{ children: React.ReactNode }> = ({ children }) => {
  const [user, setUser] = useState<UserResponse | null>(null);
  const [loading, setLoading] = useState(true);

  useEffect(() => {
    const token = tokenStore.getAccess();
    if (!token) {
      setLoading(false);
      return;
    }
    api.auth
      .me()
      .then(setUser)
      .catch(() => {
        tokenStore.clear();
        setUser(null);
      })
      .finally(() => setLoading(false));
  }, []);

  const login = async (identifier: string, password: string) => {
    const res = await api.auth.login(identifier, password);
    if (!res.accessToken || !res.refreshToken) {
      throw new Error('Unable to complete sign in');
    }
    tokenStore.setTokens(res.accessToken, res.refreshToken);
    setUser(res.user);
  };

  const verifyLoginOtp = async (identifier: string, password: string, code: string) => {
    const res = await api.auth.verifyLoginOtp(identifier, password, code);
    if (!res.accessToken || !res.refreshToken) {
      throw new Error('Unable to complete verification');
    }
    tokenStore.setTokens(res.accessToken, res.refreshToken);
    setUser(res.user);
  };

  const register = async (payload: {
    email: string;
    username: string;
    password: string;
    fullName: string;
    role?: RoleName;
  }) => {
    const res = await api.auth.register(payload);
    if (res.verificationRequired || !res.accessToken || !res.refreshToken) {
      return { verificationRequired: true };
    }
    tokenStore.setTokens(res.accessToken, res.refreshToken);
    setUser(res.user);
    return { verificationRequired: false };
  };

  const logout = async () => {
    const refresh = tokenStore.getRefresh();
    if (refresh) {
      try {
        await api.auth.logout(refresh);
      } catch {
        // Ignore network errors during logout.
      }
    }
    tokenStore.clear();
    setUser(null);
  };

  const refreshUser = async () => {
    try {
      setUser(await api.auth.me());
    } catch {
      // Ignore transient errors.
    }
  };

  return (
    <AuthContext.Provider
      value={{
        user,
        loading,
        isAdmin: Boolean(user?.roles.includes('ADMIN')),
        login,
        verifyLoginOtp,
        register,
        logout,
        refreshUser,
      }}
    >
      {children}
    </AuthContext.Provider>
  );
};

export function useAuth(): AuthContextValue {
  const ctx = useContext(AuthContext);
  if (!ctx) throw new Error('useAuth must be used inside AuthProvider');
  return ctx;
}
