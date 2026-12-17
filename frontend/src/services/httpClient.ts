import { Capacitor } from '@capacitor/core';
import axios, { type AxiosError, type InternalAxiosRequestConfig } from 'axios';
import type { ApiResponse } from '../types/api';
import type { AuthTokenResponse } from '../types/auth';
import {
  clearStoredSession,
  loadStoredSession,
  saveStoredSession,
} from '../utils/sessionStorage';

function resolveApiBaseUrl(): string {
  const configured = import.meta.env.VITE_API_BASE_URL?.trim();
  if (configured) {
    if (
      Capacitor.isNativePlatform() &&
      import.meta.env.PROD &&
      /^https?:\/\/(localhost|127\.0\.0\.1)(:|\/|$)/i.test(configured)
    ) {
      console.error(
        '[FoodFly Android] Release build must configure a non-localhost HTTPS VITE_API_BASE_URL.'
      );
    }
    return configured;
  }
  if (Capacitor.isNativePlatform()) {
    if (import.meta.env.PROD) {
      console.error(
        '[FoodFly Android] VITE_API_BASE_URL is not set; falling back to emulator dev URL.'
      );
    }
    return 'http://10.0.2.2:8080/api/v1';
  }
  return 'http://localhost:8080/api/v1';
}

export const API_BASE_URL = resolveApiBaseUrl();

export const httpClient = axios.create({
  baseURL: API_BASE_URL,
  timeout: 10000,
  headers: {
    Accept: 'application/json',
    'Content-Type': 'application/json',
  },
});

type RetryableRequestConfig = InternalAxiosRequestConfig & { _retry?: boolean };

let refreshPromise: Promise<string | null> | null = null;
let sessionExpiredHandler: (() => void) | null = null;

export function registerSessionExpiredHandler(handler: (() => void) | null): void {
  sessionExpiredHandler = handler;
}

httpClient.interceptors.request.use((config) => {
  const session = loadStoredSession();
  if (session?.accessToken && !config.headers.Authorization) {
    config.headers.Authorization = `Bearer ${session.accessToken}`;
  }
  return config;
});

async function attemptTokenRefresh(): Promise<string | null> {
  const session = loadStoredSession();
  if (!session?.refreshToken) {
    return null;
  }

  try {
    const response = await axios.post<ApiResponse<AuthTokenResponse>>(
      `${API_BASE_URL}/auth/refresh`,
      { refreshToken: session.refreshToken },
      { headers: { 'Content-Type': 'application/json' }, timeout: 8000 }
    );
    const next = response.data?.data;
    if (next?.accessToken && next?.refreshToken && next?.user) {
      saveStoredSession({
        accessToken: next.accessToken,
        refreshToken: next.refreshToken,
        user: next.user,
      });
      return next.accessToken;
    }
    return null;
  } catch {
    return null;
  }
}

httpClient.interceptors.response.use(
  (response) => response,
  async (error: AxiosError) => {
    const originalRequest = error.config as RetryableRequestConfig | undefined;
    const url = originalRequest?.url || '';
    const isAuthPublicCall =
      url.includes('/auth/login') ||
      url.includes('/auth/refresh') ||
      url.includes('/auth/register/') ||
      url.includes('/auth/forgot-password') ||
      url.includes('/auth/reset-password');

    if (
      error.response?.status === 401 &&
      originalRequest &&
      !originalRequest._retry &&
      !isAuthPublicCall
    ) {
      originalRequest._retry = true;
      if (!refreshPromise) {
        refreshPromise = attemptTokenRefresh().finally(() => {
          refreshPromise = null;
        });
      }
      const nextAccessToken = await refreshPromise;
      if (nextAccessToken) {
        originalRequest.headers.Authorization = `Bearer ${nextAccessToken}`;
        return httpClient(originalRequest);
      }

      clearStoredSession();
      sessionExpiredHandler?.();
    }

    return Promise.reject(error);
  }
);
