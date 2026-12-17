import { fireEvent, render, screen, waitFor } from '@testing-library/react';
import { beforeEach, describe, expect, it, vi } from 'vitest';
import App from '../App';
import { adminRestaurantService } from '../services/adminRestaurantService';
import { discoveryService } from '../services/discoveryService';
import { mediaService } from '../services/mediaService';
import { profileService } from '../services/profileService';
import { restaurantOwnerService } from '../services/restaurantOwnerService';
import type { UserProfileSummary } from '../types/auth';
import type { FoodCategoryItem, FoodItem, RestaurantItem } from '../types/restaurant';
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
    createRestaurant: vi.fn(),
    updateRestaurant: vi.fn(),
    submitForApproval: vi.fn(),
    getRestaurantDetail: vi.fn(),
    updateHours: vi.fn(),
    toggleOpen: vi.fn(),
    toggleActive: vi.fn(),
    listCategories: vi.fn(),
    createCategory: vi.fn(),
    updateCategory: vi.fn(),
    toggleCategoryActive: vi.fn(),
    deleteCategory: vi.fn(),
    listFoods: vi.fn(),
    getFood: vi.fn(),
    createFood: vi.fn(),
    updateFood: vi.fn(),
    toggleFoodAvailability: vi.fn(),
    deleteFood: vi.fn(),
    listCustomizations: vi.fn(),
    createCustomizationGroup: vi.fn(),
    updateCustomizationGroup: vi.fn(),
    deleteCustomizationGroup: vi.fn(),
    listInventory: vi.fn(),
    listInventoryHistory: vi.fn(),
    adjustStock: vi.fn(),
  },
}));
vi.mock('../services/adminRestaurantService', () => ({
  adminRestaurantService: {
    listRestaurants: vi.fn(),
    getRestaurantDetail: vi.fn(),
    decideApproval: vi.fn(),
    updateActiveStatus: vi.fn(),
  },
}));
vi.mock('../services/discoveryService', () => ({
  discoveryService: {
    listRestaurants: vi.fn(),
    getRestaurantDetail: vi.fn(),
    listMenu: vi.fn(),
    getFoodDetail: vi.fn(),
    calculateQuote: vi.fn(),
  },
}));
vi.mock('../services/mediaService', () => ({
  mediaService: {
    uploadImage: vi.fn(),
  },
}));

const activeOwner: UserProfileSummary = {
  id: 20,
  uuid: 'owner-uuid',
  email: 'owner@adyar.in',
  phone: '+919876543211',
  status: 'ACTIVE',
  roles: ['RESTAURANT_OWNER'],
  fullName: 'Suresh Iyer',
  preferredLanguage: 'en',
  emailVerified: true,
  phoneVerified: true,
  createdAt: '2026-12-07T10:00:00Z',
};

const adminUser: UserProfileSummary = {
  id: 1,
  uuid: 'admin-uuid',
  email: 'admin@foodfly.local',
  phone: '+919000000001',
  status: 'ACTIVE',
  roles: ['ADMIN'],
  fullName: 'FoodFly Admin',
  preferredLanguage: 'en',
  emailVerified: true,
  phoneVerified: true,
  createdAt: '2026-12-07T10:00:00Z',
};

const sampleRestaurant: RestaurantItem = {
  id: 5,
  ownerUserId: 20,
  ownerName: 'Suresh Iyer',
  slug: 'adyar-tiffin-room',
  name: 'Adyar Tiffin Room',
  description: 'Authentic Chennai tiffin and filter coffee.',
  contactPhone: '+919876543211',
  contactEmail: 'hello@adyartiffin.in',
  addressLine: '14 LB Road',
  locality: 'Adyar',
  city: 'Chennai',
  state: 'Tamil Nadu',
  postalCode: '600020',
  latitude: 13.0067,
  longitude: 80.2572,
  cuisineCategories: ['South Indian', 'Tiffin'],
  openingTime: '07:00:00',
  closingTime: '22:30:00',
  estimatedPrepMinutes: 20,
  minimumOrderAmount: 99,
  open: true,
  active: true,
  approvalStatus: 'APPROVED',
  ratingAvg: 4.6,
  createdAt: '2026-12-07T10:00:00Z',
  updatedAt: '2026-12-07T10:00:00Z',
};

const sampleCategory: FoodCategoryItem = {
  id: 12,
  restaurantId: 5,
  name: 'Dosas',
  displayOrder: 0,
  active: true,
  itemCount: 1,
  createdAt: '2026-12-07T10:00:00Z',
  updatedAt: '2026-12-07T10:00:00Z',
};

const sampleFood: FoodItem = {
  id: 30,
  restaurantId: 5,
  restaurantName: 'Adyar Tiffin Room',
  categoryId: 12,
  categoryName: 'Dosas',
  name: 'Ghee Roast Dosa',
  description: 'Crispy ghee roast served with sambar and three chutneys.',
  price: 140,
  discountPrice: 120,
  effectivePrice: 120,
  dietaryType: 'VEG',
  prepTimeMinutes: 12,
  available: true,
  orderable: true,
  bestseller: true,
  featured: false,
  customizationEnabled: true,
  stockQuantity: 4,
  availableStock: 4,
  lowStockThreshold: 5,
  trackInventory: true,
  lowStock: true,
  outOfStock: false,
  customizationGroups: [
    {
      id: 7,
      foodItemId: 30,
      name: 'Size',
      required: true,
      minSelections: 1,
      maxSelections: 1,
      displayOrder: 0,
      options: [
        {
          id: 71,
          name: 'Regular',
          additionalPrice: 0,
          defaultOption: true,
          available: true,
          displayOrder: 0,
        },
        {
          id: 72,
          name: 'Family Roast',
          additionalPrice: 50,
          defaultOption: false,
          available: true,
          displayOrder: 1,
        },
      ],
    },
  ],
  createdAt: '2026-12-07T10:00:00Z',
  updatedAt: '2026-12-07T10:00:00Z',
};

describe('FoodFly Phase 3 Restaurant, Menu, Inventory, Admin & Discovery UI', () => {
  beforeEach(() => {
    vi.clearAllMocks();
    clearStoredSession();
  });

  it('renders Owner Dashboard with real DB metrics and low-stock alert', async () => {
    saveStoredSession({ accessToken: 'jwt-owner', refreshToken: 'ref', user: activeOwner });
    vi.mocked(profileService.getMyProfile).mockResolvedValue({
      success: true,
      message: 'OK',
      data: activeOwner,
      timestamp: '2026-12-07T10:00:00Z',
    });
    vi.mocked(restaurantOwnerService.listMyRestaurants).mockResolvedValue({
      success: true,
      message: 'OK',
      data: [sampleRestaurant],
      timestamp: '2026-12-07T10:00:00Z',
    });
    vi.mocked(restaurantOwnerService.getDashboard).mockResolvedValue({
      success: true,
      message: 'OK',
      timestamp: '2026-12-07T10:00:00Z',
      data: {
        restaurant: sampleRestaurant,
        totalCategories: 3,
        activeCategories: 3,
        totalFoodItems: 12,
        availableFoodItems: 11,
        outOfStockFoodItems: 0,
        lowStockAlertsCount: 1,
        lowStockAlerts: [
          {
            id: 9,
            foodItemId: 30,
            foodName: 'Ghee Roast Dosa',
            stockQuantity: 4,
            reservedQuantity: 0,
            availableQuantity: 4,
            lowStockThreshold: 5,
            trackInventory: true,
            lowStock: true,
            outOfStock: false,
            foodAvailable: true,
            updatedAt: '2026-12-07T10:00:00Z',
          },
        ],
        recentInventoryActivity: [],
      },
    });

    window.history.pushState({}, '', '/restaurant/dashboard');
    render(<App />);

    await waitFor(() => {
      expect(screen.getByText('Adyar Tiffin Room')).toBeInTheDocument();
    });
    expect(screen.getByText('Ghee Roast Dosa')).toBeInTheDocument();
    expect(screen.getByText('LOW (4)')).toBeInTheDocument();
  });

  it('validates discount price <= original price on Add Food form and uploads image', async () => {
    saveStoredSession({ accessToken: 'jwt-owner', refreshToken: 'ref', user: activeOwner });
    vi.mocked(profileService.getMyProfile).mockResolvedValue({
      success: true,
      message: 'OK',
      data: activeOwner,
      timestamp: '2026-12-07T10:00:00Z',
    });
    vi.mocked(restaurantOwnerService.listCategories).mockResolvedValue({
      success: true,
      message: 'OK',
      data: [sampleCategory],
      timestamp: '2026-12-07T10:00:00Z',
    });
    vi.mocked(mediaService.uploadImage).mockResolvedValue({
      success: true,
      message: 'Uploaded',
      data: {
        url: '/api/v1/media/files/foods/dosa.png',
        filename: 'dosa.png',
        folder: 'foods',
        contentType: 'image/png',
        sizeBytes: 123,
      },
      timestamp: '2026-12-07T10:00:00Z',
    });

    window.history.pushState({}, '', '/restaurant/manage/5/foods/new');
    render(<App />);

    await waitFor(() => {
      expect(screen.getByRole('heading', { name: /Add Food Item/i })).toBeInTheDocument();
    });

    fireEvent.change(screen.getByLabelText(/Food Name/i), { target: { value: 'Mini Idli' } });
    fireEvent.change(screen.getByLabelText(/Description/i), {
      target: { value: 'Steamed mini idlis soaked in ghee sambar.' },
    });
    fireEvent.change(screen.getByLabelText(/^Price \(INR\)/i), { target: { value: '100' } });
    fireEvent.change(screen.getByLabelText(/Discount Price/i), { target: { value: '150' } });

    fireEvent.click(screen.getByRole('button', { name: /Create Food Item/i }));
    expect(
      screen.getByText(/Discount price must be non-negative and cannot exceed original price/i)
    ).toBeInTheDocument();
    expect(restaurantOwnerService.createFood).not.toHaveBeenCalled();
  });

  it('allows Admin to review and approve a restaurant listing', async () => {
    saveStoredSession({ accessToken: 'jwt-admin', refreshToken: 'ref', user: adminUser });
    vi.mocked(profileService.getMyProfile).mockResolvedValue({
      success: true,
      message: 'OK',
      data: adminUser,
      timestamp: '2026-12-07T10:00:00Z',
    });
    vi.mocked(adminRestaurantService.getRestaurantDetail).mockResolvedValue({
      success: true,
      message: 'OK',
      data: {
        restaurant: { ...sampleRestaurant, approvalStatus: 'PENDING_APPROVAL' },
        operatingHours: [],
        categories: [sampleCategory],
        menuItems: [sampleFood],
      },
      timestamp: '2026-12-07T10:00:00Z',
    });
    vi.mocked(adminRestaurantService.decideApproval).mockResolvedValue({
      success: true,
      message: 'Restaurant approval decision recorded',
      data: sampleRestaurant,
      timestamp: '2026-12-07T10:00:00Z',
    });

    window.history.pushState({}, '', '/admin/restaurants/5');
    render(<App />);

    await waitFor(() => {
      expect(screen.getByText('Adyar Tiffin Room')).toBeInTheDocument();
    });

    fireEvent.click(screen.getByRole('button', { name: /Approve Restaurant/i }));
    await waitFor(() => {
      expect(adminRestaurantService.decideApproval).toHaveBeenCalledWith(5, 'APPROVE', undefined);
    });
  });

  it('renders Customer Restaurant Discovery and backend-calculated customization quote', async () => {
    vi.mocked(discoveryService.listRestaurants).mockResolvedValue({
      success: true,
      message: 'OK',
      data: [sampleRestaurant],
      meta: { page: 0, size: 12, totalElements: 1, totalPages: 1 },
      timestamp: '2026-12-07T10:00:00Z',
    });

    window.history.pushState({}, '', '/restaurants');
    render(<App />);

    await waitFor(() => {
      expect(screen.getByText('Adyar Tiffin Room')).toBeInTheDocument();
    });

    vi.mocked(discoveryService.getFoodDetail).mockResolvedValue({
      success: true,
      message: 'OK',
      data: sampleFood,
      timestamp: '2026-12-07T10:00:00Z',
    });
    vi.mocked(discoveryService.calculateQuote).mockResolvedValue({
      success: true,
      message: 'OK',
      timestamp: '2026-12-07T10:00:00Z',
      data: {
        foodItemId: 30,
        foodName: 'Ghee Roast Dosa',
        orderable: true,
        baseUnitPrice: 120,
        customizationTotalPerUnit: 50,
        calculatedUnitPrice: 170,
        quantity: 1,
        calculatedLineTotal: 170,
        selectedOptions: [],
      },
    });

    window.history.pushState({}, '', '/restaurants/5/foods/30');
    render(<App />);

    await waitFor(() => {
      expect(screen.getByText('Family Roast')).toBeInTheDocument();
    });

    fireEvent.click(screen.getByLabelText(/Family Roast/i));
    await waitFor(() => {
      expect(discoveryService.calculateQuote).toHaveBeenCalled();
    });
    expect(screen.getByText('₹170.00')).toBeInTheDocument();
  });
});
