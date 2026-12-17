import { act, fireEvent, render, screen, waitFor } from '@testing-library/react';
import { MemoryRouter, Route, Routes, useNavigate } from 'react-router-dom';
import { beforeEach, describe, expect, it, vi } from 'vitest';
import { NotificationBell } from '../components/NotificationBell';
import { CustomerWishlistPage } from '../pages/CustomerWishlistPage';
import { realtimeService } from '../services/realtimeService';
import type { NotificationView } from '../types/phase9';
import type { WishlistItem } from '../types/restaurant';

const mockRefreshWishlist = vi.fn().mockResolvedValue(undefined);
const mockRemoveWishlistFood = vi.fn().mockResolvedValue({ error: null });
const mockAddToCart = vi.fn().mockResolvedValue(undefined);

let mockWishlistState: {
  wishlistItems: WishlistItem[];
  isWishlistLoading: boolean;
  wishlistError: string | null;
} = {
  wishlistItems: [],
  isWishlistLoading: false,
  wishlistError: null,
};

let realtimeEventHandler: ((evt: { eventType: string }) => void) | null = null;
let realtimePollHandler: (() => void) | null = null;

vi.mock('../context/CustomerContext', () => ({
  useCustomer: () => ({
    ...mockWishlistState,
    refreshWishlist: mockRefreshWishlist,
    removeWishlistFood: mockRemoveWishlistFood,
  }),
}));

vi.mock('../context/CartContext', () => ({
  useCart: () => ({
    addToCart: mockAddToCart,
  }),
}));

vi.mock('../context/AuthContext', () => ({
  useAuth: () => ({
    isAuthenticated: true,
    user: {
      id: 42,
      email: 'customer@foodfly.in',
      fullName: 'Test Customer',
      roles: ['CUSTOMER'],
    },
  }),
}));

vi.mock('../hooks/useRealtimeChannel', () => ({
  useRealtimeChannel: (
    _channel: string | null,
    onEvent: (evt: { eventType: string }) => void,
    onPoll?: () => void
  ) => {
    realtimeEventHandler = onEvent;
    realtimePollHandler = onPoll ?? null;
    return 'CONNECTED';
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

const sampleWishlistItem: WishlistItem = {
  id: 1,
  foodItemId: 501,
  restaurantId: 12,
  restaurantName: 'Chennai Spice House',
  restaurantLocality: 'Adyar',
  restaurantApproved: true,
  restaurantActive: true,
  restaurantOpen: true,
  categoryId: 1,
  categoryName: 'Biryani',
  prepTimeMinutes: 20,
  name: 'Chicken Dum Biryani',
  description: 'Aromatic basmati rice with tender spiced chicken.',
  price: 260,
  discountPrice: 220,
  effectivePrice: 220,
  dietaryType: 'NON_VEG',
  imageUrl: 'https://example.com/biryani.jpg',
  foodAvailable: true,
  orderable: true,
  trackInventory: false,
  availableStock: 10,
  customizationEnabled: false,
  createdAt: '2026-12-17T05:00:00Z',
};

const sampleNotifications: NotificationView[] = [
  {
    id: 901,
    eventType: 'ORDER_PREPARING',
    title: 'Order Preparing',
    message: 'Chennai Spice House is preparing your order.',
    resourceType: 'ORDER',
    resourceId: '777',
    read: false,
    createdAt: '2026-12-17T06:00:00Z',
  },
  {
    id: 902,
    eventType: 'LOYALTY_CREDITED',
    title: 'Points Earned',
    message: 'You earned 25 FoodFly points.',
    resourceType: 'LOYALTY',
    resourceId: '25',
    read: true,
    createdAt: '2026-12-17T05:00:00Z',
  },
];

function RouteSwitchHelper() {
  const navigate = useNavigate();
  return (
    <button type="button" onClick={() => navigate('/restaurants')}>
      Go Restaurants
    </button>
  );
}

describe('Wishlist + Notifications Phase', () => {
  beforeEach(() => {
    vi.clearAllMocks();
    realtimeEventHandler = null;
    realtimePollHandler = null;
    mockWishlistState = {
      wishlistItems: [],
      isWishlistLoading: false,
      wishlistError: null,
    };
  });

  it('renders wishlist food items, links to food detail page, removes item, and handles empty/error retry states', async () => {
    mockWishlistState = {
      wishlistItems: [sampleWishlistItem],
      isWishlistLoading: false,
      wishlistError: null,
    };

    const { rerender } = render(
      <MemoryRouter initialEntries={['/customer/wishlist']}>
        <Routes>
          <Route path="/customer/wishlist" element={<CustomerWishlistPage />} />
          <Route path="/restaurants/:restaurantId/foods/:foodId" element={<div>Food Detail Page</div>} />
        </Routes>
      </MemoryRouter>
    );

    expect(screen.getByText('Chicken Dum Biryani')).toBeInTheDocument();
    expect(screen.getByText(/Chennai Spice House/)).toBeInTheDocument();
    expect(screen.getByText(/₹220/)).toBeInTheDocument();

    const detailLinks = screen.getAllByRole('link', { name: /Chicken Dum Biryani|View Details/i });
    expect(detailLinks[0]).toHaveAttribute('href', '/restaurants/12/foods/501');

    fireEvent.click(screen.getByRole('button', { name: /Remove/i }));
    await waitFor(() => {
      expect(mockRemoveWishlistFood).toHaveBeenCalledWith(501);
    });

    // Empty state with Browse Foods action + error Retry
    mockWishlistState = {
      wishlistItems: [],
      isWishlistLoading: false,
      wishlistError: 'Network failure',
    };
    rerender(
      <MemoryRouter initialEntries={['/customer/wishlist']}>
        <Routes>
          <Route path="/customer/wishlist" element={<CustomerWishlistPage />} />
        </Routes>
      </MemoryRouter>
    );

    expect(screen.getByText('Network failure')).toBeInTheDocument();
    fireEvent.click(screen.getByRole('button', { name: 'Retry' }));
    expect(mockRefreshWishlist).toHaveBeenCalled();
    expect(screen.getByRole('link', { name: /Browse Foods/i })).toHaveAttribute(
      'href',
      '/restaurants?tab=foods'
    );
  });

  it('supports notification read/unread, Mark all read, navigation, outside-click, Escape, route change, and duplicate prevention', async () => {
    vi.mocked(realtimeService.getNotifications).mockResolvedValue({
      success: true,
      message: 'ok',
      timestamp: '2026-12-17T06:00:00Z',
      data: {
        unreadCount: 1,
        items: [sampleNotifications[0], sampleNotifications[0], sampleNotifications[1]],
        totalCount: 2,
        hasMore: false,
        page: 0,
        size: 15,
      },
    });
    vi.mocked(realtimeService.markNotificationRead).mockResolvedValue({
      success: true,
      message: 'ok',
      timestamp: '2026-12-17T06:01:00Z',
      data: { ...sampleNotifications[0], read: true },
    });
    vi.mocked(realtimeService.markAllNotificationsRead).mockResolvedValue({
      success: true,
      message: 'ok',
      timestamp: '2026-12-17T06:01:00Z',
      data: { updatedCount: 1 },
    });

    render(
      <MemoryRouter initialEntries={['/customer/wishlist']}>
        <div>
          <div data-testid="outside-area">Outside</div>
          <NotificationBell />
          <RouteSwitchHelper />
          <Routes>
            <Route path="/customer/wishlist" element={<div>Wishlist Route</div>} />
            <Route path="/customer/orders/:orderId" element={<div>Order Detail 777</div>} />
            <Route path="/restaurants" element={<div>Restaurants Route</div>} />
          </Routes>
        </div>
      </MemoryRouter>
    );

    await waitFor(() => {
      expect(realtimeService.getNotifications).toHaveBeenCalled();
    });

    // Trigger overlapping WebSocket + polling callbacks; duplicate ID 901 must appear once
    await act(async () => {
      realtimeEventHandler?.({ eventType: 'ORDER_PREPARING' });
      realtimePollHandler?.();
    });

    const bellBtn = screen.getByRole('button', { name: 'Notifications' });
    fireEvent.click(bellBtn);
    expect(screen.getByRole('dialog', { name: 'Notifications panel' })).toBeInTheDocument();

    expect(screen.getAllByText('Order Preparing')).toHaveLength(1);

    // Escape closes popup
    fireEvent.keyDown(document, { key: 'Escape' });
    expect(screen.queryByRole('dialog', { name: 'Notifications panel' })).not.toBeInTheDocument();

    // Reopen and click outside to close
    fireEvent.click(bellBtn);
    expect(screen.getByRole('dialog', { name: 'Notifications panel' })).toBeInTheDocument();
    fireEvent.pointerDown(screen.getByTestId('outside-area'));
    expect(screen.queryByRole('dialog', { name: 'Notifications panel' })).not.toBeInTheDocument();

    // Reopen and test Mark all read
    fireEvent.click(bellBtn);
    fireEvent.click(screen.getByRole('button', { name: /Mark all read/i }));
    await waitFor(() => {
      expect(realtimeService.markAllNotificationsRead).toHaveBeenCalledTimes(1);
    });

    // Test route-change closing
    fireEvent.click(screen.getByRole('button', { name: 'Go Restaurants' }));
    await waitFor(() => {
      expect(screen.getByText('Restaurants Route')).toBeInTheDocument();
      expect(screen.queryByRole('dialog', { name: 'Notifications panel' })).not.toBeInTheDocument();
    });

    // Reopen and click order notification -> marks read, closes popup, navigates to /customer/orders/777
    fireEvent.click(bellBtn);
    fireEvent.click(screen.getByText('Order Preparing'));
    await waitFor(() => {
      expect(realtimeService.markNotificationRead).toHaveBeenCalledWith(901);
      expect(screen.getByText('Order Detail 777')).toBeInTheDocument();
      expect(screen.queryByRole('dialog', { name: 'Notifications panel' })).not.toBeInTheDocument();
    });
  });

  it('shows notification error and Retry action when loading inbox fails', async () => {
    vi.mocked(realtimeService.getNotifications).mockRejectedValueOnce(new Error('Network down'));

    render(
      <MemoryRouter>
        <NotificationBell />
      </MemoryRouter>
    );

    fireEvent.click(screen.getByRole('button', { name: 'Notifications' }));

    await waitFor(() => {
      expect(screen.getByText('Unable to load notifications.')).toBeInTheDocument();
    });

    vi.mocked(realtimeService.getNotifications).mockResolvedValueOnce({
      success: true,
      message: 'ok',
      timestamp: '2026-12-17T06:02:00Z',
      data: { unreadCount: 0, items: [], totalCount: 0, hasMore: false, page: 0, size: 15 },
    });

    fireEvent.click(screen.getByRole('button', { name: 'Retry' }));
    await waitFor(() => {
      expect(screen.getByText('No notifications yet.')).toBeInTheDocument();
    });
  });
});
