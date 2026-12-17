import { fireEvent, render, screen, waitFor } from '@testing-library/react';
import { beforeEach, describe, expect, it, vi } from 'vitest';
import App from '../App';
import { deliveryPartnerService } from '../services/deliveryPartnerService';
import { profileService } from '../services/profileService';
import type { UserProfileSummary } from '../types/auth';
import type {
  DeliveryAssignmentView,
  DeliveryDashboardResponse,
  DeliveryEarningsSummaryResponse,
} from '../types/phase7';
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

vi.mock('../services/deliveryPartnerService', () => ({
  deliveryPartnerService: {
    getDashboard: vi.fn(),
    updateAvailability: vi.fn(),
    listAssignments: vi.fn(),
    acceptAssignment: vi.fn(),
    rejectAssignment: vi.fn(),
    markPickedUp: vi.fn(),
    markDelivered: vi.fn(),
    markFailed: vi.fn(),
    markCancelled: vi.fn(),
    getHistory: vi.fn(),
    getEarnings: vi.fn(),
  },
}));

const partnerUser: UserProfileSummary = {
  id: 31,
  uuid: 'partner-p7-uuid',
  email: 'arjun.rider@foodfly.in',
  phone: '+919840099887',
  status: 'ACTIVE',
  roles: ['DELIVERY_PARTNER'],
  fullName: 'Arjun Kumar',
  preferredLanguage: 'en',
  vehicleType: 'Scooter',
  vehicleNumber: 'TN09AB1234',
  drivingLicenseNumber: 'TN09DL2026',
  emailVerified: true,
  phoneVerified: true,
  createdAt: '2026-12-08T08:00:00Z',
};

const offerAssignment: DeliveryAssignmentView = {
  id: 501,
  orderId: 901,
  orderNumber: 'FF-2026-0901',
  orderStatus: 'READY_FOR_PICKUP',
  status: 'ASSIGNED',
  restaurantName: 'Chennai Spice House',
  restaurantLocality: 'Adyar',
  restaurantPickupAddress: '10 Lattice Bridge Rd, Adyar, Chennai',
  customerRecipientName: 'Hidden until accepted',
  customerPhone: 'Hidden',
  customerDeliveryAddress: 'Hidden until accepted',
  estimatedPayoutAmount: 48,
  estimatedMinutes: 20,
  createdAt: '2026-12-08T10:00:00Z',
  items: [],
};

const acceptedAssignment: DeliveryAssignmentView = {
  ...offerAssignment,
  status: 'ACCEPTED',
  customerRecipientName: 'Priya Raman',
  customerPhone: '9840011223',
  customerDeliveryAddress: '18 Boat Club Rd, RA Puram, Chennai',
  items: [{ foodName: 'Chicken Dum Biryani', quantity: 2 }],
};

const pickedUpAssignment: DeliveryAssignmentView = {
  ...acceptedAssignment,
  status: 'PICKED_UP',
  orderStatus: 'OUT_FOR_DELIVERY',
  pickedUpAt: '2026-12-08T10:15:00Z',
};

const deliveredAssignment: DeliveryAssignmentView = {
  ...pickedUpAssignment,
  status: 'DELIVERED',
  orderStatus: 'DELIVERED',
  deliveredAt: '2026-12-08T10:35:00Z',
};

const dashboardWithOffer: DeliveryDashboardResponse = {
  availabilityStatus: 'ONLINE',
  newAssignmentsCount: 1,
  activeDeliveriesCount: 0,
  completedDeliveriesCount: 3,
  cancelledDeliveriesCount: 0,
  todaysEarnings: 150,
  totalEarnings: 1450,
  activeAssignment: null,
  newAssignments: [offerAssignment],
};

const dashboardWithAccepted: DeliveryDashboardResponse = {
  ...dashboardWithOffer,
  availabilityStatus: 'BUSY',
  newAssignmentsCount: 0,
  activeDeliveriesCount: 1,
  activeAssignment: acceptedAssignment,
  newAssignments: [],
};

const dashboardWithPickedUp: DeliveryDashboardResponse = {
  ...dashboardWithAccepted,
  activeAssignment: pickedUpAssignment,
};

const earningsSummary: DeliveryEarningsSummaryResponse = {
  dailyEarnings: 198,
  weeklyEarnings: 620,
  monthlyEarnings: 1498,
  totalEarnings: 1498,
  completedDeliveriesCount: 4,
  transactions: [
    {
      id: 801,
      orderId: 901,
      orderNumber: 'FF-2026-0901',
      restaurantName: 'Chennai Spice House',
      payoutAmount: 48,
      earnedAt: '2026-12-08T10:35:00Z',
      notes: 'Delivery payout',
    },
  ],
};

const ok = <T,>(data: T) => ({
  success: true,
  message: 'ok',
  data,
  timestamp: '2026-12-08T10:00:00Z',
});

describe('Phase 7 Delivery Partner Dashboard Flows', () => {
  beforeEach(() => {
    clearStoredSession();
    vi.clearAllMocks();
    saveStoredSession({
      accessToken: 'p7-access',
      refreshToken: 'p7-refresh',
      user: partnerUser,
    });
    vi.mocked(profileService.getMyProfile).mockResolvedValue(ok(partnerUser));
  });

  it('loads dashboard KPIs, toggles availability, and accepts an offer', async () => {
    vi.mocked(deliveryPartnerService.getDashboard)
      .mockResolvedValueOnce(ok(dashboardWithOffer))
      .mockResolvedValueOnce(ok({ ...dashboardWithOffer, availabilityStatus: 'OFFLINE' }))
      .mockResolvedValueOnce(ok(dashboardWithAccepted));

    vi.mocked(deliveryPartnerService.updateAvailability).mockResolvedValue(
      ok({ availabilityStatus: 'OFFLINE' })
    );
    vi.mocked(deliveryPartnerService.acceptAssignment).mockResolvedValue(ok(acceptedAssignment));

    window.history.pushState({}, '', '/delivery/dashboard');
    render(<App />);

    expect(await screen.findByText('Delivery Partner Dashboard', {}, { timeout: 5000 })).toBeInTheDocument();
    expect(await screen.findByText('FF-2026-0901')).toBeInTheDocument();
    expect(screen.getByText('Drop-off: Hidden until accepted')).toBeInTheDocument();

    fireEvent.click(screen.getByRole('button', { name: 'Go Offline' }));
    await waitFor(() => {
      expect(deliveryPartnerService.updateAvailability).toHaveBeenCalledWith('OFFLINE');
    });

    fireEvent.click(screen.getByRole('button', { name: 'Accept Offer' }));
    await waitFor(() => {
      expect(deliveryPartnerService.acceptAssignment).toHaveBeenCalledWith(501);
    });
    expect(await screen.findByText('Priya Raman')).toBeInTheDocument();
  });

  it('completes pickup and deliver lifecycle on active assignment', async () => {
    vi.mocked(deliveryPartnerService.getDashboard)
      .mockResolvedValueOnce(ok(dashboardWithAccepted))
      .mockResolvedValueOnce(ok(dashboardWithPickedUp))
      .mockResolvedValueOnce(
        ok({ ...dashboardWithOffer, completedDeliveriesCount: 4, newAssignments: [], newAssignmentsCount: 0 })
      );

    vi.mocked(deliveryPartnerService.markPickedUp).mockResolvedValue(ok(pickedUpAssignment));
    vi.mocked(deliveryPartnerService.markDelivered).mockResolvedValue(ok(deliveredAssignment));

    window.history.pushState({}, '', '/delivery/dashboard');
    render(<App />);

    const pickupBtn = await screen.findByRole('button', { name: 'Confirm Pickup' }, { timeout: 5000 });
    fireEvent.click(pickupBtn);
    await waitFor(() => {
      expect(deliveryPartnerService.markPickedUp).toHaveBeenCalledWith(501);
    });

    const deliverBtn = await screen.findByRole('button', { name: 'Mark Delivered' });
    fireEvent.click(deliverBtn);
    await waitFor(() => {
      expect(deliveryPartnerService.markDelivered).toHaveBeenCalledWith(501, 'Delivered to customer');
    });
  });

  it('renders delivery history and earnings ledger pages', async () => {
    vi.mocked(deliveryPartnerService.getHistory).mockResolvedValue(ok([deliveredAssignment]));
    vi.mocked(deliveryPartnerService.getEarnings).mockResolvedValue(ok(earningsSummary));

    window.history.pushState({}, '', '/delivery/history');
    const { unmount } = render(<App />);
    expect(await screen.findByText('Delivery History')).toBeInTheDocument();
    expect(await screen.findByText('FF-2026-0901')).toBeInTheDocument();
    expect(screen.getByText('DELIVERED')).toBeInTheDocument();
    unmount();

    window.history.pushState({}, '', '/delivery/earnings');
    render(<App />);
    expect(await screen.findByText('Earnings & Payout Ledger')).toBeInTheDocument();
    expect(await screen.findByText('₹198.00')).toBeInTheDocument();
    expect(screen.getByText('FF-2026-0901')).toBeInTheDocument();
  });
});
