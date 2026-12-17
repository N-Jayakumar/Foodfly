import { act, fireEvent, render, renderHook, screen, waitFor } from '@testing-library/react';
import { MemoryRouter, Route, Routes } from 'react-router-dom';
import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest';
import { OrderStatusTimeline, buildOrderTimelineSteps, isActiveOrderStatus } from '../components/OrderStatusTimeline';
import { useRealtimeChannel } from '../hooks/useRealtimeChannel';
import { CustomerOrderDetailPage } from '../pages/CustomerOrderDetailPage';
import { CustomerOrdersPage } from '../pages/CustomerOrdersPage';
import { orderService } from '../services/orderService';
import { phase10Service } from '../services/phase10Service';
import { realtimeService } from '../services/realtimeService';
import type { OrderDetailView, OrderSummaryView } from '../types/phase5';
import type { OrderTrackingLocationView } from '../types/phase9';

const mockRefreshCart = vi.fn().mockResolvedValue(undefined);
const mockNavigate = vi.fn();

vi.mock('react-router-dom', async () => {
  const actual = await vi.importActual<typeof import('react-router-dom')>('react-router-dom');
  return {
    ...actual,
    useNavigate: () => mockNavigate,
  };
});

vi.mock('../context/CartContext', () => ({
  useCart: () => ({
    cart: null,
    loading: false,
    refreshCart: mockRefreshCart,
    updateCartItem: vi.fn(),
    removeCartItem: vi.fn(),
    clearCart: vi.fn(),
    applyCoupon: vi.fn(),
    removeCoupon: vi.fn(),
  }),
}));

vi.mock('../services/orderService', () => ({
  orderService: {
    listMyOrders: vi.fn(),
    getOrderDetail: vi.fn(),
    reorder: vi.fn(),
    cancelOrder: vi.fn(),
  },
}));

vi.mock('../services/realtimeService', () => ({
  realtimeService: {
    getCustomerOrderTracking: vi.fn(),
  },
}));

vi.mock('../services/phase10Service', () => ({
  phase10Service: {
    getOrderReview: vi.fn(),
  },
}));

vi.mock('../utils/sessionStorage', () => ({
  loadStoredSession: () => ({
    accessToken: 'test-token',
    refreshToken: 'refresh-token',
    user: { id: 1, email: 'customer@foodfly.in', fullName: 'Test Customer', role: 'CUSTOMER' },
  }),
}));

const sampleOrders: OrderSummaryView[] = [
  {
    id: 101,
    orderNumber: 'FF-2026-101',
    restaurantId: 1,
    restaurantName: 'Chennai Spice House',
    restaurantLocality: 'Adyar',
    restaurantLogoUrl: 'https://example.com/spice.png',
    orderStatus: 'PREPARING',
    paymentStatus: 'PENDING',
    paymentMethod: 'COD',
    totalAmount: 320,
    itemCount: 2,
    createdAt: '2026-12-17T05:00:00Z',
    items: [
      {
        foodItemId: 10,
        foodName: 'Chicken Dum Biryani',
        imageUrl: 'https://example.com/biryani.jpg',
        quantity: 2,
      },
    ],
  },
  {
    id: 102,
    orderNumber: 'FF-2026-102',
    restaurantId: 2,
    restaurantName: 'Madras Tiffin Corner',
    restaurantLocality: 'T. Nagar',
    restaurantLogoUrl: null,
    orderStatus: 'DELIVERED',
    paymentStatus: 'PAID',
    paymentMethod: 'COD',
    totalAmount: 140,
    itemCount: 1,
    createdAt: '2026-12-16T08:00:00Z',
    items: [
      {
        foodItemId: 20,
        foodName: 'Ghee Roast Dosa',
        imageUrl: 'https://example.com/dosa.jpg',
        quantity: 1,
      },
    ],
  },
];

const sampleOrderDetail: OrderDetailView = {
  id: 101,
  orderNumber: 'FF-2026-101',
  restaurantId: 1,
  restaurantName: 'Chennai Spice House',
  restaurantLocality: 'Adyar',
  restaurantLogoUrl: 'https://example.com/spice.png',
  deliveryRecipientName: 'Rahul',
  deliveryPhone: '+919876543210',
  deliveryAddressLine: 'Flat 4B, Adyar, Chennai - 600020',
  itemSubtotalAmount: 280,
  itemDiscountAmount: 0,
  couponCode: null,
  couponDiscountAmount: 0,
  deliveryFeeAmount: 25,
  packagingFeeAmount: 15,
  taxAmount: 14,
  taxBreakdown: [
    { label: 'CGST', ratePercent: 2.5, amount: 7 },
    { label: 'SGST', ratePercent: 2.5, amount: 7 },
  ],
  totalAmount: 334,
  orderStatus: 'OUT_FOR_DELIVERY',
  paymentStatus: 'PENDING',
  paymentMethod: 'COD',
  confirmedAt: '2026-12-17T05:01:00Z',
  acceptedAt: '2026-12-17T05:02:00Z',
  preparingAt: '2026-12-17T05:05:00Z',
  readyAt: '2026-12-17T05:15:00Z',
  pickedUpAt: '2026-12-17T05:18:00Z',
  createdAt: '2026-12-17T05:00:00Z',
  cancellable: false,
  items: [
    {
      id: 1,
      foodItemId: 10,
      foodName: 'Chicken Dum Biryani',
      imageUrl: 'https://example.com/biryani.jpg',
      dietaryType: 'NON_VEG',
      unitBasePrice: 240,
      unitCustomizationPrice: 40,
      unitFinalPrice: 280,
      quantity: 1,
      lineTotal: 280,
      customizations: [
        { optionId: 5, groupName: 'Add-on', optionName: 'Extra Raita', additionalPrice: 40 },
      ],
    },
  ],
};

const sampleTracking: OrderTrackingLocationView = {
  orderId: 101,
  orderNumber: 'FF-2026-101',
  trackingState: 'LIVE',
  partnerAssigned: true,
  partnerName: 'Karthik Rider',
  latitude: 13.00675,
  longitude: 80.25612,
  accuracyMeters: 12,
  recordedAt: '2026-12-17T05:20:00Z',
  ageSeconds: 8,
};

describe('My Orders & Order Tracking Enhancement', () => {
  beforeEach(() => {
    vi.clearAllMocks();
  });

  afterEach(() => {
    vi.useRealTimers();
    vi.unstubAllGlobals();
  });

  it('separates active and past orders, displays item previews, Track Order on active, and handles reorder', async () => {
    vi.mocked(orderService.listMyOrders).mockResolvedValueOnce({
      success: true,
      message: 'ok',
      data: sampleOrders,
      timestamp: '2026-12-17T05:00:00Z',
    });
    vi.mocked(orderService.reorder).mockResolvedValueOnce({
      success: true,
      message: 'Added to cart',
      timestamp: '2026-12-17T05:00:00Z',
      data: {
        cart: {
          cartId: 1,
          items: [],
          totalItemsCount: 2,
          originalItemsTotal: 320,
          itemDiscountTotal: 0,
          subtotalAmount: 320,
          hasUnavailableItems: false,
        },
        addedItems: [],
        unavailableItems: [],
        summaryMessage: 'Items added to cart',
      },
    });

    render(
      <MemoryRouter>
        <CustomerOrdersPage />
      </MemoryRouter>
    );

    await waitFor(() => {
      expect(screen.getByText('Active Orders')).toBeInTheDocument();
      expect(screen.getByText('Past Orders')).toBeInTheDocument();
    });

    expect(screen.getByText('Chennai Spice House')).toBeInTheDocument();
    expect(screen.getByText('Madras Tiffin Corner')).toBeInTheDocument();
    expect(screen.getByText(/Chicken Dum Biryani/)).toBeInTheDocument();
    expect(screen.getByText(/Ghee Roast Dosa/)).toBeInTheDocument();
    expect(screen.getByText('Preparing')).toBeInTheDocument();
    expect(screen.getByText('Delivered')).toBeInTheDocument();

    const trackLinks = screen.getAllByRole('link', { name: /Track Order/i });
    expect(trackLinks).toHaveLength(1);
    expect(trackLinks[0]).toHaveAttribute('href', '/customer/orders/101#tracking');

    const reorderButtons = screen.getAllByRole('button', { name: /Reorder/i });
    fireEvent.click(reorderButtons[0]);

    await waitFor(() => {
      expect(orderService.reorder).toHaveBeenCalledWith(101);
      expect(mockRefreshCart).toHaveBeenCalled();
      expect(mockNavigate).toHaveBeenCalledWith('/customer/cart', expect.any(Object));
    });
  });

  it('renders clean empty state when customer has no orders', async () => {
    vi.mocked(orderService.listMyOrders).mockResolvedValueOnce({
      success: true,
      message: 'ok',
      data: [],
      timestamp: '2026-12-17T05:00:00Z',
    });

    render(
      <MemoryRouter>
        <CustomerOrdersPage />
      </MemoryRouter>
    );

    await waitFor(() => {
      expect(screen.getByText('No orders yet')).toBeInTheDocument();
    });
    expect(screen.getByRole('link', { name: /Explore Restaurants/i })).toBeInTheDocument();
  });

  it('builds real backend lifecycle timeline steps and handles cancellations separately', () => {
    expect(isActiveOrderStatus('PREPARING')).toBe(true);
    expect(isActiveOrderStatus('DELIVERED')).toBe(false);
    expect(isActiveOrderStatus('CANCELLED')).toBe(false);

    const steps = buildOrderTimelineSteps(sampleOrderDetail, sampleTracking);
    expect(steps.map((s) => s.label)).toEqual([
      'Order Placed',
      'Restaurant Accepted',
      'Preparing',
      'Ready for Pickup',
      'Delivery Partner Assigned',
      'Out for Delivery',
      'Delivered',
    ]);
    expect(steps.find((s) => s.key === 'picked_up')?.state).toBe('current');
    expect(steps.find((s) => s.key === 'delivered')?.state).toBe('upcoming');

    const cancelledOrder: OrderDetailView = {
      ...sampleOrderDetail,
      orderStatus: 'CANCELLED',
      cancelledAt: '2026-12-17T05:10:00Z',
      rejectionReason: 'Changed my mind',
    };
    render(<OrderStatusTimeline order={cancelledOrder} />);
    expect(screen.getByText('Order Cancelled')).toBeInTheDocument();
    expect(screen.getByText(/Reason: Changed my mind/)).toBeInTheDocument();
  });

  it('renders full order details, live GPS tracking, COD status, and enforces cancellation validation', async () => {
    vi.mocked(orderService.getOrderDetail).mockResolvedValue({
      success: true,
      message: 'ok',
      data: { ...sampleOrderDetail, orderStatus: 'PLACED', cancellable: true },
      timestamp: '2026-12-17T05:00:00Z',
    });
    vi.mocked(realtimeService.getCustomerOrderTracking).mockResolvedValue({
      success: true,
      message: 'ok',
      data: sampleTracking,
      timestamp: '2026-12-17T05:00:00Z',
    });
    vi.mocked(phase10Service.getOrderReview).mockResolvedValue({
      success: true,
      message: 'ok',
      data: null,
      timestamp: '2026-12-17T05:00:00Z',
    });
    vi.mocked(orderService.cancelOrder).mockResolvedValueOnce({
      success: true,
      message: 'cancelled',
      timestamp: '2026-12-17T05:00:00Z',
      data: {
        ...sampleOrderDetail,
        orderStatus: 'CANCELLED',
        cancellable: false,
        rejectionReason: 'Changed my mind',
      },
    });

    render(
      <MemoryRouter initialEntries={['/customer/orders/101']}>
        <Routes>
          <Route path="/customer/orders/:orderId" element={<CustomerOrderDetailPage />} />
        </Routes>
      </MemoryRouter>
    );

    await waitFor(() => {
      expect(screen.getByText(/Order #FF-2026-101/)).toBeInTheDocument();
    });

    expect(screen.getByText(/Add-on: Extra Raita/)).toBeInTheDocument();
    expect(screen.getByText('Flat 4B, Adyar, Chennai - 600020')).toBeInTheDocument();
    expect(screen.getByText(/Cash on Delivery \(COD\)/)).toBeInTheDocument();
    expect(screen.getByText('Karthik Rider')).toBeInTheDocument();
    expect(screen.getByText(/13\.00675, 80\.25612/)).toBeInTheDocument();
    expect(screen.getByRole('link', { name: /View on Map/i })).toBeInTheDocument();

    // Cancel requires confirmation modal before calling cancelOrder
    fireEvent.click(screen.getByRole('button', { name: /Cancel Order/i }));
    expect(orderService.cancelOrder).not.toHaveBeenCalled();

    fireEvent.click(screen.getByRole('button', { name: /Confirm Cancellation/i }));
    await waitFor(() => {
      expect(orderService.cancelOrder).toHaveBeenCalledWith(101, 'Changed my mind', '');
    });
  });

  it('switches to polling fallback when WebSocket fails or is unavailable', () => {
    vi.useFakeTimers();
    const onEvent = vi.fn();
    const onPoll = vi.fn();

    class FailingWebSocket {
      readyState = 0;
      onopen: (() => void) | null = null;
      onmessage: ((msg: MessageEvent) => void) | null = null;
      onerror: (() => void) | null = null;
      onclose: (() => void) | null = null;
      send = vi.fn();
      close = vi.fn();
    }

    let createdSocket: FailingWebSocket | null = null;
    vi.stubGlobal(
      'WebSocket',
      vi.fn(() => {
        createdSocket = new FailingWebSocket();
        return createdSocket;
      })
    );

    const { result } = renderHook(() => useRealtimeChannel('order:101', onEvent, onPoll));
    expect(result.current).toBe('CONNECTING');

    act(() => {
      createdSocket?.onerror?.();
    });

    expect(result.current).toBe('FALLBACK_POLLING');

    act(() => {
      vi.advanceTimersByTime(12000);
    });
    expect(onPoll).toHaveBeenCalledTimes(1);
  });
});
