import { fireEvent, render, screen, waitFor } from '@testing-library/react';
import { beforeEach, describe, expect, it, vi } from 'vitest';
import App from '../App';
import { adminPortalService } from '../services/adminPortalService';
import { adminService } from '../services/adminService';
import { profileService } from '../services/profileService';
import type { UserProfileSummary } from '../types/auth';
import type {
  AdminAnalyticsResponse,
  AdminCouponView,
  AdminDeliveryPartnerView,
  AdminOrderDetailView,
  AdminOverviewResponse,
  AdminPaymentView,
  AdminRefundView,
  AdminSupportTicketView,
  PagedAdminOrdersResponse,
} from '../types/phase8';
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

vi.mock('../services/adminPortalService', () => ({
  adminPortalService: {
    getOverview: vi.fn(),
    listDeliveryPartners: vi.fn(),
    listOrders: vi.fn(),
    getOrderDetail: vi.fn(),
    listPayments: vi.fn(),
    listRefunds: vi.fn(),
    createRefund: vi.fn(),
    decideRefund: vi.fn(),
    listCoupons: vi.fn(),
    createCoupon: vi.fn(),
    updateCoupon: vi.fn(),
    updateCouponStatus: vi.fn(),
    listSupportTickets: vi.fn(),
    updateSupportTicket: vi.fn(),
    getAnalytics: vi.fn(),
  },
}));

vi.mock('../services/adminService', () => ({
  adminService: {
    listUsers: vi.fn(),
    getUser: vi.fn(),
    updateUserStatus: vi.fn(),
    decideOnboarding: vi.fn(),
    listAuditLogs: vi.fn(),
  },
}));

const adminUser: UserProfileSummary = {
  id: 1,
  uuid: 'admin-p8-uuid',
  email: 'admin@foodfly.in',
  phone: '+919840000001',
  status: 'ACTIVE',
  roles: ['ADMIN'],
  fullName: 'FoodFly Admin',
  preferredLanguage: 'en',
  emailVerified: true,
  phoneVerified: true,
  createdAt: '2026-12-08T08:00:00Z',
};

const ok = <T,>(data: T) => ({
  success: true,
  message: 'ok',
  data,
  timestamp: '2026-12-09T08:00:00Z',
});

const overviewData: AdminOverviewResponse = {
  totalCustomers: 42,
  activeRestaurants: 5,
  pendingRestaurantApprovals: 1,
  activeDeliveryPartners: 4,
  pendingDeliveryPartnerApprovals: 2,
  totalOrders: 18,
  completedOrders: 15,
  cancelledOrders: 2,
  grossSales: 8450,
  totalRefunds: 250,
  platformDeliveryFees: 450,
  openSupportTickets: 1,
};

const samplePartner: AdminDeliveryPartnerView = {
  userId: 28,
  fullName: 'Vikram Rider',
  email: 'vikram@foodfly.in',
  phone: '+919840077001',
  status: 'PENDING_APPROVAL',
  vehicleType: 'Bike',
  vehicleNumber: 'TN09E2E7001',
  drivingLicenseNumber: 'TN09DL2026',
  availabilityStatus: 'OFFLINE',
  completedDeliveriesCount: 0,
  cancelledDeliveriesCount: 0,
  totalEarnings: 0,
  createdAt: '2026-12-09T08:00:00Z',
};

const sampleOrders: PagedAdminOrdersResponse = {
  items: [
    {
      id: 101,
      orderNumber: 'FF-2026-0101',
      orderStatus: 'DELIVERED',
      paymentStatus: 'CAPTURED',
      refundStatus: 'REQUESTED',
      customerId: 10,
      customerName: 'Ananya',
      customerEmail: 'ananya@foodfly.in',
      restaurantId: 14,
      restaurantName: 'Chennai Spice House',
      deliveryPartnerId: 28,
      deliveryPartnerName: 'Vikram Rider',
      deliveryAssignmentStatus: 'DELIVERED',
      totalAmount: 345,
      createdAt: '2026-12-09T08:00:00Z',
    },
  ],
  page: 0,
  size: 15,
  totalItems: 1,
  totalPages: 1,
};

const sampleOrderDetail: AdminOrderDetailView = {
  summary: sampleOrders.items[0],
  deliveryAddressLine: '12 Luz Church Rd, Mylapore, Chennai',
  deliveryPhone: '+919840099112',
  itemSubtotalAmount: 300,
  couponDiscountAmount: 0,
  deliveryFeeAmount: 30,
  packagingFeeAmount: 0,
  taxAmount: 15,
  items: [{ foodName: 'Chicken Dum Biryani', quantity: 1, unitFinalPrice: 300, lineTotal: 300 }],
  timeline: [
    {
      fromStatus: 'PLACED',
      toStatus: 'DELIVERED',
      actorRole: 'DELIVERY_PARTNER',
      notes: 'Delivered',
      changedAt: '2026-12-09T08:30:00Z',
    },
  ],
};

const samplePayments: AdminPaymentView[] = [
  {
    id: 701,
    paymentReference: 'PAY-P8-701',
    orderId: 101,
    orderNumber: 'FF-2026-0101',
    customerEmail: 'ananya@foodfly.in',
    gateway: 'RAZORPAY',
    razorpayOrderId: 'order_p8_701',
    razorpayPaymentId: 'pay_p8_701',
    signatureVerified: true,
    amountPaise: 34500,
    amountInr: 345,
    currency: 'INR',
    status: 'CAPTURED',
    createdAt: '2026-12-09T08:00:00Z',
  },
];

const sampleRefunds: AdminRefundView[] = [
  {
    id: 901,
    orderId: 101,
    orderNumber: 'FF-2026-0101',
    paymentId: 701,
    paymentReference: 'PAY-P8-701',
    requestedByEmail: 'ananya@foodfly.in',
    amountPaise: 34500,
    amountInr: 345,
    status: 'REQUESTED',
    reason: 'Spilled drink',
    createdAt: '2026-12-09T08:40:00Z',
  },
];

const sampleCoupons: AdminCouponView[] = [
  {
    id: 1,
    code: 'CHENNAI20',
    description: '20% off Chennai orders',
    discountType: 'PERCENTAGE',
    discountValue: 20,
    minOrderAmount: 199,
    maxDiscountAmount: 100,
    startsAt: '2026-12-01T00:00:00Z',
    expiresAt: '2026-12-31T23:59:59Z',
    active: true,
    usageLimit: 500,
    perCustomerLimit: 1,
    usedCount: 12,
  },
];

const sampleTickets: AdminSupportTicketView[] = [
  {
    id: 1,
    ticketNumber: 'SUP-12345678',
    userId: 10,
    userEmail: 'ananya@foodfly.in',
    orderId: 101,
    orderNumber: 'FF-2026-0101',
    subject: 'Missing cutlery',
    description: 'Please include cutlery next time',
    category: 'ORDER_ISSUE',
    priority: 'MEDIUM',
    status: 'OPEN',
    createdAt: '2026-12-09T08:45:00Z',
  },
];

const sampleAnalytics: AdminAnalyticsResponse = {
  totalOrdersInRange: 18,
  completedOrdersInRange: 15,
  cancelledOrdersInRange: 2,
  refundRequestsInRange: 1,
  activeCustomersInRange: 12,
  grossSalesInRange: 8450,
  dailyTrends: [{ date: '2026-12-09', orderCount: 18, grossSales: 8450, cancelledCount: 2 }],
  restaurantPerformance: [{ restaurantId: 14, restaurantName: 'Chennai Spice House', orderCount: 10, grossSales: 5200 }],
  deliveryPerformance: [],
};

describe('Phase 8 Admin Dashboard Flows', () => {
  beforeEach(() => {
    clearStoredSession();
    vi.clearAllMocks();
    saveStoredSession({
      accessToken: 'p8-admin-token',
      refreshToken: 'p8-admin-refresh',
      user: adminUser,
    });
    vi.mocked(profileService.getMyProfile).mockResolvedValue(ok(adminUser));
  });

  it('renders admin dashboard overview KPIs and delivery partners approval queue', async () => {
    vi.mocked(adminPortalService.getOverview).mockResolvedValue(ok(overviewData));
    vi.mocked(adminPortalService.listDeliveryPartners).mockResolvedValue(ok([samplePartner]));
    vi.mocked(adminService.decideOnboarding).mockResolvedValue(ok({ ...adminUser, status: 'ACTIVE' }));

    window.history.pushState({}, '', '/admin/dashboard');
    const { unmount } = render(<App />);
    expect(
      await screen.findByText('Admin Dashboard Overview', {}, { timeout: 5000 })
    ).toBeInTheDocument();
    expect(await screen.findByText('₹8450.00')).toBeInTheDocument();
    unmount();

    window.history.pushState({}, '', '/admin/delivery-partners');
    render(<App />);
    expect(
      await screen.findByText('Delivery Partner Management', {}, { timeout: 5000 })
    ).toBeInTheDocument();
    expect(await screen.findByText('Vikram Rider')).toBeInTheDocument();
    fireEvent.click(screen.getByRole('button', { name: 'Approve' }));
    await waitFor(() => {
      expect(adminService.decideOnboarding).toHaveBeenCalledWith(28, 'APPROVE', 'Approved by admin');
    });
  });

  it('inspects orders, approves refunds as pending gateway, manages coupons, support, and analytics', async () => {
    vi.mocked(adminPortalService.listOrders).mockResolvedValue(ok(sampleOrders));
    vi.mocked(adminPortalService.getOrderDetail).mockResolvedValue(ok(sampleOrderDetail));
    vi.mocked(adminPortalService.listPayments).mockResolvedValue(ok(samplePayments));
    vi.mocked(adminPortalService.listRefunds).mockResolvedValue(ok(sampleRefunds));
    vi.mocked(adminPortalService.decideRefund).mockResolvedValue(
      ok({ ...sampleRefunds[0], status: 'APPROVED_PENDING_GATEWAY' })
    );
    vi.mocked(adminPortalService.listCoupons).mockResolvedValue(ok(sampleCoupons));
    vi.mocked(adminPortalService.updateCouponStatus).mockResolvedValue(
      ok({ ...sampleCoupons[0], active: false })
    );
    vi.mocked(adminPortalService.listSupportTickets).mockResolvedValue(ok(sampleTickets));
    vi.mocked(adminPortalService.updateSupportTicket).mockResolvedValue(
      ok({ ...sampleTickets[0], status: 'RESOLVED' })
    );
    vi.mocked(adminService.listAuditLogs).mockResolvedValue(ok([]));
    vi.mocked(adminPortalService.getAnalytics).mockResolvedValue(ok(sampleAnalytics));

    window.history.pushState({}, '', '/admin/orders');
    const r1 = render(<App />);
    expect(await screen.findByText('FF-2026-0101')).toBeInTheDocument();
    fireEvent.click(screen.getByRole('button', { name: 'Inspect' }));
    expect(await screen.findByText('Order Detail · FF-2026-0101')).toBeInTheDocument();
    r1.unmount();

    window.history.pushState({}, '', '/admin/payments-refunds');
    const r2 = render(<App />);
    expect(await screen.findByText('PAY-P8-701')).toBeInTheDocument();
    fireEvent.click(screen.getByRole('button', { name: 'Approve (Pending Gateway)' }));
    await waitFor(() => {
      expect(adminPortalService.decideRefund).toHaveBeenCalledWith(
        901,
        expect.objectContaining({ approve: true })
      );
    });
    r2.unmount();

    window.history.pushState({}, '', '/admin/coupons');
    const r3 = render(<App />);
    expect(await screen.findByText('CHENNAI20')).toBeInTheDocument();
    fireEvent.click(screen.getByRole('button', { name: 'Disable' }));
    await waitFor(() => {
      expect(adminPortalService.updateCouponStatus).toHaveBeenCalledWith(1, false);
    });
    r3.unmount();

    window.history.pushState({}, '', '/admin/support-audit');
    const r4 = render(<App />);
    expect(await screen.findByText('SUP-12345678 · Missing cutlery')).toBeInTheDocument();
    fireEvent.click(screen.getByRole('button', { name: 'Resolve' }));
    await waitFor(() => {
      expect(adminPortalService.updateSupportTicket).toHaveBeenCalledWith(
        1,
        expect.objectContaining({ status: 'RESOLVED' })
      );
    });
    r4.unmount();

    window.history.pushState({}, '', '/admin/analytics');
    render(<App />);
    expect(await screen.findByText('Platform Analytics & Trends')).toBeInTheDocument();
    expect(await screen.findByText('Chennai Spice House')).toBeInTheDocument();
  });
});
