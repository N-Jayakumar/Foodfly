import { fireEvent, render, screen, waitFor } from '@testing-library/react';
import { beforeEach, describe, expect, it, vi } from 'vitest';
import App from '../App';
import { orderService } from '../services/orderService';
import { profileService } from '../services/profileService';
import { realtimeService } from '../services/realtimeService';
import type { UserProfileSummary } from '../types/auth';
import type { OrderDetailView } from '../types/phase5';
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

vi.mock('../services/orderService', () => ({
  orderService: {
    listOrders: vi.fn(),
    getOrderDetail: vi.fn(),
  },
}));

vi.mock('../services/realtimeService', () => ({
  realtimeService: {
    getNotifications: vi.fn(),
    markNotificationRead: vi.fn(),
    markAllNotificationsRead: vi.fn(),
    updatePartnerGps: vi.fn(),
    getCustomerOrderTracking: vi.fn(),
    smartAssignOrder: vi.fn(),
    listScheduledOrders: vi.fn(),
    createScheduledOrder: vi.fn(),
    cancelScheduledOrder: vi.fn(),
  },
}));

const customerUser: UserProfileSummary = {
  id: 41,
  uuid: 'cust-p9-uuid',
  email: 'priya.p9@foodfly.in',
  phone: '+919840012345',
  status: 'ACTIVE',
  roles: ['CUSTOMER'],
  fullName: 'Priya P9',
  preferredLanguage: 'en',
  emailVerified: true,
  phoneVerified: true,
  createdAt: '2026-12-09T08:00:00Z',
};

const ok = <T,>(data: T) => ({
  success: true,
  message: 'ok',
  data,
  timestamp: '2026-12-09T10:00:00Z',
});

const sampleOrder: OrderDetailView = {
  id: 777,
  orderNumber: 'FF-P9-777',
  orderStatus: 'OUT_FOR_DELIVERY',
  paymentStatus: 'CAPTURED',
  restaurantId: 14,
  restaurantName: 'Chennai Spice House',
  restaurantLocality: 'Adyar',
  deliveryRecipientName: 'Priya P9',
  deliveryPhone: '+919840012345',
  deliveryAddressLine: '15 Khader Nawaz Khan Rd, Nungambakkam, Chennai',
  itemSubtotalAmount: 250,
  itemDiscountAmount: 0,
  couponDiscountAmount: 0,
  deliveryFeeAmount: 30,
  packagingFeeAmount: 10,
  taxAmount: 12.5,
  taxBreakdown: [],
  totalAmount: 302.5,
  createdAt: '2026-12-09T09:50:00Z',
  items: [
    {
      id: 1,
      foodItemId: 5,
      foodName: 'Chicken Dum Biryani',
      dietaryType: 'NON_VEG',
      quantity: 1,
      unitBasePrice: 250,
      unitCustomizationPrice: 0,
      unitFinalPrice: 250,
      lineTotal: 250,
      customizations: [],
    },
  ],
};

describe('Phase 9 Real-Time Integration Flows', () => {
  beforeEach(() => {
    clearStoredSession();
    vi.clearAllMocks();
    saveStoredSession({
      accessToken: 'p9-cust-token',
      refreshToken: 'p9-cust-refresh',
      user: customerUser,
    });
    vi.mocked(profileService.getMyProfile).mockResolvedValue(ok(customerUser));
  });

  it('renders live GPS tracking on customer order detail and notification bell inbox', async () => {
    vi.mocked(orderService.getOrderDetail).mockResolvedValue(ok(sampleOrder));
    vi.mocked(realtimeService.getCustomerOrderTracking).mockResolvedValue(
      ok({
        orderId: 777,
        orderNumber: 'FF-P9-777',
        trackingState: 'LIVE',
        partnerAssigned: true,
        partnerName: 'Arjun Kumar',
        latitude: 13.0604,
        longitude: 80.2496,
        accuracyMeters: 10,
        recordedAt: '2026-12-09T10:00:00Z',
        ageSeconds: 4,
      })
    );
    vi.mocked(realtimeService.getNotifications).mockResolvedValue(
      ok({
        unreadCount: 1,
        items: [
          {
            id: 901,
            eventType: 'ORDER_PICKED_UP',
            title: 'Order Out for Delivery',
            message: 'Your order FF-P9-777 is on the way!',
            read: false,
            createdAt: '2026-12-09T09:59:00Z',
          },
        ],
      })
    );
    vi.mocked(realtimeService.markAllNotificationsRead).mockResolvedValue(ok({ updatedCount: 1 }));

    window.history.pushState({}, '', '/customer/orders/777');
    render(<App />);

    expect(await screen.findByText('Live Delivery Tracking')).toBeInTheDocument();
    expect(await screen.findByText('Arjun Kumar')).toBeInTheDocument();
    expect(screen.getByText(/13\.06040, 80\.24960/)).toBeInTheDocument();

    const bellBtn = screen.getByRole('button', { name: 'Notifications' });
    fireEvent.click(bellBtn);
    expect(await screen.findByText('Order Out for Delivery')).toBeInTheDocument();

    fireEvent.click(screen.getByRole('button', { name: 'Mark all read' }));
    await waitFor(() => {
      expect(realtimeService.markAllNotificationsRead).toHaveBeenCalled();
    });
  });
});
