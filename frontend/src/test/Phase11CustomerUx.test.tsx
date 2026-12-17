import { fireEvent, render, screen, waitFor } from '@testing-library/react';
import { MemoryRouter } from 'react-router-dom';
import { beforeEach, describe, expect, it, vi } from 'vitest';
import { FoodImage } from '../components/FoodImage';
import { NotificationBell } from '../components/NotificationBell';
import { AuthProvider } from '../context/AuthContext';
import { PlatformConfigProvider } from '../context/PlatformConfigContext';
import { profileService } from '../services/profileService';
import { realtimeService } from '../services/realtimeService';
import type { UserProfileSummary } from '../types/auth';
import { clearStoredSession, saveStoredSession } from '../utils/sessionStorage';

vi.mock('../services/profileService', () => ({
  profileService: {
    getMyProfile: vi.fn(),
    updateMyProfile: vi.fn(),
    changePassword: vi.fn(),
  },
}));

vi.mock('../services/realtimeService', () => ({
  realtimeService: {
    getNotifications: vi.fn(),
    markNotificationRead: vi.fn(),
    markAllNotificationsRead: vi.fn(),
    deleteNotification: vi.fn(),
    clearAllNotifications: vi.fn(),
    getNotificationPreferences: vi.fn(),
    updateNotificationPreferences: vi.fn(),
  },
}));

const customerUser: UserProfileSummary = {
  id: 91,
  uuid: 'cust-p11-uuid',
  email: 'p11.cust@foodfly.in',
  phone: '+919840099999',
  status: 'ACTIVE',
  roles: ['CUSTOMER'],
  fullName: 'Customer UX',
  preferredLanguage: 'en',
  emailVerified: true,
  phoneVerified: true,
  createdAt: '2026-12-15T10:00:00Z',
};

const ok = <T,>(data: T) => ({
  success: true,
  message: 'ok',
  data,
  timestamp: '2026-12-15T10:00:00Z',
});

describe('Phase 11 Customer UX, Notification Dropdown & FoodImage', () => {
  beforeEach(() => {
    vi.clearAllMocks();
    clearStoredSession();
  });

  it('closes NotificationBell on outside click and Escape while staying open on inside click', async () => {
    saveStoredSession({
      accessToken: 'token-123',
      refreshToken: 'refresh-123',
      user: customerUser,
    });
    vi.mocked(profileService.getMyProfile).mockResolvedValue(ok(customerUser));
    vi.mocked(realtimeService.getNotifications).mockResolvedValue(
      ok({
        unreadCount: 1,
        totalCount: 1,
        hasMore: false,
        page: 0,
        size: 15,
        items: [
          {
            id: 501,
            eventType: 'ORDER_PLACED',
            title: 'Order Placed',
            message: 'Your order FF-101 was placed.',
            resourceType: 'ORDER',
            resourceId: '101',
            read: false,
            createdAt: '2026-12-15T09:59:00Z',
          },
        ],
      })
    );

    render(
      <PlatformConfigProvider>
        <AuthProvider>
          <MemoryRouter initialEntries={['/home']}>
            <div>
              <NotificationBell />
              <button type="button">Outside Element</button>
            </div>
          </MemoryRouter>
        </AuthProvider>
      </PlatformConfigProvider>
    );

    const bell = await screen.findByRole('button', { name: 'Notifications' });
    fireEvent.click(bell);

    await waitFor(() => {
      expect(screen.getByText(/Customer Notifications/i)).toBeInTheDocument();
    });

    // Clicking inside the panel keeps it open
    fireEvent.pointerDown(screen.getByRole('button', { name: 'Unread' }));
    expect(screen.getByText(/Customer Notifications/i)).toBeInTheDocument();

    // Clicking outside closes the panel
    fireEvent.pointerDown(screen.getByRole('button', { name: 'Outside Element' }));
    await waitFor(() => {
      expect(screen.queryByText(/Customer Notifications/i)).not.toBeInTheDocument();
    });

    // Reopen and press Escape to close
    fireEvent.click(bell);
    await waitFor(() => {
      expect(screen.getByText(/Customer Notifications/i)).toBeInTheDocument();
    });
    fireEvent.keyDown(document, { key: 'Escape' });
    await waitFor(() => {
      expect(screen.queryByText(/Customer Notifications/i)).not.toBeInTheDocument();
    });
  });

  it('renders FoodImage and falls back gracefully when image fails to load', () => {
    render(
      <PlatformConfigProvider>
        <FoodImage src="/api/v1/media/files/foods/idli-sambar-plate.jpg" alt="Idli Sambar Plate" />
      </PlatformConfigProvider>
    );

    const img = screen.getByRole('img', { name: 'Idli Sambar Plate' });
    expect(img.tagName).toBe('IMG');

    fireEvent.error(img);
    const fallback = screen.getByRole('img', { name: 'Idli Sambar Plate' });
    expect(fallback.tagName).toBe('DIV');
  });
});
