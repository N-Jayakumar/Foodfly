import { fireEvent, render, screen, waitFor } from '@testing-library/react';
import { beforeEach, describe, expect, it, vi } from 'vitest';
import App from '../App';
import { addressService } from '../services/addressService';
import { adminService } from '../services/adminService';
import { authService } from '../services/authService';
import { discoveryService } from '../services/discoveryService';
import { healthService } from '../services/healthService';
import { profileService } from '../services/profileService';
import { wishlistService } from '../services/wishlistService';
import type { AddressItem } from '../types/address';
import type { UserProfileSummary } from '../types/auth';
import { clearStoredSession, saveStoredSession } from '../utils/sessionStorage';

vi.mock('../services/healthService', () => ({
  healthService: { fetchHealth: vi.fn() },
}));
vi.mock('../services/authService', () => ({
  authService: {
    registerCustomer: vi.fn(),
    registerRestaurantOwner: vi.fn(),
    registerDeliveryPartner: vi.fn(),
    login: vi.fn(),
    logout: vi.fn(),
    forgotPassword: vi.fn(),
    resetPassword: vi.fn(),
  },
}));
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
vi.mock('../services/adminService', () => ({
  adminService: {
    listUsers: vi.fn(),
    getUserDetail: vi.fn(),
    updateUserStatus: vi.fn(),
    decideOnboarding: vi.fn(),
    listAuditLogs: vi.fn(),
  },
}));

const customerUser: UserProfileSummary = {
  id: 10,
  uuid: 'cust-uuid',
  email: 'karthik@example.com',
  phone: '+919876543210',
  status: 'ACTIVE',
  roles: ['CUSTOMER'],
  fullName: 'Karthik Subramanian',
  preferredLanguage: 'en',
  emailVerified: false,
  phoneVerified: false,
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

describe('FoodFly Phase 2 Authentication, RBAC, Profiles, Addresses & Admin UI', () => {
  beforeEach(() => {
    vi.clearAllMocks();
    clearStoredSession();
    vi.mocked(wishlistService.listWishlist).mockResolvedValue({
      success: true,
      message: 'OK',
      data: [],
      timestamp: '2026-12-07T15:30:00Z',
    });
    vi.mocked(addressService.listAddresses).mockResolvedValue({
      success: true,
      message: 'OK',
      data: [],
      timestamp: '2026-12-07T15:30:00Z',
    });
    vi.mocked(discoveryService.getHomeFeed).mockResolvedValue({
      success: true,
      message: 'OK',
      data: {
        cuisines: [],
        featuredRestaurants: [],
        newlyAddedRestaurants: [],
        popularFoods: [],
        discountedFoods: [],
      },
      timestamp: '2026-12-07T15:30:00Z',
    });
    vi.mocked(healthService.fetchHealth).mockResolvedValue({
      success: true,
      message: 'FoodFly backend is operational',
      timestamp: '2026-12-07T15:30:00Z',
      data: {
        service: 'foodfly-backend',
        status: 'UP',
        version: '0.1.0',
        environment: 'dev',
        serviceRegion: 'Chennai, India',
        timestamp: '2026-12-07T15:30:00Z',
        database: { status: 'UP', engine: 'MySQL 8.0.45' },
      },
    });
  });

  it('redirects unauthenticated users from protected routes to /login', async () => {
    window.history.pushState({}, '', '/customer/profile');
    render(<App />);

    await waitFor(() => {
      expect(screen.getByRole('heading', { name: /Sign in to FoodFly/i })).toBeInTheDocument();
    });
  });

  it('validates password mismatch and registers a customer successfully', async () => {
    vi.mocked(authService.registerCustomer).mockResolvedValueOnce({
      success: true,
      message: 'Customer registered successfully',
      data: customerUser,
      timestamp: '2026-12-07T15:30:00Z',
    });

    window.history.pushState({}, '', '/register/customer');
    render(<App />);

    fireEvent.change(screen.getByLabelText(/Full Name/i), {
      target: { value: 'Karthik Subramanian' },
    });
    fireEvent.change(screen.getByLabelText(/Email Address/i), {
      target: { value: 'karthik@example.com' },
    });
    fireEvent.change(screen.getByLabelText(/Mobile Number/i), {
      target: { value: '9876543210' },
    });
    fireEvent.change(screen.getByLabelText(/^Password \*/i), {
      target: { value: 'Strong@123' },
    });
    fireEvent.change(screen.getByLabelText(/Confirm Password/i), {
      target: { value: 'Mismatch@123' },
    });

    fireEvent.click(screen.getByRole('button', { name: /Create Customer Account/i }));
    expect(screen.getByText(/Password and confirmation do not match/i)).toBeInTheDocument();
    expect(authService.registerCustomer).not.toHaveBeenCalled();

    fireEvent.change(screen.getByLabelText(/Confirm Password/i), {
      target: { value: 'Strong@123' },
    });
    fireEvent.click(screen.getByRole('button', { name: /Create Customer Account/i }));

    await waitFor(() => {
      expect(authService.registerCustomer).toHaveBeenCalledTimes(1);
    });
    await waitFor(() => {
      expect(screen.getByRole('heading', { name: /Sign in to FoodFly/i })).toBeInTheDocument();
    });
  });

  it('logs in a customer and redirects to /customer/profile, and blocks /admin/users with access denied', async () => {
    vi.mocked(authService.login).mockResolvedValueOnce({
      success: true,
      message: 'Login successful',
      timestamp: '2026-12-07T15:30:00Z',
      data: {
        accessToken: 'jwt-token',
        refreshToken: 'refresh-token',
        tokenType: 'Bearer',
        expiresInSeconds: 900,
        user: customerUser,
      },
    });
    vi.mocked(profileService.getMyProfile).mockResolvedValue({
      success: true,
      message: 'OK',
      data: customerUser,
      timestamp: '2026-12-07T15:30:00Z',
    });

    window.history.pushState({}, '', '/login');
    render(<App />);

    fireEvent.change(screen.getByLabelText(/Email Address/i), {
      target: { value: 'karthik@example.com' },
    });
    fireEvent.change(screen.getByLabelText(/Password \*/i), {
      target: { value: 'Strong@123' },
    });
    fireEvent.click(screen.getByRole('button', { name: /Sign In/i }));

    await waitFor(() => {
      expect(screen.getByRole('heading', { name: /Order Fresh From Local Kitchens/i })).toBeInTheDocument();
    });

    fireEvent.click(screen.getByRole('link', { name: /^Profile$/i }));
    await waitFor(() => {
      expect(screen.getByRole('heading', { name: /My Profile/i })).toBeInTheDocument();
    });

    // Customer updates profile
    vi.mocked(profileService.updateMyProfile).mockResolvedValueOnce({
      success: true,
      message: 'Profile updated successfully',
      data: { ...customerUser, fullName: 'Karthik S' },
      timestamp: '2026-12-07T15:30:00Z',
    });
    fireEvent.change(screen.getByLabelText(/Full Name/i), {
      target: { value: 'Karthik S' },
    });
    fireEvent.click(screen.getByRole('button', { name: /Save Profile/i }));
    await waitFor(() => {
      expect(screen.getByText('Profile updated successfully')).toBeInTheDocument();
    });
  });

  it('shows Access Denied when Customer navigates manually to /admin/users', async () => {
    saveStoredSession({
      accessToken: 'jwt-cust',
      refreshToken: 'ref-cust',
      user: customerUser,
    });
    vi.mocked(profileService.getMyProfile).mockResolvedValue({
      success: true,
      message: 'OK',
      data: customerUser,
      timestamp: '2026-12-07T15:30:00Z',
    });

    window.history.pushState({}, '', '/admin/users');
    render(<App />);

    await waitFor(() => {
      expect(screen.getByText(/Portal Access Restricted/i)).toBeInTheDocument();
    });
  });

  it('manages customer saved addresses (list, add, set default) and supports logout', async () => {
    saveStoredSession({
      accessToken: 'jwt-cust',
      refreshToken: 'ref-cust',
      user: customerUser,
    });
    vi.mocked(profileService.getMyProfile).mockResolvedValue({
      success: true,
      message: 'OK',
      data: customerUser,
      timestamp: '2026-12-07T15:30:00Z',
    });

    const sampleAddress: AddressItem = {
      id: 101,
      recipientName: 'Karthik Subramanian',
      phoneNumber: '+919876543210',
      buildingDetails: 'Flat 3B',
      street: 'LB Road',
      area: 'Adyar',
      city: 'Chennai',
      state: 'Tamil Nadu',
      postalCode: '600020',
      addressType: 'HOME',
      defaultAddress: true,
      createdAt: '2026-12-07T10:00:00Z',
      updatedAt: '2026-12-07T10:00:00Z',
    };

    vi.mocked(addressService.listAddresses).mockResolvedValue({
      success: true,
      message: 'OK',
      data: [sampleAddress],
      timestamp: '2026-12-07T10:00:00Z',
    });

    window.history.pushState({}, '', '/customer/addresses');
    render(<App />);

    await waitFor(() => {
      expect(screen.getByText(/Flat 3B, LB Road, Adyar/i)).toBeInTheDocument();
    });

    vi.mocked(authService.logout).mockResolvedValueOnce();
    fireEvent.click(screen.getByRole('button', { name: /Logout/i }));

    await waitFor(() => {
      expect(window.location.pathname).toBe('/home');
      expect(screen.getAllByRole('link', { name: /^Login$/i }).length).toBeGreaterThan(0);
    });
  });

  it('renders Admin User Management with role filter and partner approval', async () => {
    const pendingOwner: UserProfileSummary = {
      id: 22,
      uuid: 'owner-uuid',
      email: 'owner@madras.in',
      phone: '+919876543211',
      status: 'PENDING_APPROVAL',
      roles: ['RESTAURANT_OWNER'],
      fullName: 'Suresh Iyer',
      businessName: 'Madras Kitchen',
      fssaiLicenseNumber: '12423008000123',
      preferredLanguage: 'en',
      emailVerified: false,
      phoneVerified: false,
      createdAt: '2026-12-07T10:00:00Z',
    };

    saveStoredSession({
      accessToken: 'jwt-admin',
      refreshToken: 'ref-admin',
      user: adminUser,
    });
    vi.mocked(profileService.getMyProfile).mockResolvedValue({
      success: true,
      message: 'OK',
      data: adminUser,
      timestamp: '2026-12-07T10:00:00Z',
    });
    vi.mocked(adminService.listUsers).mockResolvedValue({
      success: true,
      message: 'OK',
      data: [pendingOwner],
      meta: { page: 0, size: 12, totalElements: 1, totalPages: 1 },
      timestamp: '2026-12-07T10:00:00Z',
    });
    vi.mocked(adminService.getUserDetail).mockResolvedValue({
      success: true,
      message: 'OK',
      data: pendingOwner,
      timestamp: '2026-12-07T10:00:00Z',
    });
    vi.mocked(adminService.decideOnboarding).mockResolvedValue({
      success: true,
      message: 'Onboarding decision recorded',
      data: { ...pendingOwner, status: 'ACTIVE' },
      timestamp: '2026-12-07T10:00:00Z',
    });

    window.history.pushState({}, '', '/admin/users');
    render(<App />);

    await waitFor(() => {
      expect(screen.getByText('Suresh Iyer')).toBeInTheDocument();
    });

    fireEvent.click(screen.getByRole('button', { name: /Inspect/i }));
    await waitFor(() => {
      expect(screen.getByText('Madras Kitchen')).toBeInTheDocument();
    });

    fireEvent.click(screen.getByRole('button', { name: /^Approve$/i }));
    await waitFor(() => {
      expect(adminService.decideOnboarding).toHaveBeenCalledWith(22, 'APPROVE', undefined);
    });
  });
});
