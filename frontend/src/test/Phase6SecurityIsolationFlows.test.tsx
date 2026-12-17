import { fireEvent, render, screen, waitFor } from '@testing-library/react';
import { beforeEach, describe, expect, it, vi } from 'vitest';
import App from '../App';
import { realtimeService } from '../services/realtimeService';
import { profileService } from '../services/profileService';
import { clearStoredSession, saveStoredSession } from '../utils/sessionStorage';

vi.mock('../services/profileService', () => ({
  profileService: {
    getMyProfile: vi.fn(),
    updateMyProfile: vi.fn(),
    changePassword: vi.fn(),
    checkRestaurantOperationalGate: vi.fn(),
    checkDeliveryAssignmentGate: vi.fn(),
  },
}));

vi.mock('../services/realtimeService', () => ({
  realtimeService: {
    getNotifications: vi.fn(),
    markNotificationRead: vi.fn(),
    markAllNotificationsRead: vi.fn(),
    getCustomerOrderTracking: vi.fn(),
  },
}));

describe('Phase 6 Security, Role UI & Notification Isolation', () => {
  beforeEach(() => {
    vi.clearAllMocks();
    clearStoredSession();
    window.history.pushState({}, '', '/login');
  });

  it('clears Customer notifications and navigation when switching to Restaurant Owner', async () => {
    const customerUser = {
      id: 101,
      uuid: 'cust-101',
      email: 'cust@foodfly.in',
      phone: '+919800000001',
      fullName: 'Customer One',
      preferredLanguage: 'en',
      emailVerified: true,
      phoneVerified: true,
      status: 'ACTIVE' as const,
      roles: ['CUSTOMER' as const],
      createdAt: new Date().toISOString(),
      updatedAt: new Date().toISOString(),
    };
    saveStoredSession({
      accessToken: 'tok-cust',
      refreshToken: 'ref-cust',
      user: customerUser,
    });
    vi.mocked(profileService.getMyProfile).mockResolvedValue({
      success: true,
      message: 'ok',
      data: customerUser,
      timestamp: new Date().toISOString(),
    });
    vi.mocked(realtimeService.getNotifications).mockResolvedValue({
      success: true,
      message: 'ok',
      data: {
        unreadCount: 1,
        items: [
          {
            id: 1,
            eventType: 'ORDER_PLACED',
            title: 'Customer Private Order',
            message: 'Your biryani is confirmed',
            resourceType: 'ORDER',
            resourceId: '1',
            read: false,
            createdAt: new Date().toISOString(),
          },
        ],
      },
      timestamp: new Date().toISOString(),
    });

    window.history.pushState({}, '', '/customer/profile');
    const { unmount } = render(<App />);

    // Customer sees Cart & Wishlist & Customer notification bell
    expect((await screen.findAllByText('My Orders')).length).toBeGreaterThan(0);
    fireEvent.click(screen.getByRole('button', { name: 'Notifications' }));
    expect(await screen.findByText('Customer Private Order')).toBeInTheDocument();
    expect(screen.getByText(/Customer Notifications \(1 unread\)/i)).toBeInTheDocument();

    unmount();

    // Switch session to Restaurant Owner
    const ownerUser = {
      id: 202,
      uuid: 'owner-202',
      email: 'owner@foodfly.in',
      phone: '+919800000002',
      fullName: 'Owner One',
      preferredLanguage: 'en',
      emailVerified: true,
      phoneVerified: true,
      status: 'ACTIVE' as const,
      roles: ['RESTAURANT_OWNER' as const],
      createdAt: new Date().toISOString(),
      updatedAt: new Date().toISOString(),
    };
    saveStoredSession({
      accessToken: 'tok-owner',
      refreshToken: 'ref-owner',
      user: ownerUser,
    });
    vi.mocked(profileService.getMyProfile).mockResolvedValue({
      success: true,
      message: 'ok',
      data: ownerUser,
      timestamp: new Date().toISOString(),
    });
    vi.mocked(profileService.checkRestaurantOperationalGate).mockResolvedValue({
      success: true,
      message: 'ok',
      data: { allowed: true, reason: 'Active' } as never,
      timestamp: new Date().toISOString(),
    });
    vi.mocked(realtimeService.getNotifications).mockResolvedValue({
      success: true,
      message: 'ok',
      data: {
        unreadCount: 1,
        items: [
          {
            id: 2,
            eventType: 'NEW_ORDER',
            title: 'Owner Kitchen Ticket',
            message: 'New incoming order',
            resourceType: 'ORDER',
            resourceId: '55',
            read: false,
            createdAt: new Date().toISOString(),
          },
        ],
      },
      timestamp: new Date().toISOString(),
    });

    window.history.pushState({}, '', '/restaurant/profile');
    render(<App />);

    await waitFor(() => {
      expect(screen.getByText('Menu Management')).toBeInTheDocument();
    });
    expect(screen.queryByText('Wishlist')).not.toBeInTheDocument();

    fireEvent.click(screen.getByRole('button', { name: 'Notifications' }));
    expect(await screen.findByText('Owner Kitchen Ticket')).toBeInTheDocument();
    expect(screen.queryByText('Customer Private Order')).not.toBeInTheDocument();
    expect(screen.getByText(/Owner Notifications \(1 unread\)/i)).toBeInTheDocument();
  });
});
