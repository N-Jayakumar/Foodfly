import { fireEvent, render, screen, waitFor } from '@testing-library/react';
import { MemoryRouter } from 'react-router-dom';
import { beforeEach, describe, expect, it, vi } from 'vitest';
import { CheckoutPage } from '../pages/CheckoutPage';
import { CustomerRewardsPage } from '../pages/CustomerRewardsPage';
import { checkoutService } from '../services/checkoutService';
import { loyaltyService } from '../services/loyaltyService';
import type { CartResponse, CheckoutQuoteResponse } from '../types/phase5';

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
      id: 10,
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
      availableStock: 10,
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
    refreshCart: vi.fn().mockResolvedValue(undefined),
    updateCartItem: vi.fn().mockResolvedValue(undefined),
    removeCartItem: vi.fn().mockResolvedValue(undefined),
    applyCoupon: vi.fn().mockResolvedValue(undefined),
    removeCoupon: vi.fn().mockResolvedValue(undefined),
  }),
}));

vi.mock('../context/CustomerContext', () => ({
  useCustomer: () => ({
    addresses: [
      {
        id: 1,
        recipientName: 'Rahul',
        phoneNumber: '+919876543210',
        buildingDetails: 'Flat 4B',
        street: '2nd Main Road',
        area: 'Adyar',
        city: 'Chennai',
        state: 'Tamil Nadu',
        postalCode: '600020',
        addressType: 'HOME',
        defaultAddress: true,
        formattedAddress: 'Flat 4B, 2nd Main Road, Adyar, Chennai - 600020',
      },
    ],
    selectedAddressId: 1,
    selectAddress: vi.fn(),
    isAddressLoading: false,
    createAddress: vi.fn(),
    updateAddress: vi.fn(),
  }),
}));

vi.mock('../services/loyaltyService', () => ({
  loyaltyService: {
    getCustomerRewards: vi.fn(),
  },
}));

vi.mock('../services/checkoutService', () => ({
  checkoutService: {
    getQuote: vi.fn(),
  },
}));

vi.mock('../services/orderService', () => ({
  orderService: {
    placeCodOrder: vi.fn(),
  },
}));

describe('Phase 5 Loyalty Rewards & Points UI', () => {
  beforeEach(() => {
    vi.clearAllMocks();
  });

  it('displays available points, tier progress, expiry warning, and transaction ledger', async () => {
    vi.mocked(loyaltyService.getCustomerRewards).mockResolvedValue({
      success: true,
      message: 'Rewards retrieved',
      data: {
        pointsBalance: 350,
        lifetimePoints: 400,
        totalEarned: 400,
        totalRedeemed: 50,
        expiringSoonPoints: 100,
        tier: 'SILVER',
        nextTier: 'GOLD',
        pointsToNextTier: 600,
        multiplierPct: 110,
        pointsValueInr: 350,
        config: {
          pointsPer100Inr: 10,
          redeemValuePaisePerPoint: 100,
          minRedeemPoints: 50,
          active: true,
          maxRedeemPercent: 25,
          pointsExpiryDays: 90,
          silverThreshold: 300,
          goldThreshold: 1000,
          platinumThreshold: 2500,
          silverMultiplierPct: 110,
          goldMultiplierPct: 125,
          platinumMultiplierPct: 150,
        },
        transactions: [
          {
            id: 1,
            orderNumber: 'FF-20261215-001',
            transactionType: 'EARN',
            points: 40,
            description: 'Earned from delivered order FF-20261215-001 (SILVER 110%)',
            createdAt: new Date().toISOString(),
          },
          {
            id: 2,
            orderNumber: 'FF-20261215-002',
            transactionType: 'REDEEM',
            points: -50,
            description: 'Redeemed on order FF-20261215-002',
            createdAt: new Date().toISOString(),
          },
        ],
      },
      timestamp: new Date().toISOString(),
    });

    render(
      <MemoryRouter>
        <CustomerRewardsPage />
      </MemoryRouter>
    );

    expect(await screen.findByText('350')).toBeInTheDocument();
    expect(screen.getAllByText('SILVER').length).toBeGreaterThanOrEqual(1);
    expect(screen.getByText(/600 pts to GOLD/i)).toBeInTheDocument();
    expect(screen.getByText(/100 point\(s\)/i)).toBeInTheDocument();
    expect(screen.getByText(/\+400 \/ -50/)).toBeInTheDocument();
    expect(screen.getByText(/Earned from delivered order/i)).toBeInTheDocument();
  });

  it('shows empty transactions and error retry state on CustomerRewardsPage', async () => {
    vi.mocked(loyaltyService.getCustomerRewards).mockRejectedValueOnce(new Error('Network down'));

    render(
      <MemoryRouter>
        <CustomerRewardsPage />
      </MemoryRouter>
    );

    expect(await screen.findByText(/Unable to load loyalty rewards|Network down/i)).toBeInTheDocument();

    vi.mocked(loyaltyService.getCustomerRewards).mockResolvedValueOnce({
      success: true,
      message: 'ok',
      timestamp: new Date().toISOString(),
      data: {
        pointsBalance: 0,
        lifetimePoints: 0,
        totalEarned: 0,
        totalRedeemed: 0,
        tier: 'BRONZE',
        pointsValueInr: 0,
        config: {
          pointsPer100Inr: 10,
          redeemValuePaisePerPoint: 100,
          minRedeemPoints: 50,
          active: true,
        },
        transactions: [],
      },
    });

    fireEvent.click(screen.getByRole('button', { name: 'Retry' }));
    expect(await screen.findByText(/No points transactions yet/i)).toBeInTheDocument();
  });

  it('redeems loyalty points in CheckoutPage and shows separate loyalty discount line', async () => {
    const baseQuote: CheckoutQuoteResponse = {
      validForCheckout: true,
      validationMessages: [],
      restaurant: mockCart.restaurant,
      items: mockCart.items,
      availableCoupons: [],
      bill: {
        itemSubtotal: 249,
        itemDiscount: 0,
        customizationTotal: 0,
        netItemSubtotal: 249,
        couponDiscount: 0,
        loyaltyPointsAvailable: 200,
        maxRedeemablePoints: 62,
        loyaltyPointsRedeemed: 0,
        loyaltyDiscount: 0,
        deliveryFee: 30,
        packagingFee: 10,
        taxableAmount: 249,
        taxBreakdown: [],
        totalTax: 12.45,
        finalPayableAmount: 301.45,
        freeDeliveryApplied: false,
        freeDeliveryThreshold: 499,
      },
    };

    const redeemedQuote: CheckoutQuoteResponse = {
      ...baseQuote,
      bill: {
        ...baseQuote.bill,
        loyaltyPointsRedeemed: 50,
        loyaltyDiscount: 50,
        finalPayableAmount: 251.45,
      },
    };

    vi.mocked(checkoutService.getQuote)
      .mockResolvedValueOnce({
        success: true,
        message: 'ok',
        timestamp: new Date().toISOString(),
        data: baseQuote,
      })
      .mockResolvedValueOnce({
        success: true,
        message: 'ok',
        timestamp: new Date().toISOString(),
        data: redeemedQuote,
      });

    render(
      <MemoryRouter>
        <CheckoutPage />
      </MemoryRouter>
    );

    expect(await screen.findByText(/200 pts \(max 62\)/i)).toBeInTheDocument();
    fireEvent.change(screen.getByLabelText('Loyalty points to redeem'), {
      target: { value: '50' },
    });
    fireEvent.click(screen.getByRole('button', { name: 'Redeem' }));

    await waitFor(() => {
      expect(checkoutService.getQuote).toHaveBeenCalledWith(
        expect.objectContaining({ redeemPoints: 50 })
      );
      expect(screen.getByText(/Reward Points \(50 pts\)/i)).toBeInTheDocument();
      expect(screen.getByText(/-₹50\.00/)).toBeInTheDocument();
    });
  });
});
