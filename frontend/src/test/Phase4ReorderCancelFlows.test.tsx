import { fireEvent, render, screen, waitFor } from '@testing-library/react';
import { MemoryRouter, Route, Routes } from 'react-router-dom';
import { beforeEach, describe, expect, it, vi } from 'vitest';
import { CartPage } from '../pages/CartPage';
import { CustomerOrderDetailPage } from '../pages/CustomerOrderDetailPage';
import { orderService } from '../services/orderService';
import { phase10Service } from '../services/phase10Service';
import { realtimeService } from '../services/realtimeService';
import { checkoutService } from '../services/checkoutService';
import type { CartResponse, OrderDetailView } from '../types/phase5';

const mockRefreshCart = vi.fn().mockResolvedValue(undefined);
const mockCart: CartResponse = {
  cartId: 1,
  restaurant: {
    id: 1,
    name: 'Chennai Spice House',
    locality: 'Adyar',
    open: true,
    active: true,
    minimumOrderAmount: 100,
    estimatedPrepMinutes: 25,
  },
  items: [
    {
      id: 11,
      foodItemId: 101,
      name: 'Chicken Dum Biryani',
      dietaryType: 'NON_VEG',
      originalPrice: 280,
      effectiveBasePrice: 249,
      customizationTotalPerUnit: 0,
      unitPrice: 249,
      quantity: 1,
      lineTotal: 249,
      orderable: true,
      availableStock: 20,
      trackInventory: true,
      selectedCustomizations: [],
    },
  ],
  totalItemsCount: 1,
  originalItemsTotal: 280,
  itemDiscountTotal: 31,
  subtotalAmount: 249,
  hasUnavailableItems: false,
  updatedAt: new Date().toISOString(),
};

vi.mock('../context/CartContext', () => ({
  useCart: () => ({
    cart: mockCart,
    loading: false,
    refreshCart: mockRefreshCart,
    updateCartItem: vi.fn(),
    removeCartItem: vi.fn(),
    clearCart: vi.fn(),
    applyCoupon: vi.fn(),
    removeCoupon: vi.fn(),
  }),
}));

vi.mock('../context/PlatformConfigContext', () => ({
  usePlatformConfig: () => ({ apiBaseUrl: 'http://localhost:8080/api/v1' }),
}));

vi.mock('../hooks/useRealtimeChannel', () => ({
  useRealtimeChannel: () => 'CONNECTED',
}));

vi.mock('../services/orderService', () => ({
  orderService: {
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

vi.mock('../services/checkoutService', () => ({
  checkoutService: {
    listCoupons: vi.fn().mockResolvedValue({ success: true, data: [] }),
  },
}));

const baseOrder: OrderDetailView = {
  id: 10,
  orderNumber: 'FF-20261215-TEST01',
  restaurantId: 1,
  restaurantName: 'Chennai Spice House',
  restaurantLocality: 'Adyar',
  deliveryRecipientName: 'Test Customer',
  deliveryPhone: '+919876543210',
  deliveryAddressLine: 'Flat 4B, Adyar, Chennai - 600020',
  itemSubtotalAmount: 249,
  itemDiscountAmount: 0,
  couponDiscountAmount: 0,
  deliveryFeeAmount: 35,
  packagingFeeAmount: 15,
  taxAmount: 14.95,
  taxBreakdown: [],
  totalAmount: 313.95,
  orderStatus: 'CONFIRMED',
  paymentStatus: 'PENDING',
  paymentMethod: 'COD',
  paymentReference: 'PAY-10',
  createdAt: new Date().toISOString(),
  cancellable: true,
  items: [
    {
      id: 1,
      foodItemId: 101,
      foodName: 'Chicken Dum Biryani',
      dietaryType: 'NON_VEG',
      unitBasePrice: 249,
      unitCustomizationPrice: 0,
      unitFinalPrice: 249,
      quantity: 1,
      lineTotal: 249,
      customizations: [],
    },
  ],
};

describe('Phase 4 Reorder & Order Cancellation UI', () => {
  beforeEach(() => {
    vi.clearAllMocks();
    vi.mocked(realtimeService.getCustomerOrderTracking).mockResolvedValue({
      success: true,
      message: 'ok',
      data: { orderId: 10, trackingState: 'UNAVAILABLE', statusMessage: 'Not assigned yet' } as never,
      timestamp: new Date().toISOString(),
    });
    vi.mocked(phase10Service.getOrderReview).mockResolvedValue({
      success: true,
      message: 'ok',
      data: null as never,
      timestamp: new Date().toISOString(),
    });
    vi.mocked(checkoutService.listCoupons).mockResolvedValue({
      success: true,
      message: 'ok',
      data: [],
      timestamp: new Date().toISOString(),
    });
  });

  it('opens confirmation dialog with reason & explanation and cancels COD order cleanly', async () => {
    vi.mocked(orderService.getOrderDetail).mockResolvedValue({
      success: true,
      message: 'ok',
      data: baseOrder,
      timestamp: new Date().toISOString(),
    });
    vi.mocked(orderService.cancelOrder).mockResolvedValue({
      success: true,
      message: 'Order cancelled successfully',
      data: {
        ...baseOrder,
        orderStatus: 'CANCELLED',
        cancellable: false,
        rejectionReason: 'Ordered by mistake — Wrong spice level',
        cancelledAt: new Date().toISOString(),
      },
      timestamp: new Date().toISOString(),
    });

    render(
      <MemoryRouter initialEntries={['/customer/orders/10']}>
        <Routes>
          <Route path="/customer/orders/:orderId" element={<CustomerOrderDetailPage />} />
        </Routes>
      </MemoryRouter>
    );

    const cancelBtn = await screen.findByRole('button', { name: /Cancel Order/i });
    fireEvent.click(cancelBtn);

    const dialog = screen.getByRole('dialog', { name: 'Confirm Order Cancellation' });
    expect(dialog).toBeInTheDocument();

    fireEvent.change(screen.getByLabelText('Cancellation Reason'), {
      target: { value: 'Ordered by mistake' },
    });
    fireEvent.change(screen.getByLabelText('Additional Explanation (Optional)'), {
      target: { value: 'Wrong spice level' },
    });
    fireEvent.click(screen.getByRole('button', { name: 'Confirm Cancellation' }));

    await waitFor(() => {
      expect(orderService.cancelOrder).toHaveBeenCalledWith(
        10,
        'Ordered by mistake',
        'Wrong spice level'
      );
    });
    expect(await screen.findByText(/Order Cancelled/i)).toBeInTheDocument();
    expect(screen.getByText(/Ordered by mistake — Wrong spice level/)).toBeInTheDocument();
    expect(screen.getByText(/no payment collected/i)).toBeInTheDocument();
  });

  it('reorders into cart and displays availability summary on CartPage', async () => {
    vi.mocked(orderService.getOrderDetail).mockResolvedValue({
      success: true,
      message: 'ok',
      data: { ...baseOrder, orderStatus: 'PREPARING', cancellable: false },
      timestamp: new Date().toISOString(),
    });
    vi.mocked(orderService.reorder).mockResolvedValue({
      success: true,
      message: '1 item(s) added to cart; 1 unavailable item(s) skipped.',
      data: {
        cart: mockCart,
        addedItems: [
          { foodItemId: 101, foodName: 'Chicken Dum Biryani', quantity: 1, status: 'ADDED' },
        ],
        unavailableItems: [
          {
            foodItemId: 102,
            foodName: 'Filter Coffee',
            quantity: 2,
            status: 'UNAVAILABLE',
            reason: 'Dish is currently unavailable',
          },
        ],
        summaryMessage: '1 item(s) added to cart; 1 unavailable item(s) skipped.',
      },
      timestamp: new Date().toISOString(),
    });

    render(
      <MemoryRouter initialEntries={['/customer/orders/10']}>
        <Routes>
          <Route path="/customer/orders/:orderId" element={<CustomerOrderDetailPage />} />
          <Route path="/customer/cart" element={<CartPage />} />
        </Routes>
      </MemoryRouter>
    );

    const reorderBtn = await screen.findByRole('button', { name: /Reorder/i });
    expect(screen.queryByRole('button', { name: /Cancel Order/i })).not.toBeInTheDocument();

    fireEvent.click(reorderBtn);

    expect(
      await screen.findByText('1 item(s) added to cart; 1 unavailable item(s) skipped.')
    ).toBeInTheDocument();
    expect(screen.getByText(/Filter Coffee/)).toBeInTheDocument();
  });
});
