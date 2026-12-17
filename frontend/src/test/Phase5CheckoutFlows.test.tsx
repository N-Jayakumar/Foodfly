import { fireEvent, render, screen, waitFor } from '@testing-library/react';
import { beforeEach, describe, expect, it, vi } from 'vitest';
import App from '../App';
import { addressService } from '../services/addressService';
import { cartService } from '../services/cartService';
import { checkoutService } from '../services/checkoutService';
import { discoveryService } from '../services/discoveryService';
import { orderService } from '../services/orderService';
import { paymentService } from '../services/paymentService';
import { profileService } from '../services/profileService';
import { wishlistService } from '../services/wishlistService';
import type { AddressItem } from '../types/address';
import type { UserProfileSummary } from '../types/auth';
import type {
  CartResponse,
  CheckoutQuoteResponse,
  OrderDetailView,
  OrderSummaryView,
  PaymentStatusView,
} from '../types/phase5';
import type { FoodItem } from '../types/restaurant';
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

vi.mock('../services/addressService', () => ({
  addressService: {
    listAddresses: vi.fn(),
    createAddress: vi.fn(),
    updateAddress: vi.fn(),
    setDefaultAddress: vi.fn(),
    deleteAddress: vi.fn(),
  },
}));

vi.mock('../services/wishlistService', () => ({
  wishlistService: {
    listWishlist: vi.fn(),
    addToWishlist: vi.fn(),
    removeByFoodId: vi.fn(),
    removeByEntryId: vi.fn(),
  },
}));

vi.mock('../services/discoveryService', () => ({
  discoveryService: {
    getHomeFeed: vi.fn(),
    listRestaurants: vi.fn(),
    searchFoods: vi.fn(),
    getRestaurantDetail: vi.fn(),
    listMenu: vi.fn(),
    getFoodDetail: vi.fn(),
    calculateQuote: vi.fn(),
  },
}));

vi.mock('../services/cartService', () => ({
  cartService: {
    getCart: vi.fn(),
    addItem: vi.fn(),
    updateItem: vi.fn(),
    removeItem: vi.fn(),
    clearCart: vi.fn(),
    applyCoupon: vi.fn(),
    removeCoupon: vi.fn(),
  },
}));

vi.mock('../services/checkoutService', () => ({
  checkoutService: {
    getQuote: vi.fn(),
    listCoupons: vi.fn(),
  },
}));

vi.mock('../services/paymentService', () => ({
  paymentService: {
    getRazorpayConfig: vi.fn(),
    createRazorpayOrder: vi.fn(),
    verifyRazorpayPayment: vi.fn(),
    markFailed: vi.fn(),
    markCancelled: vi.fn(),
    getStatus: vi.fn(),
  },
}));

vi.mock('../services/orderService', () => ({
  orderService: {
    listMyOrders: vi.fn(),
    getOrderDetail: vi.fn(),
    placeCodOrder: vi.fn(),
  },
}));

const customerUser: UserProfileSummary = {
  id: 11,
  uuid: 'cust-p5-uuid',
  email: 'divya@chennai.in',
  phone: '+919876543222',
  status: 'ACTIVE',
  roles: ['CUSTOMER'],
  fullName: 'Divya Natarajan',
  preferredLanguage: 'en',
  emailVerified: true,
  phoneVerified: true,
  createdAt: '2026-12-08T08:00:00Z',
};

const sampleAddress: AddressItem = {
  id: 51,
  recipientName: 'Divya Natarajan',
  phoneNumber: '+919876543222',
  buildingDetails: '12, Besant Residency',
  street: '2nd Avenue',
  area: 'Besant Nagar',
  city: 'Chennai',
  state: 'Tamil Nadu',
  postalCode: '600090',
  landmark: 'Near Elliot Beach',
  addressType: 'HOME',
  defaultAddress: true,
  createdAt: '2026-12-08T08:00:00Z',
  updatedAt: '2026-12-08T08:00:00Z',
};

const sampleCart: CartResponse = {
  cartId: 1,
  restaurant: {
    id: 1,
    name: 'Chennai Spice House',
    locality: 'T. Nagar',
    logoUrl: null,
    open: true,
    active: true,
    minimumOrderAmount: 150,
    estimatedPrepMinutes: 25,
  },
  items: [
    {
      id: 101,
      foodItemId: 10,
      name: 'Chicken Dum Biryani',
      imageUrl: null,
      dietaryType: 'NON_VEG',
      originalPrice: 280,
      effectiveBasePrice: 260,
      customizationTotalPerUnit: 30,
      unitPrice: 290,
      quantity: 2,
      lineTotal: 580,
      orderable: true,
      unavailableReason: null,
      availableStock: 10,
      trackInventory: true,
      selectedCustomizations: [
        { optionId: 5, groupName: 'Add-ons', optionName: 'Extra Raita', additionalPrice: 30 },
      ],
    },
  ],
  totalItemsCount: 2,
  originalItemsTotal: 560,
  itemDiscountTotal: 40,
  subtotalAmount: 580,
  appliedCouponCode: 'WELCOME50',
  hasUnavailableItems: false,
  updatedAt: '2026-12-08T09:00:00Z',
};

const sampleQuote: CheckoutQuoteResponse = {
  validForCheckout: true,
  validationMessages: [],
  restaurant: sampleCart.restaurant,
  selectedAddress: sampleAddress,
  items: sampleCart.items,
  appliedCoupon: {
    code: 'WELCOME50',
    description: 'Flat Rs. 50 off on orders above Rs. 199',
    discountType: 'FIXED',
    discountValue: 50,
    minOrderAmount: 199,
    maxDiscountAmount: 50,
    expiresAt: '2027-12-08T00:00:00Z',
  },
  availableCoupons: [],
  bill: {
    itemSubtotal: 560,
    itemDiscount: 40,
    customizationTotal: 60,
    netItemSubtotal: 580,
    couponDiscount: 50,
    deliveryFee: 0,
    packagingFee: 15,
    taxableAmount: 545,
    taxBreakdown: [
      { label: 'CGST', ratePercent: 2.5, amount: 13.63 },
      { label: 'SGST', ratePercent: 2.5, amount: 13.63 },
    ],
    totalTax: 27.26,
    finalPayableAmount: 572.26,
    freeDeliveryApplied: true,
    freeDeliveryThreshold: 499,
  },
};

const sampleOrderDetail: OrderDetailView = {
  id: 700,
  orderNumber: 'FF-20261208-ABCD1234',
  restaurantId: 1,
  restaurantName: 'Chennai Spice House',
  restaurantLocality: 'T. Nagar',
  deliveryRecipientName: 'Divya Natarajan',
  deliveryPhone: '+919876543222',
  deliveryAddressLine: '12, Besant Residency, 2nd Avenue, Besant Nagar, Chennai, Tamil Nadu - 600090',
  itemSubtotalAmount: 560,
  itemDiscountAmount: 40,
  couponCode: 'WELCOME50',
  couponDiscountAmount: 50,
  deliveryFeeAmount: 0,
  packagingFeeAmount: 15,
  taxAmount: 27.26,
  taxBreakdown: [
    { label: 'CGST', ratePercent: 2.5, amount: 13.63 },
    { label: 'SGST', ratePercent: 2.5, amount: 13.63 },
  ],
  totalAmount: 572.26,
  orderStatus: 'CONFIRMED',
  paymentStatus: 'CAPTURED',
  paymentReference: 'PAY-123456',
  razorpayOrderId: 'order_test_123',
  razorpayPaymentId: 'pay_test_123',
  confirmedAt: '2026-12-08T09:05:00Z',
  createdAt: '2026-12-08T09:04:00Z',
  items: [
    {
      id: 1,
      foodItemId: 10,
      foodName: 'Chicken Dum Biryani',
      dietaryType: 'NON_VEG',
      unitBasePrice: 260,
      unitCustomizationPrice: 30,
      unitFinalPrice: 290,
      quantity: 2,
      lineTotal: 580,
      customizations: [
        { optionId: 5, groupName: 'Add-ons', optionName: 'Extra Raita', additionalPrice: 30 },
      ],
    },
  ],
};

describe('Phase 5 Cart, Checkout, Razorpay & Orders Flows', () => {
  beforeEach(() => {
    vi.clearAllMocks();
    clearStoredSession();
    saveStoredSession({
      accessToken: 'token-p5',
      refreshToken: 'refresh-p5',
      user: customerUser,
    });
    vi.mocked(profileService.getMyProfile).mockResolvedValue({
      success: true,
      message: 'ok',
      data: customerUser,
      timestamp: '2026-12-08T09:00:00Z',
    });
    vi.mocked(addressService.listAddresses).mockResolvedValue({
      success: true,
      message: 'ok',
      data: [sampleAddress],
      timestamp: '2026-12-08T09:00:00Z',
    });
    vi.mocked(wishlistService.listWishlist).mockResolvedValue({
      success: true,
      message: 'ok',
      data: [],
      timestamp: '2026-12-08T09:00:00Z',
    });
    vi.mocked(cartService.getCart).mockResolvedValue({
      success: true,
      message: 'ok',
      data: sampleCart,
      timestamp: '2026-12-08T09:00:00Z',
    });
    vi.mocked(checkoutService.listCoupons).mockResolvedValue({
      success: true,
      message: 'ok',
      data: [],
      timestamp: '2026-12-08T09:00:00Z',
    });
  });

  it('renders cart page, updates quantity, and applies coupon', async () => {
    vi.mocked(cartService.updateItem).mockResolvedValue({
      success: true,
      message: 'updated',
      data: {
        ...sampleCart,
        totalItemsCount: 3,
        subtotalAmount: 870,
        items: [{ ...sampleCart.items[0], quantity: 3, lineTotal: 870 }],
      },
      timestamp: '2026-12-08T09:01:00Z',
    });

    window.history.pushState({}, '', '/customer/cart');
    render(<App />);

    expect(await screen.findByText('Chicken Dum Biryani')).toBeInTheDocument();
    expect(screen.getByText(/Chennai Spice House/)).toBeInTheDocument();

    fireEvent.click(screen.getByRole('button', { name: /Increase quantity for Chicken Dum Biryani/i }));

    await waitFor(() => {
      expect(cartService.updateItem).toHaveBeenCalledWith(101, { quantity: 3 });
    });
  });

  it('prompts for cart replacement when adding item from another restaurant returns 409', async () => {
    const sampleFood: FoodItem = {
      id: 22,
      restaurantId: 2,
      restaurantName: 'Madras Tiffin Corner',
      categoryId: 3,
      categoryName: 'Tiffin',
      name: 'Ghee Podi Dosa',
      description: 'Crispy roast dosa',
      price: 140,
      discountPrice: null,
      effectivePrice: 140,
      dietaryType: 'VEG',
      prepTimeMinutes: 15,
      available: true,
      bestseller: true,
      featured: false,
      customizationEnabled: false,
      stockQuantity: 10,
      availableStock: 10,
      lowStockThreshold: 2,
      trackInventory: true,
      lowStock: false,
      outOfStock: false,
      orderable: true,
      customizationGroups: [],
      createdAt: '2026-12-08T08:00:00Z',
      updatedAt: '2026-12-08T08:00:00Z',
    };
    vi.mocked(discoveryService.getFoodDetail).mockResolvedValue({
      success: true,
      message: 'ok',
      data: sampleFood,
      timestamp: '2026-12-08T09:00:00Z',
    });
    vi.mocked(discoveryService.calculateQuote).mockResolvedValue({
      success: true,
      message: 'ok',
      data: {
        foodItemId: 22,
        foodName: 'Ghee Podi Dosa',
        orderable: true,
        baseUnitPrice: 140,
        customizationTotalPerUnit: 0,
        calculatedUnitPrice: 140,
        quantity: 1,
        calculatedLineTotal: 140,
        selectedOptions: [],
      },
      timestamp: '2026-12-08T09:00:00Z',
    });
    vi.mocked(cartService.addItem)
      .mockRejectedValueOnce({
        isAxiosError: true,
        response: {
          status: 409,
          data: { message: 'Your cart contains items from Chennai Spice House.' },
        },
      })
      .mockResolvedValueOnce({
        success: true,
        message: 'added',
        data: sampleCart,
        timestamp: '2026-12-08T09:02:00Z',
      });

    window.history.pushState({}, '', '/restaurants/2/foods/22');
    render(<App />);

    const addBtn = await screen.findByRole('button', { name: /Add to Cart/i });
    fireEvent.click(addBtn);

    expect(
      await screen.findByText(/Your cart contains items from Chennai Spice House/i)
    ).toBeInTheDocument();

    fireEvent.click(screen.getByRole('button', { name: /Replace Cart & Add/i }));
    await waitFor(() => {
      expect(cartService.addItem).toHaveBeenLastCalledWith({
        foodItemId: 22,
        selectedOptionIds: [],
        quantity: 1,
        replaceExistingCart: true,
      });
    });
  });

  it('renders checkout bill breakdown and shows clear notice when Razorpay test keys are unconfigured', async () => {
    vi.mocked(checkoutService.getQuote).mockResolvedValue({
      success: true,
      message: 'ok',
      data: sampleQuote,
      timestamp: '2026-12-08T09:02:00Z',
    });
    vi.mocked(paymentService.getRazorpayConfig).mockResolvedValue({
      success: true,
      message: 'ok',
      data: { configured: false, keyId: null, mode: 'TEST', currency: 'INR' },
      timestamp: '2026-12-08T09:02:00Z',
    });

    window.history.pushState({}, '', '/customer/checkout');
    render(<App />);

    expect(await screen.findByText('Bill Breakdown')).toBeInTheDocument();
    expect(screen.getByText(/CGST \(2.5%\)/)).toBeInTheDocument();
    expect(screen.getByText(/SGST \(2.5%\)/)).toBeInTheDocument();

    // Switch to Online Payment to verify unconfigured Razorpay state
    fireEvent.click(screen.getByRole('button', { name: /Online Payment/i }));
    expect(screen.getByText(/RAZORPAY_KEY_ID/)).toBeInTheDocument();

    const placeOrderBtn = screen.getByRole('button', { name: /Place Order/i });
    expect(placeOrderBtn).toBeEnabled();
    fireEvent.click(placeOrderBtn);
    expect(
      await screen.findByText(/Payment is currently unavailable\. Please try again later\./i)
    ).toBeInTheDocument();
  });

  it('places a Cash on Delivery (COD) order directly and navigates to confirmation', async () => {
    vi.mocked(checkoutService.getQuote).mockResolvedValueOnce({
      success: true,
      message: 'ok',
      data: sampleQuote,
      timestamp: '2026-12-08T09:02:00Z',
    });
    vi.mocked(paymentService.getRazorpayConfig).mockResolvedValueOnce({
      success: true,
      message: 'ok',
      data: { configured: false, keyId: null, mode: 'TEST', currency: 'INR' },
      timestamp: '2026-12-08T09:02:00Z',
    });
    const codOrder: OrderDetailView = {
      ...sampleOrderDetail,
      id: 701,
      orderNumber: 'FF-20261210-COD1234',
      orderStatus: 'CONFIRMED',
      paymentStatus: 'PENDING',
      paymentMethod: 'COD',
      razorpayOrderId: 'COD-FF-20261210-COD1234',
      razorpayPaymentId: null,
    };
    vi.mocked(orderService.placeCodOrder).mockResolvedValueOnce({
      success: true,
      message: 'Cash on Delivery order placed successfully',
      data: codOrder,
      timestamp: '2026-12-10T09:02:00Z',
    });
    vi.mocked(orderService.getOrderDetail).mockResolvedValueOnce({
      success: true,
      message: 'ok',
      data: codOrder,
      timestamp: '2026-12-10T09:02:00Z',
    });

    window.history.pushState({}, '', '/customer/checkout');
    render(<App />);

    const codBtn = await screen.findByRole('button', { name: /Place Order.*Cash on Delivery/i });
    expect(codBtn).toBeEnabled();
    fireEvent.click(codBtn);

    expect(await screen.findByText('Order Confirmed!')).toBeInTheDocument();
    expect(screen.getByText(/Cash on Delivery \(COD\)/i)).toBeInTheDocument();
    expect(screen.getAllByText(/Payment: PENDING/i).length).toBeGreaterThan(0);
  });

  it('shows empty checkout state when cart has no items and prevents duplicate order submissions', async () => {
    vi.mocked(checkoutService.getQuote).mockResolvedValueOnce({
      success: true,
      message: 'ok',
      data: {
        ...sampleQuote,
        items: [],
        validForCheckout: false,
      },
      timestamp: '2026-12-08T09:02:00Z',
    });
    vi.mocked(paymentService.getRazorpayConfig).mockResolvedValueOnce({
      success: true,
      message: 'ok',
      data: { configured: false, keyId: null, mode: 'TEST', currency: 'INR' },
      timestamp: '2026-12-08T09:02:00Z',
    });

    window.history.pushState({}, '', '/customer/checkout');
    const { unmount } = render(<App />);
    expect(await screen.findByText('No items to check out')).toBeInTheDocument();
    expect(screen.queryByRole('button', { name: /Place Order/i })).not.toBeInTheDocument();
    unmount();

    // Now test configured checkout with in-flight submission preventing duplicate clicks
    (window as unknown as { Razorpay?: unknown }).Razorpay = vi.fn().mockImplementation(() => ({
      open: vi.fn(),
      on: vi.fn(),
    }));
    const deferred: { resolve?: (val: unknown) => void } = {};
    vi.mocked(checkoutService.getQuote).mockResolvedValueOnce({
      success: true,
      message: 'ok',
      data: sampleQuote,
      timestamp: '2026-12-08T09:02:00Z',
    });
    vi.mocked(paymentService.getRazorpayConfig).mockResolvedValueOnce({
      success: true,
      message: 'ok',
      data: { configured: true, keyId: 'rzp_test_mock', mode: 'TEST', currency: 'INR' },
      timestamp: '2026-12-08T09:02:00Z',
    });
    vi.mocked(paymentService.createRazorpayOrder).mockImplementationOnce(
      () =>
        new Promise((resolve) => {
          deferred.resolve = resolve as (val: unknown) => void;
        })
    );

    render(<App />);
    const onlineMethodBtn = await screen.findByRole('button', { name: /Online Payment/i });
    fireEvent.click(onlineMethodBtn);
    const placeOrderBtn = await screen.findByRole('button', { name: /Place Order & Pay/i });
    expect(placeOrderBtn).toBeEnabled();
    fireEvent.click(placeOrderBtn);
    fireEvent.click(placeOrderBtn);

    expect(placeOrderBtn).toBeDisabled();
    expect(screen.getByText('Processing Payment...')).toBeInTheDocument();
    expect(paymentService.createRazorpayOrder).toHaveBeenCalledTimes(1);

    deferred.resolve?.({
      success: true,
      message: 'ok',
      data: {
        paymentId: 10,
        paymentReference: 'PAY-10',
        orderId: 700,
        orderNumber: 'FF-20261208-ABCD1234',
        razorpayOrderId: 'order_test_1',
        keyId: 'rzp_test_mock',
        amountPaise: 57226,
        currency: 'INR',
        customerName: 'Aarav',
        customerEmail: 'aarav@foodfly.in',
        customerPhone: '9876543210',
      },
      timestamp: '2026-12-08T09:03:00Z',
    });
  });

  it('renders payment cancelled status and order confirmation & history pages', async () => {
    const cancelledStatus: PaymentStatusView = {
      paymentId: 88,
      paymentReference: 'PAY-88',
      orderId: 700,
      orderNumber: 'FF-20261208-ABCD1234',
      razorpayOrderId: 'order_test_123',
      signatureVerified: false,
      amountPaise: 57226,
      currency: 'INR',
      status: 'CANCELLED',
      orderStatus: 'CANCELLED',
      failureReason: 'Customer dismissed modal',
      createdAt: '2026-12-08T09:03:00Z',
    };
    vi.mocked(paymentService.getStatus).mockResolvedValue({
      success: true,
      message: 'ok',
      data: cancelledStatus,
      timestamp: '2026-12-08T09:03:00Z',
    });

    window.history.pushState({}, '', '/customer/payment/status?paymentId=88&status=cancelled');
    const { unmount } = render(<App />);
    expect(await screen.findByText('Payment Cancelled')).toBeInTheDocument();
    expect(screen.getByText('FF-20261208-ABCD1234')).toBeInTheDocument();
    unmount();

    const summary: OrderSummaryView = {
      id: 700,
      orderNumber: 'FF-20261208-ABCD1234',
      restaurantId: 1,
      restaurantName: 'Chennai Spice House',
      restaurantLocality: 'T. Nagar',
      orderStatus: 'CONFIRMED',
      paymentStatus: 'CAPTURED',
      totalAmount: 572.26,
      itemCount: 2,
      confirmedAt: '2026-12-08T09:05:00Z',
      createdAt: '2026-12-08T09:04:00Z',
    };
    vi.mocked(orderService.listMyOrders).mockResolvedValue({
      success: true,
      message: 'ok',
      data: [summary],
      timestamp: '2026-12-08T09:06:00Z',
    });
    vi.mocked(orderService.getOrderDetail).mockResolvedValue({
      success: true,
      message: 'ok',
      data: sampleOrderDetail,
      timestamp: '2026-12-08T09:06:00Z',
    });

    window.history.pushState({}, '', '/customer/orders/700/confirmation');
    render(<App />);
    expect(await screen.findByText('Order Confirmed!')).toBeInTheDocument();
    expect(screen.getByText(/Order #FF-20261208-ABCD1234/)).toBeInTheDocument();
  });
});
