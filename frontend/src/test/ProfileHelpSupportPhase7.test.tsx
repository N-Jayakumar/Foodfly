import { fireEvent, render, screen, waitFor } from '@testing-library/react';
import { MemoryRouter } from 'react-router-dom';
import { beforeEach, describe, expect, it, vi } from 'vitest';
import { CustomerAddressesPage } from '../pages/CustomerAddressesPage';
import { CustomerProfilePage } from '../pages/CustomerProfilePage';
import { CustomerSupportPage } from '../pages/CustomerSupportPage';
import { addressService } from '../services/addressService';
import { loyaltyService } from '../services/loyaltyService';
import { orderService } from '../services/orderService';
import { phase10Service } from '../services/phase10Service';
import { profileService } from '../services/profileService';

const mockLogout = vi.fn().mockResolvedValue(undefined);
const mockSetUserSummary = vi.fn();
const mockRefreshAddresses = vi.fn().mockResolvedValue(undefined);

vi.mock('../context/AuthContext', () => ({
  useAuth: () => ({
    user: {
      id: 1,
      email: 'customer@foodfly.in',
      fullName: 'Rahul Kumar',
      phone: '+919876543210',
      roles: ['CUSTOMER'],
      status: 'ACTIVE',
      preferredLanguage: 'en',
    },
    logout: mockLogout,
    setUserSummary: mockSetUserSummary,
  }),
}));

vi.mock('../context/CustomerContext', () => ({
  useCustomer: () => ({
    refreshAddresses: mockRefreshAddresses,
  }),
}));

vi.mock('../services/loyaltyService', () => ({
  loyaltyService: {
    getCustomerRewards: vi.fn(),
  },
}));

vi.mock('../services/profileService', () => ({
  profileService: {
    updateMyProfile: vi.fn(),
    changePassword: vi.fn(),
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

vi.mock('../services/phase10Service', () => ({
  phase10Service: {
    listMySupportTickets: vi.fn(),
    createSupportTicket: vi.fn(),
    listMyRefunds: vi.fn(),
  },
}));

vi.mock('../services/orderService', () => ({
  orderService: {
    listMyOrders: vi.fn(),
  },
}));

describe('Phase 7 Customer Profile, Address Book, Help & Support', () => {
  beforeEach(() => {
    vi.clearAllMocks();
  });

  it('updates profile, validates password change, and logs out from CustomerProfilePage', async () => {
    vi.mocked(loyaltyService.getCustomerRewards).mockResolvedValue({
      success: true,
      message: 'ok',
      timestamp: new Date().toISOString(),
      data: {
        pointsBalance: 120,
        lifetimePoints: 120,
        tier: 'BRONZE',
        pointsValueInr: 120,
        config: {
          pointsPer100Inr: 10,
          redeemValuePaisePerPoint: 100,
          minRedeemPoints: 50,
          active: true,
        },
        transactions: [],
      },
    });
    vi.mocked(profileService.updateMyProfile).mockResolvedValueOnce({
      success: true,
      message: 'Profile updated',
      timestamp: new Date().toISOString(),
      data: {
        id: 1,
        uuid: 'uuid-1',
        email: 'customer@foodfly.in',
        fullName: 'Rahul Updated',
        phone: '+919876543210',
        roles: ['CUSTOMER'],
        status: 'ACTIVE',
        preferredLanguage: 'en',
        emailVerified: true,
        phoneVerified: true,
        createdAt: new Date().toISOString(),
      },
    });
    vi.mocked(profileService.changePassword).mockResolvedValueOnce({
      success: true,
      message: 'Password updated successfully.',
      timestamp: new Date().toISOString(),
      data: null,
    });

    render(
      <MemoryRouter>
        <CustomerProfilePage />
      </MemoryRouter>
    );

    expect(await screen.findByText(/120 Reward Points/i)).toBeInTheDocument();
    expect(screen.getByRole('link', { name: /Help & Support/i })).toHaveAttribute(
      'href',
      '/customer/support'
    );

    fireEvent.change(screen.getByLabelText(/Full Name/i), { target: { value: 'Rahul Updated' } });
    fireEvent.click(screen.getByRole('button', { name: /Save Profile/i }));
    await waitFor(() => {
      expect(profileService.updateMyProfile).toHaveBeenCalledWith(
        expect.objectContaining({ fullName: 'Rahul Updated' })
      );
    });

    // Password mismatch shows error and does not call API
    fireEvent.change(screen.getByLabelText(/Current Password/i), { target: { value: 'OldPass@123' } });
    fireEvent.change(screen.getByLabelText(/^New Password/i), { target: { value: 'NewPass@123' } });
    fireEvent.change(screen.getByLabelText(/Confirm New Password/i), { target: { value: 'Mismatch@123' } });
    fireEvent.click(screen.getByRole('button', { name: /Update Password/i }));
    expect(screen.getByText(/do not match/i)).toBeInTheDocument();
    expect(profileService.changePassword).not.toHaveBeenCalled();

    // Matching password submits
    fireEvent.change(screen.getByLabelText(/Confirm New Password/i), { target: { value: 'NewPass@123' } });
    fireEvent.click(screen.getByRole('button', { name: /Update Password/i }));
    await waitFor(() => {
      expect(profileService.changePassword).toHaveBeenCalledWith({
        currentPassword: 'OldPass@123',
        newPassword: 'NewPass@123',
      });
    });

    fireEvent.click(screen.getByRole('button', { name: /Logout/i }));
    await waitFor(() => {
      expect(mockLogout).toHaveBeenCalledTimes(1);
    });
  });

  it('requires confirmation before deleting an address in CustomerAddressesPage', async () => {
    vi.mocked(addressService.listAddresses).mockResolvedValue({
      success: true,
      message: 'ok',
      timestamp: new Date().toISOString(),
      data: [
        {
          id: 55,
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
          createdAt: new Date().toISOString(),
          updatedAt: new Date().toISOString(),
        },
      ],
    });
    vi.mocked(addressService.deleteAddress).mockResolvedValueOnce({
      success: true,
      message: 'Deleted',
      timestamp: new Date().toISOString(),
      data: null,
    });

    render(
      <MemoryRouter>
        <CustomerAddressesPage />
      </MemoryRouter>
    );

    expect(await screen.findByText(/Flat 4B/)).toBeInTheDocument();
    fireEvent.click(screen.getByRole('button', { name: /Delete address Flat 4B/i }));
    expect(addressService.deleteAddress).not.toHaveBeenCalled();

    fireEvent.click(screen.getByRole('button', { name: 'Confirm' }));
    await waitFor(() => {
      expect(addressService.deleteAddress).toHaveBeenCalledWith(55);
    });
  });

  it('renders Help Center FAQs, submits support ticket with category and order reference, and lists tickets', async () => {
    vi.mocked(phase10Service.listMySupportTickets).mockResolvedValue({
      success: true,
      message: 'ok',
      timestamp: new Date().toISOString(),
      data: [
        {
          id: 1,
          userId: 1,
          ticketNumber: 'TKT-101',
          userEmail: 'customer@foodfly.in',
          orderNumber: 'FF-2026-101',
          category: 'PAYMENT_COD',
          priority: 'MEDIUM',
          status: 'OPEN',
          subject: 'COD change issue',
          description: 'Need receipt update for COD order.',
          createdAt: new Date().toISOString(),
        },
      ],
    });
    vi.mocked(phase10Service.listMyRefunds).mockResolvedValue({
      success: true,
      message: 'ok',
      timestamp: new Date().toISOString(),
      data: [],
    });
    vi.mocked(orderService.listMyOrders).mockResolvedValue({
      success: true,
      message: 'ok',
      timestamp: new Date().toISOString(),
      data: [
        {
          id: 101,
          orderNumber: 'FF-2026-101',
          restaurantId: 1,
          restaurantName: 'Chennai Spice House',
          restaurantLocality: 'Adyar',
          orderStatus: 'DELIVERED',
          paymentStatus: 'PAID',
          paymentMethod: 'COD',
          totalAmount: 300,
          itemCount: 1,
          createdAt: new Date().toISOString(),
        },
      ],
    });
    vi.mocked(phase10Service.createSupportTicket).mockResolvedValueOnce({
      success: true,
      message: 'created',
      timestamp: new Date().toISOString(),
      data: {
        id: 2,
        userId: 1,
        ticketNumber: 'TKT-102',
        userEmail: 'customer@foodfly.in',
        category: 'PAYMENT_COD',
        priority: 'MEDIUM',
        status: 'OPEN',
        subject: 'Invoice needed',
        description: 'Please send me the invoice for order 101.',
        createdAt: new Date().toISOString(),
      },
    });

    render(
      <MemoryRouter>
        <CustomerSupportPage />
      </MemoryRouter>
    );

    expect(await screen.findByText(/Frequently Asked Questions/i)).toBeInTheDocument();
    expect(screen.getByText(/How does Cash on Delivery \(COD\) work\?/i)).toBeInTheDocument();
    expect(screen.getByText(/TKT-101/)).toBeInTheDocument();

    fireEvent.change(screen.getByLabelText(/Issue Category/i), { target: { value: 'PAYMENT_COD' } });
    fireEvent.change(screen.getByLabelText(/Order Reference/i), { target: { value: '101' } });
    fireEvent.change(screen.getByLabelText(/Subject/i), { target: { value: 'Invoice needed' } });
    fireEvent.change(screen.getByLabelText(/Description/i), {
      target: { value: 'Please send me the invoice for order 101.' },
    });
    fireEvent.click(screen.getByRole('button', { name: /Submit Ticket/i }));

    await waitFor(() => {
      expect(phase10Service.createSupportTicket).toHaveBeenCalledWith({
        orderId: 101,
        subject: 'Invoice needed',
        description: 'Please send me the invoice for order 101.',
        category: 'PAYMENT_COD',
        priority: 'MEDIUM',
      });
    });
  });
});
