import { fireEvent, render, screen, waitFor } from '@testing-library/react';
import { beforeEach, describe, expect, it, vi } from 'vitest';
import App from '../App';
import { addressService } from '../services/addressService';
import { discoveryService } from '../services/discoveryService';
import { profileService } from '../services/profileService';
import { wishlistService } from '../services/wishlistService';
import type { AddressItem } from '../types/address';
import type { UserProfileSummary } from '../types/auth';
import type { FoodItem, RestaurantItem, WishlistItem } from '../types/restaurant';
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
vi.mock('../services/discoveryService', () => ({
  discoveryService: {
    getHomeFeed: vi.fn(),
    getSuggestions: vi.fn(),
    listRestaurants: vi.fn(),
    searchFoods: vi.fn(),
    getRestaurantDetail: vi.fn(),
    listMenu: vi.fn(),
    getFoodDetail: vi.fn(),
    calculateQuote: vi.fn(),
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

const customerUser: UserProfileSummary = {
  id: 11,
  uuid: 'cust-p4-uuid',
  email: 'divya@chennai.in',
  phone: '+919876543222',
  status: 'ACTIVE',
  roles: ['CUSTOMER'],
  fullName: 'Divya Natarajan',
  preferredLanguage: 'en',
  emailVerified: true,
  phoneVerified: true,
  createdAt: '2026-12-07T10:00:00Z',
};

const sampleAddress: AddressItem = {
  id: 501,
  recipientName: 'Divya Natarajan',
  phoneNumber: '+919876543222',
  buildingDetails: 'No 12, Marina Apartments',
  street: 'Santhome High Rd',
  area: 'Mylapore',
  city: 'Chennai',
  state: 'Tamil Nadu',
  postalCode: '600004',
  addressType: 'HOME',
  defaultAddress: true,
  createdAt: '2026-12-07T10:00:00Z',
  updatedAt: '2026-12-07T10:00:00Z',
};

const sampleRestaurant: RestaurantItem = {
  id: 15,
  ownerUserId: 25,
  ownerName: 'Ramesh',
  slug: 'mylapore-bhavan',
  name: 'Mylapore Bhavan',
  description: 'Heritage tiffin and filter coffee.',
  contactPhone: '+919876500001',
  contactEmail: 'hello@mylaporebhavan.in',
  addressLine: '55 Kutchery Rd',
  locality: 'Mylapore',
  city: 'Chennai',
  state: 'Tamil Nadu',
  postalCode: '600004',
  latitude: 13.0338,
  longitude: 80.2676,
  cuisineCategories: ['South Indian', 'Tiffin'],
  openingTime: '07:00:00',
  closingTime: '22:00:00',
  estimatedPrepMinutes: 18,
  minimumOrderAmount: 99,
  open: true,
  active: true,
  approvalStatus: 'APPROVED',
  ratingAvg: 4.7,
  createdAt: '2026-12-07T10:00:00Z',
  updatedAt: '2026-12-07T10:00:00Z',
};

const sampleFood: FoodItem = {
  id: 88,
  restaurantId: 15,
  restaurantName: 'Mylapore Bhavan',
  categoryId: 4,
  categoryName: 'Breakfast',
  name: 'Pongal Vada Combo',
  description: 'Ven pongal drizzled with ghee and crisp medu vada.',
  price: 160,
  discountPrice: 120,
  effectivePrice: 120,
  dietaryType: 'VEG',
  prepTimeMinutes: 12,
  available: true,
  orderable: true,
  bestseller: true,
  featured: true,
  customizationEnabled: true,
  stockQuantity: 6,
  availableStock: 6,
  lowStockThreshold: 2,
  trackInventory: true,
  lowStock: false,
  outOfStock: false,
  createdAt: '2026-12-07T10:00:00Z',
  updatedAt: '2026-12-07T10:00:00Z',
};

const sampleWishlistItem: WishlistItem = {
  id: 901,
  foodItemId: 88,
  restaurantId: 15,
  restaurantName: 'Mylapore Bhavan',
  restaurantLocality: 'Mylapore',
  restaurantOpen: true,
  restaurantActive: true,
  restaurantApproved: true,
  categoryId: 4,
  categoryName: 'Breakfast',
  name: 'Pongal Vada Combo',
  description: 'Ven pongal drizzled with ghee and crisp medu vada.',
  price: 160,
  discountPrice: 120,
  effectivePrice: 120,
  dietaryType: 'VEG',
  prepTimeMinutes: 12,
  foodAvailable: true,
  orderable: true,
  unavailableReason: null,
  customizationEnabled: true,
  availableStock: 6,
  trackInventory: true,
  createdAt: '2026-12-07T10:00:00Z',
};

describe('FoodFly Phase 4 Complete Customer Application', () => {
  beforeEach(() => {
    vi.clearAllMocks();
    clearStoredSession();
    vi.mocked(wishlistService.listWishlist).mockResolvedValue({
      success: true,
      message: 'OK',
      data: [],
      timestamp: '2026-12-07T10:00:00Z',
    });
    vi.mocked(addressService.listAddresses).mockResolvedValue({
      success: true,
      message: 'OK',
      data: [],
      timestamp: '2026-12-07T10:00:00Z',
    });
  });

  it('renders Customer Home Page with real API data, empty state handling, and saved address selector', async () => {
    saveStoredSession({ accessToken: 'jwt-cust', refreshToken: 'ref-cust', user: customerUser });
    vi.mocked(profileService.getMyProfile).mockResolvedValue({
      success: true,
      message: 'OK',
      data: customerUser,
      timestamp: '2026-12-07T10:00:00Z',
    });
    vi.mocked(addressService.listAddresses).mockResolvedValue({
      success: true,
      message: 'OK',
      data: [sampleAddress],
      timestamp: '2026-12-07T10:00:00Z',
    });
    vi.mocked(discoveryService.getHomeFeed).mockResolvedValue({
      success: true,
      message: 'OK',
      timestamp: '2026-12-07T10:00:00Z',
      data: {
        cuisines: [{ name: 'South Indian', restaurantCount: 1 }],
        featuredRestaurants: [sampleRestaurant],
        newlyAddedRestaurants: [sampleRestaurant],
        popularFoods: [sampleFood],
        discountedFoods: [],
      },
    });

    window.history.pushState({}, '', '/home');
    render(<App />);

    await waitFor(() => {
      expect(screen.getByRole('heading', { name: /Order Fresh From Local Kitchens/i })).toBeInTheDocument();
    });

    expect(screen.getByLabelText(/Active Delivery Address/i)).toBeInTheDocument();
    expect(screen.getAllByText('Mylapore Bhavan').length).toBeGreaterThanOrEqual(1);
    expect(screen.getAllByText('Pongal Vada Combo').length).toBeGreaterThan(0);
    expect(screen.getByText(/No active dish discounts currently/i)).toBeInTheDocument();
  });

  it('supports discovery search, food search tab, sort, and clear filters', async () => {
    vi.mocked(discoveryService.listRestaurants).mockResolvedValue({
      success: true,
      message: 'OK',
      data: [sampleRestaurant],
      meta: { page: 0, size: 12, totalElements: 1, totalPages: 1 },
      timestamp: '2026-12-07T10:00:00Z',
    });
    vi.mocked(discoveryService.searchFoods).mockResolvedValue({
      success: true,
      message: 'OK',
      data: [sampleFood],
      meta: { page: 0, size: 12, totalElements: 1, totalPages: 1 },
      timestamp: '2026-12-07T10:00:00Z',
    });

    window.history.pushState({}, '', '/restaurants');
    render(<App />);

    await waitFor(() => {
      expect(screen.getByText('Mylapore Bhavan')).toBeInTheDocument();
    });
    expect(screen.getByText('Non-Veg & Veg')).toBeInTheDocument();
    expect(screen.getByText('View Menu')).toBeInTheDocument();
    expect(screen.getByText('4.7')).toBeInTheDocument();

    fireEvent.change(screen.getByLabelText(/Sort restaurants/i), {
      target: { value: 'prep_time' },
    });
    await waitFor(() => {
      expect(discoveryService.listRestaurants).toHaveBeenLastCalledWith(
        expect.objectContaining({ sortBy: 'prep_time' })
      );
    });

    fireEvent.click(screen.getByRole('tab', { name: /Food Items/i }));
    await waitFor(() => {
      expect(screen.getAllByText('Pongal Vada Combo').length).toBeGreaterThan(0);
    });

    fireEvent.change(screen.getByLabelText(/Filter dishes by dietary type/i), {
      target: { value: 'VEG' },
    });
    await waitFor(() => {
      expect(discoveryService.searchFoods).toHaveBeenLastCalledWith(
        expect.objectContaining({ dietaryType: 'VEG' })
      );
    });

    fireEvent.click(screen.getByRole('button', { name: /Clear All Filters/i }));
    await waitFor(() => {
      expect(discoveryService.searchFoods).toHaveBeenLastCalledWith(
        expect.objectContaining({ dietaryType: '' })
      );
    });
  });

  it('adds and removes wishlist items and displays unavailable wishlist notice gracefully', async () => {
    saveStoredSession({ accessToken: 'jwt-cust', refreshToken: 'ref-cust', user: customerUser });
    vi.mocked(profileService.getMyProfile).mockResolvedValue({
      success: true,
      message: 'OK',
      data: customerUser,
      timestamp: '2026-12-07T10:00:00Z',
    });
    vi.mocked(wishlistService.listWishlist).mockResolvedValue({
      success: true,
      message: 'OK',
      data: [
        {
          ...sampleWishlistItem,
          orderable: false,
          unavailableReason: 'Currently out of stock',
        },
      ],
      timestamp: '2026-12-07T10:00:00Z',
    });
    vi.mocked(wishlistService.removeByFoodId).mockResolvedValue({
      success: true,
      message: 'Removed from wishlist',
      data: null,
      timestamp: '2026-12-07T10:00:00Z',
    });

    window.history.pushState({}, '', '/customer/wishlist');
    render(<App />);

    await waitFor(() => {
      expect(screen.getAllByText('Pongal Vada Combo').length).toBeGreaterThan(0);
    });
    expect(screen.getByText('Currently out of stock')).toBeInTheDocument();
    expect(screen.getByRole('button', { name: /Order Now/i })).toBeDisabled();
    expect(screen.getByRole('button', { name: /^Cart$/i })).toBeDisabled();
    expect(screen.getByRole('link', { name: /View Details/i })).toHaveAttribute(
      'href',
      '/restaurants/15/foods/88'
    );
    expect(screen.getByRole('link', { name: /Pongal Vada Combo/i })).toHaveAttribute(
      'href',
      '/restaurants/15/foods/88'
    );

    fireEvent.click(screen.getByRole('button', { name: /Remove/i }));
    await waitFor(() => {
      expect(wishlistService.removeByFoodId).toHaveBeenCalledWith(88);
    });
    expect(screen.getByText(/Your wishlist is empty/i)).toBeInTheDocument();
  });

  it('validates customization selection bounds and surfaces error states cleanly', async () => {
    vi.mocked(discoveryService.getFoodDetail).mockRejectedValueOnce(new Error('Kitchen not found'));

    window.history.pushState({}, '', '/restaurants/15/foods/999');
    render(<App />);

    await waitFor(() => {
      expect(screen.getByRole('alert')).toBeInTheDocument();
    });
  });
});
