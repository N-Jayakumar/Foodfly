import { act, render, waitFor } from '@testing-library/react';
import { MemoryRouter, Route, Routes, useLocation } from 'react-router-dom';
import { beforeEach, describe, expect, it, vi } from 'vitest';
import { CapacitorBridge } from '../components/CapacitorBridge';
import type { UserProfileSummary } from '../types/auth';
import {
  clearStoredSession,
  hydrateNativeSession,
  loadStoredSession,
  saveStoredSession,
} from '../utils/sessionStorage';

const { mockIsNative, mockPrefGet, mockPrefSet, mockPrefRemove, mockAddListener, mockMinimize } =
  vi.hoisted(() => ({
    mockIsNative: vi.fn(() => false),
    mockPrefGet: vi.fn(),
    mockPrefSet: vi.fn(() => Promise.resolve()),
    mockPrefRemove: vi.fn(() => Promise.resolve()),
    mockAddListener: vi.fn(),
    mockMinimize: vi.fn(() => Promise.resolve()),
  }));

vi.mock('@capacitor/core', () => ({
  Capacitor: {
    isNativePlatform: mockIsNative,
  },
}));

vi.mock('@capacitor/preferences', () => ({
  Preferences: {
    get: mockPrefGet,
    set: mockPrefSet,
    remove: mockPrefRemove,
  },
}));

vi.mock('@capacitor/app', () => ({
  App: {
    addListener: mockAddListener,
    minimizeApp: mockMinimize,
  },
}));

vi.mock('@capacitor/splash-screen', () => ({
  SplashScreen: {
    hide: vi.fn(() => Promise.resolve()),
  },
}));

vi.mock('@capacitor/status-bar', () => ({
  StatusBar: {
    setStyle: vi.fn(() => Promise.resolve()),
    setBackgroundColor: vi.fn(() => Promise.resolve()),
  },
  Style: { Dark: 'DARK', Light: 'LIGHT' },
}));

const sampleUser: UserProfileSummary = {
  id: 101,
  uuid: 'cust-cap-uuid',
  email: 'cap.cust@foodfly.in',
  phone: '+919840011223',
  status: 'ACTIVE',
  roles: ['CUSTOMER'],
  fullName: 'Capacitor Customer',
  preferredLanguage: 'en',
  emailVerified: true,
  phoneVerified: true,
  createdAt: '2026-12-16T10:00:00Z',
};

describe('Phase 12 Capacitor Android Integration', () => {
  beforeEach(() => {
    vi.clearAllMocks();
    mockIsNative.mockReturnValue(false);
    clearStoredSession();
  });

  it('preserves web sessionStorage when not running on native Capacitor', () => {
    saveStoredSession({
      accessToken: 'web-access',
      refreshToken: 'web-refresh',
      user: sampleUser,
    });
    expect(loadStoredSession()?.accessToken).toBe('web-access');
    expect(mockPrefSet).not.toHaveBeenCalled();

    clearStoredSession();
    expect(loadStoredSession()).toBeNull();
  });

  it('persists and hydrates auth session via Capacitor Preferences on native Android', async () => {
    mockIsNative.mockReturnValue(true);
    const payload = {
      accessToken: 'native-access',
      refreshToken: 'native-refresh',
      user: sampleUser,
    };

    saveStoredSession(payload);
    expect(mockPrefSet).toHaveBeenCalledWith({
      key: 'foodfly_auth_session',
      value: JSON.stringify(payload),
    });

    // Simulate app restart: sessionStorage cleared, Preferences returns saved JSON
    window.sessionStorage.clear();
    clearStoredSession();
    mockPrefGet.mockResolvedValue({ value: JSON.stringify(payload) });

    const hydrated = await hydrateNativeSession();
    expect(hydrated?.accessToken).toBe('native-access');
    expect(loadStoredSession()?.user.email).toBe('cap.cust@foodfly.in');
  });

  it('handles Android hardware back button navigation and root minimize', async () => {
    mockIsNative.mockReturnValue(true);
    let backCallback: ((ev: { canGoBack: boolean }) => void) | null = null;
    const removeSpy = vi.fn(() => Promise.resolve());
    mockAddListener.mockImplementation((_event: string, cb: (ev: { canGoBack: boolean }) => void) => {
      backCallback = cb;
      return Promise.resolve({ remove: removeSpy });
    });

    function LocationSpy() {
      const loc = useLocation();
      return <span data-testid="loc">{loc.pathname}</span>;
    }

    const { getByTestId, unmount } = render(
      <MemoryRouter initialEntries={['/home', '/restaurants']} initialIndex={1}>
        <CapacitorBridge />
        <Routes>
          <Route path="/home" element={<LocationSpy />} />
          <Route path="/restaurants" element={<LocationSpy />} />
        </Routes>
      </MemoryRouter>
    );

    await waitFor(() => expect(mockAddListener).toHaveBeenCalledWith('backButton', expect.any(Function)));
    expect(getByTestId('loc').textContent).toBe('/restaurants');

    // Non-root route navigates back in router history
    await act(async () => {
      (backCallback as ((ev: { canGoBack: boolean }) => void) | null)?.({ canGoBack: true });
    });
    await waitFor(() => expect(getByTestId('loc').textContent).toBe('/home'));
    await waitFor(() => expect(mockAddListener).toHaveBeenCalledTimes(2));

    // Root route minimizes app safely
    await act(async () => {
      (backCallback as ((ev: { canGoBack: boolean }) => void) | null)?.({ canGoBack: true });
    });
    expect(mockMinimize).toHaveBeenCalledTimes(1);

    unmount();
    await waitFor(() => expect(removeSpy).toHaveBeenCalled());
  });
});
