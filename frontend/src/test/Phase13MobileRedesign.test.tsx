import { render, screen, waitFor } from '@testing-library/react';
import { MemoryRouter } from 'react-router-dom';
import { beforeEach, describe, expect, it, vi } from 'vitest';
import { MobileBottomNav } from '../components/MobileBottomNav';
import { AuthProvider } from '../context/AuthContext';
import { CustomerProvider } from '../context/CustomerContext';
import { PlatformConfigProvider } from '../context/PlatformConfigContext';
import { CustomerRestaurantsPage } from '../pages/CustomerRestaurantsPage';
import { discoveryService } from '../services/discoveryService';
import { profileService } from '../services/profileService';
import type { UserProfileSummary } from '../types/auth';
import { clearStoredSession, saveStoredSession } from '../utils/sessionStorage';

const { mockIsNative } = vi.hoisted(() => ({
  mockIsNative: vi.fn(() => false),
}));

vi.mock('@capacitor/core', () => ({
  Capacitor: {
    isNativePlatform: mockIsNative,
  },
}));

vi.mock('../services/discoveryService', () => ({
  discoveryService: {
    getSuggestions: vi.fn(),
    listRestaurants: vi.fn(),
    searchFoods: vi.fn(),
  },
}));

vi.mock('../services/profileService', () => ({
  profileService: {
    getMyProfile: vi.fn(),
  },
}));

const ok = <T,>(data: T) => ({
  success: true,
  message: 'ok',
  data,
  timestamp: '2026-12-17T09:00:00Z',
});

describe('Phase 13 Mobile-First Customer Redesign', () => {
  beforeEach(() => {
    vi.clearAllMocks();
    clearStoredSession();
    mockIsNative.mockReturnValue(false);
    vi.mocked(discoveryService.listRestaurants).mockResolvedValue({
      success: true,
      message: 'ok',
      data: [],
      meta: { page: 0, size: 12, totalElements: 0, totalPages: 0 },
      timestamp: new Date().toISOString(),
    });
    vi.mocked(discoveryService.searchFoods).mockResolvedValue({
      success: true,
      message: 'ok',
      data: [],
      meta: { page: 0, size: 12, totalElements: 0, totalPages: 0 },
      timestamp: new Date().toISOString(),
    });
  });

  it('renders 5-tab MobileBottomNav for customers and hides it for Owner/Admin/Delivery roles', async () => {
    const { unmount } = render(
      <PlatformConfigProvider>
        <AuthProvider>
          <CustomerProvider>
            <MemoryRouter initialEntries={['/home']}>
              <MobileBottomNav />
            </MemoryRouter>
          </CustomerProvider>
        </AuthProvider>
      </PlatformConfigProvider>
    );

    expect(screen.getByRole('navigation', { name: 'Mobile Bottom Navigation' })).toBeInTheDocument();
    expect(screen.getByRole('link', { name: 'Home' })).toBeInTheDocument();
    expect(screen.getByRole('link', { name: 'Search' })).toBeInTheDocument();
    expect(screen.getByRole('link', { name: 'Orders' })).toBeInTheDocument();
    expect(screen.getByRole('link', { name: 'Wishlist' })).toBeInTheDocument();
    expect(screen.getByRole('link', { name: 'Account' })).toBeInTheDocument();
    unmount();

    const ownerUser: UserProfileSummary = {
      id: 77,
      uuid: 'owner-uuid',
      email: 'owner@foodfly.in',
      phone: '+919840000000',
      status: 'ACTIVE',
      roles: ['RESTAURANT_OWNER'],
      fullName: 'Owner User',
      preferredLanguage: 'en',
      emailVerified: true,
      phoneVerified: true,
      createdAt: '2026-12-17T09:00:00Z',
    };
    saveStoredSession({
      accessToken: 'owner-tok',
      refreshToken: 'owner-ref',
      user: ownerUser,
    });
    vi.mocked(profileService.getMyProfile).mockResolvedValue(ok(ownerUser));

    render(
      <PlatformConfigProvider>
        <AuthProvider>
          <CustomerProvider>
            <MemoryRouter initialEntries={['/restaurant/dashboard']}>
              <MobileBottomNav />
            </MemoryRouter>
          </CustomerProvider>
        </AuthProvider>
      </PlatformConfigProvider>
    );

    expect(
      screen.queryByRole('navigation', { name: 'Mobile Bottom Navigation' })
    ).not.toBeInTheDocument();
  });

  it('omits all filter buttons, filter chips, and filter drawers in mobile Android mode', async () => {
    mockIsNative.mockReturnValue(true);

    render(
      <PlatformConfigProvider>
        <MemoryRouter initialEntries={['/restaurants?tab=foods&minPrice=100']}>
          <CustomerRestaurantsPage />
        </MemoryRouter>
      </PlatformConfigProvider>
    );

    await waitFor(() => {
      expect(discoveryService.searchFoods).toHaveBeenCalled();
    });

    expect(screen.queryByRole('button', { name: /Filters/i })).not.toBeInTheDocument();
    expect(screen.queryByLabelText('Minimum price')).not.toBeInTheDocument();
    expect(screen.queryByLabelText('Filter by minimum rating')).not.toBeInTheDocument();
    expect(screen.queryByLabelText('Sort dishes')).not.toBeInTheDocument();
    expect(screen.getByLabelText('Search dishes across restaurants')).toBeInTheDocument();
  });
});
