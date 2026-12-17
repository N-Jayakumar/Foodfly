import { fireEvent, render, screen, waitFor } from '@testing-library/react';
import { beforeEach, describe, expect, it, vi } from 'vitest';
import App from '../App';
import { ownerOrderAnalyticsService } from '../services/ownerOrderAnalyticsService';
import { profileService } from '../services/profileService';
import { restaurantOwnerService } from '../services/restaurantOwnerService';
import type { UserProfileSummary } from '../types/auth';
import type {
  OwnerAnalyticsResponse,
  OwnerDashboardOverview,
  OwnerOrderDetail,
  PagedOwnerOrdersResponse,
} from '../types/phase6';
import type { RestaurantDashboardSummary, RestaurantItem } from '../types/restaurant';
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

vi.mock('../services/restaurantOwnerService', () => ({
  restaurantOwnerService: {
    listMyRestaurants: vi.fn(),
    getDashboard: vi.fn(),
    toggleOpen: vi.fn(),
    toggleActive: vi.fn(),
    submitForApproval: vi.fn(),
    listInventory: vi.fn(),
    listInventoryHistory: vi.fn(),
    adjustStock: vi.fn(),
  },
}));

vi.mock('../services/ownerOrderAnalyticsService', () => ({
  ownerOrderAnalyticsService: {
    getOverview: vi.fn(),
    getAnalytics: vi.fn(),
    listOrders: vi.fn(),
    getOrderDetail: vi.fn(),
    transitionStatus: vi.fn(),
  },
}));

const ownerUser: UserProfileSummary = {
  id: 21,
  uuid: 'owner-p6-uuid',
  email: 'owner@chennaispice.in',
  phone: '+919876543211',
  status: 'ACTIVE',
  roles: ['RESTAURANT_OWNER'],
  fullName: 'Sundar K',
  preferredLanguage: 'en',
  emailVerified: true,
  phoneVerified: true,
  createdAt: '2026-12-08T08:00:00Z',
};

const sampleRestaurant: RestaurantItem = {
  id: 14,
  ownerUserId: 21,
  ownerName: 'Sundar K',
  serviceZoneCode: 'CHN-SOUTH',
  slug: 'chennai-spice-house',
  name: 'Chennai Spice House',
  description: 'Signature dum biryanis',
  contactPhone: '9876543211',
  contactEmail: 'owner@chennaispice.in',
  addressLine: '24 Lattice Bridge Rd',
  locality: 'Adyar',
  city: 'Chennai',
  state: 'Tamil Nadu',
  postalCode: '600020',
  latitude: 13.0012,
  longitude: 80.2565,
  cuisineCategories: ['South Indian', 'Biryani'],
  openingTime: '11:00',
  closingTime: '23:00',
  estimatedPrepMinutes: 25,
  minimumOrderAmount: 149,
  open: true,
  active: true,
  approvalStatus: 'APPROVED',
  ratingAvg: 4.6,
  createdAt: '2026-12-08T08:00:00Z',
  updatedAt: '2026-12-08T08:00:00Z',
};

const sampleDashboard: RestaurantDashboardSummary = {
  restaurant: sampleRestaurant,
  totalCategories: 5,
  activeCategories: 5,
  totalFoodItems: 10,
  availableFoodItems: 10,
  lowStockAlertsCount: 1,
  outOfStockFoodItems: 0,
  lowStockAlerts: [],
  recentInventoryActivity: [],
};

const sampleOverview: OwnerDashboardOverview = {
  restaurant: sampleRestaurant,
  totalOrders: 4,
  todaysOrders: 2,
  pendingOrders: 1,
  acceptedOrders: 1,
  preparingOrders: 1,
  readyForPickupOrders: 1,
  completedOrders: 0,
  cancelledOrders: 0,
  todaysSales: 750,
  totalSales: 1400,
  averageOrderValue: 350,
  activeCategories: 5,
  totalFoodItems: 10,
  availableFoodItems: 10,
  bestSellingDishes: [
    { foodItemId: 20, foodName: 'Chicken Dum Biryani', quantitySold: 6, revenue: 1494 },
  ],
  lowStockAlerts: [],
  recentInventoryHistory: [],
};

const sampleOrdersPage: PagedOwnerOrdersResponse = {
  items: [
    {
      id: 901,
      orderNumber: 'FF-20261208-P6TEST1',
      orderStatus: 'CONFIRMED',
      paymentStatus: 'CAPTURED',
      totalAmount: 500,
      itemCount: 2,
      customerInstructions: 'Less spicy',
      createdAt: '2026-12-08T10:00:00Z',
    },
  ],
  page: 0,
  size: 10,
  totalItems: 1,
  totalPages: 1,
};

const sampleOrderDetail: OwnerOrderDetail = {
  id: 901,
  orderNumber: 'FF-20261208-P6TEST1',
  restaurantId: 14,
  restaurantName: 'Chennai Spice House',
  orderStatus: 'ACCEPTED',
  paymentStatus: 'CAPTURED',
  deliveryRecipientName: 'Karthik',
  deliveryPhone: '9876543210',
  deliveryAddressLine: '10 Adyar, Chennai',
  customerInstructions: 'Less spicy',
  itemSubtotalAmount: 500,
  itemDiscountAmount: 0,
  couponDiscountAmount: 0,
  deliveryFeeAmount: 0,
  packagingFeeAmount: 0,
  taxAmount: 0,
  totalAmount: 500,
  createdAt: '2026-12-08T10:00:00Z',
  items: [],
  statusHistory: [
    {
      id: 1,
      fromStatus: 'CONFIRMED',
      toStatus: 'ACCEPTED',
      actorRole: 'RESTAURANT_OWNER',
      createdAt: '2026-12-08T10:02:00Z',
    },
  ],
};

const sampleAnalytics: OwnerAnalyticsResponse = {
  dailySales: 750,
  weeklySales: 1400,
  monthlySales: 1400,
  orderCount: 4,
  averageOrderValue: 350,
  cancelledOrders: 0,
  bestSellingFoods: [
    { foodItemId: 20, foodName: 'Chicken Dum Biryani', quantitySold: 6, revenue: 1494 },
  ],
  leastSellingFoods: [
    { foodItemId: 22, foodName: 'Chicken 65', quantitySold: 1, revenue: 189 },
  ],
  salesTrends: [{ date: '2026-12-08', orderCount: 2, revenue: 750 }],
};

describe('Phase 6 Restaurant Owner Dashboard, Orders & Analytics', () => {
  beforeEach(() => {
    vi.clearAllMocks();
    clearStoredSession();
    saveStoredSession({
      accessToken: 'owner-token',
      refreshToken: 'owner-refresh',
      user: ownerUser,
    });
    vi.mocked(profileService.getMyProfile).mockResolvedValue({
      success: true,
      message: 'ok',
      data: ownerUser,
      timestamp: '2026-12-08T10:00:00Z',
    });
    vi.mocked(restaurantOwnerService.listMyRestaurants).mockResolvedValue({
      success: true,
      message: 'ok',
      data: [sampleRestaurant],
      timestamp: '2026-12-08T10:00:00Z',
    });
    vi.mocked(restaurantOwnerService.getDashboard).mockResolvedValue({
      success: true,
      message: 'ok',
      data: sampleDashboard,
      timestamp: '2026-12-08T10:00:00Z',
    });
    vi.mocked(ownerOrderAnalyticsService.getOverview).mockResolvedValue({
      success: true,
      message: 'ok',
      data: sampleOverview,
      timestamp: '2026-12-08T10:00:00Z',
    });
  });

  it('renders Owner Dashboard with real order KPIs and best-selling dishes', async () => {
    window.history.pushState({}, '', '/restaurant/dashboard');
    render(<App />);

    expect(await screen.findByText('Total Orders')).toBeInTheDocument();
    expect(screen.getByText('Best-Selling Dishes')).toBeInTheDocument();
    expect(screen.getByText('Chicken Dum Biryani')).toBeInTheDocument();
  });

  it('lists owner orders and transitions status to ACCEPTED', async () => {
    vi.mocked(ownerOrderAnalyticsService.listOrders).mockResolvedValue({
      success: true,
      message: 'ok',
      data: sampleOrdersPage,
      timestamp: '2026-12-08T10:00:00Z',
    });
    vi.mocked(ownerOrderAnalyticsService.transitionStatus).mockResolvedValue({
      success: true,
      message: 'Order status updated',
      data: sampleOrderDetail,
      timestamp: '2026-12-08T10:02:00Z',
    });

    window.history.pushState({}, '', '/restaurant/manage/14/orders');
    render(<App />);

    expect(await screen.findByText('#FF-20261208-P6TEST1')).toBeInTheDocument();
    fireEvent.click(screen.getByRole('button', { name: /Accept Order/i }));

    await waitFor(() => {
      expect(ownerOrderAnalyticsService.transitionStatus).toHaveBeenCalledWith(14, 901, {
        targetStatus: 'ACCEPTED',
      });
    });
  });

  it('renders Owner Analytics page with sales trends and dish performance', async () => {
    vi.mocked(ownerOrderAnalyticsService.getAnalytics).mockResolvedValue({
      success: true,
      message: 'ok',
      data: sampleAnalytics,
      timestamp: '2026-12-08T10:00:00Z',
    });

    window.history.pushState({}, '', '/restaurant/manage/14/analytics');
    render(<App />);

    expect(await screen.findByText('Sales Trends')).toBeInTheDocument();
    expect(screen.getByText('Restaurant Analytics')).toBeInTheDocument();
    expect(screen.getByText('2026-12-08')).toBeInTheDocument();
  });
});
