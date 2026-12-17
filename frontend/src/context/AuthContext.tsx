import {
  createContext,
  useCallback,
  useContext,
  useEffect,
  useState,
  type ReactNode,
} from 'react';
import { authService } from '../services/authService';
import { registerSessionExpiredHandler } from '../services/httpClient';
import { profileService } from '../services/profileService';
import type { RoleCode, UserProfileSummary } from '../types/auth';
import { Capacitor } from '@capacitor/core';
import {
  clearStoredSession,
  hydrateNativeSession,
  loadStoredSession,
  saveStoredSession,
} from '../utils/sessionStorage';

export function getDefaultRouteForRoles(roles: RoleCode[], status?: UserProfileSummary['status']): string {
  if (roles.includes('ADMIN')) return '/admin/dashboard';
  if (roles.includes('RESTAURANT_OWNER')) {
    return status === 'ACTIVE' ? '/restaurant/dashboard' : '/restaurant/profile';
  }
  if (roles.includes('DELIVERY_PARTNER')) {
    return status === 'ACTIVE' ? '/delivery/dashboard' : '/delivery/profile';
  }
  return '/home';
}

interface AuthContextValue {
  user: UserProfileSummary | null;
  isAuthenticated: boolean;
  isHydrating: boolean;
  login: (email: string, password: string) => Promise<UserProfileSummary>;
  logout: () => Promise<void>;
  refreshProfile: () => Promise<UserProfileSummary | null>;
  setUserSummary: (user: UserProfileSummary) => void;
}

const AuthContext = createContext<AuthContextValue | null>(null);

export function AuthProvider({ children }: { children: ReactNode }) {
  const [user, setUser] = useState<UserProfileSummary | null>(() => loadStoredSession()?.user ?? null);
  const [isHydrating, setIsHydrating] = useState<boolean>(
    () => Boolean(loadStoredSession()) || Capacitor.isNativePlatform()
  );

  const clearLocalSession = useCallback(() => {
    clearStoredSession();
    setUser(null);
  }, []);

  useEffect(() => {
    registerSessionExpiredHandler(clearLocalSession);
    return () => registerSessionExpiredHandler(null);
  }, [clearLocalSession]);

  const refreshProfile = useCallback(async (): Promise<UserProfileSummary | null> => {
    const session = loadStoredSession();
    if (!session) {
      setUser(null);
      return null;
    }
    try {
      const response = await profileService.getMyProfile();
      const updatedUser = response.data;
      const latestSession = loadStoredSession();
      if (latestSession) {
        saveStoredSession({ ...latestSession, user: updatedUser });
      }
      setUser(updatedUser);
      return updatedUser;
    } catch {
      clearLocalSession();
      return null;
    }
  }, [clearLocalSession]);

  useEffect(() => {
    let active = true;
    const initAuth = async () => {
      const session = loadStoredSession() ?? (await hydrateNativeSession());
      if (!active) return;
      if (!session) {
        setIsHydrating(false);
        return;
      }
      await refreshProfile();
      if (active) {
        setIsHydrating(false);
      }
    };
    void initAuth();
    return () => {
      active = false;
    };
  }, [refreshProfile]);

  const login = useCallback(async (email: string, password: string) => {
    const response = await authService.login({ email, password });
    const data = response.data;
    saveStoredSession({
      accessToken: data.accessToken,
      refreshToken: data.refreshToken,
      user: data.user,
    });
    setUser(data.user);
    return data.user;
  }, []);

  const logout = useCallback(async () => {
    const session = loadStoredSession();
    try {
      if (session?.accessToken) {
        await authService.logout(session.refreshToken);
      }
    } catch {
      // Clear client session even if token already expired
    } finally {
      clearLocalSession();
    }
  }, [clearLocalSession]);

  const setUserSummary = useCallback((nextUser: UserProfileSummary) => {
    setUser(nextUser);
    const session = loadStoredSession();
    if (session) {
      saveStoredSession({ ...session, user: nextUser });
    }
  }, []);

  return (
    <AuthContext.Provider
      value={{
        user,
        isAuthenticated: Boolean(user),
        isHydrating,
        login,
        logout,
        refreshProfile,
        setUserSummary,
      }}
    >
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
