import { Capacitor } from '@capacitor/core';
import { Preferences } from '@capacitor/preferences';
import type { AuthTokenResponse } from '../types/auth';

const SESSION_STORAGE_KEY = 'foodfly_auth_session';

export interface StoredSession {
  accessToken: string;
  refreshToken: string;
  user: AuthTokenResponse['user'];
}

let nativeSessionCache: StoredSession | null = null;

function isValidSession(parsed: unknown): parsed is StoredSession {
  if (!parsed || typeof parsed !== 'object') return false;
  const candidate = parsed as Partial<StoredSession>;
  return Boolean(candidate.accessToken && candidate.refreshToken && candidate.user);
}

export function loadStoredSession(): StoredSession | null {
  try {
    if (Capacitor.isNativePlatform()) {
      if (nativeSessionCache) {
        return nativeSessionCache;
      }
      const rawNative = window.sessionStorage.getItem(SESSION_STORAGE_KEY);
      if (rawNative) {
        const parsed = JSON.parse(rawNative) as unknown;
        if (isValidSession(parsed)) {
          nativeSessionCache = parsed;
          return parsed;
        }
      }
      return null;
    }

    // Web: clean up legacy localStorage session so tab-close always requires fresh login
    if (typeof localStorage !== 'undefined') {
      localStorage.removeItem(SESSION_STORAGE_KEY);
    }
    const raw = window.sessionStorage.getItem(SESSION_STORAGE_KEY);
    if (!raw) {
      return null;
    }
    const parsed = JSON.parse(raw) as unknown;
    return isValidSession(parsed) ? parsed : null;
  } catch {
    return null;
  }
}

export async function hydrateNativeSession(): Promise<StoredSession | null> {
  if (!Capacitor.isNativePlatform()) {
    return loadStoredSession();
  }
  if (nativeSessionCache) {
    return nativeSessionCache;
  }
  try {
    const { value } = await Preferences.get({ key: SESSION_STORAGE_KEY });
    if (!value) return null;
    const parsed = JSON.parse(value) as unknown;
    if (isValidSession(parsed)) {
      nativeSessionCache = parsed;
      window.sessionStorage.setItem(SESSION_STORAGE_KEY, value);
      return parsed;
    }
    await Preferences.remove({ key: SESSION_STORAGE_KEY });
    return null;
  } catch {
    return null;
  }
}

export function saveStoredSession(session: StoredSession): void {
  const serialized = JSON.stringify(session);
  window.sessionStorage.setItem(SESSION_STORAGE_KEY, serialized);
  if (Capacitor.isNativePlatform()) {
    nativeSessionCache = session;
    void Preferences.set({ key: SESSION_STORAGE_KEY, value: serialized }).catch(() => {
      // Ignore native storage errors without breaking in-memory session
    });
  }
}

export function clearStoredSession(): void {
  nativeSessionCache = null;
  window.sessionStorage.removeItem(SESSION_STORAGE_KEY);
  try {
    localStorage.removeItem(SESSION_STORAGE_KEY);
  } catch {
    // ignore
  }
  if (Capacitor.isNativePlatform()) {
    void Preferences.remove({ key: SESSION_STORAGE_KEY }).catch(() => {
      // ignore
    });
  }
}
