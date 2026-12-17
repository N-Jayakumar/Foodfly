import type { UserStatus } from './auth';
import type { OrderStatus, PaymentStatus } from './phase5';
import type { DeliveryAssignmentStatus, DeliveryAvailabilityStatus } from './phase7';

export type RefundStatus =
  | 'REQUESTED'
  | 'APPROVED_PENDING_GATEWAY'
  | 'REJECTED'
  | 'COMPLETED'
  | 'FAILED';

export type SupportTicketStatus = 'OPEN' | 'IN_PROGRESS' | 'RESOLVED' | 'CLOSED';
export type DiscountType = 'PERCENTAGE' | 'FIXED';

export interface AdminOverviewResponse {
  totalCustomers: number;
  activeRestaurants: number;
  pendingRestaurantApprovals: number;
  activeDeliveryPartners: number;
  pendingDeliveryPartnerApprovals: number;
  totalOrders: number;
  completedOrders: number;
  cancelledOrders: number;
  grossSales: number;
  totalRefunds: number;
  platformDeliveryFees: number;
  openSupportTickets: number;
}

export interface AdminDeliveryPartnerView {
  userId: number;
  fullName: string;
  email: string;
  phone: string;
  status: UserStatus;
  vehicleType?: string | null;
  vehicleNumber?: string | null;
  drivingLicenseNumber?: string | null;
  availabilityStatus: DeliveryAvailabilityStatus;
  completedDeliveriesCount: number;
  cancelledDeliveriesCount: number;
  totalEarnings: number;
  createdAt: string;
}

export interface AdminOrderSummaryView {
  id: number;
  orderNumber: string;
  orderStatus: OrderStatus;
  paymentStatus: PaymentStatus;
  refundStatus?: RefundStatus | null;
  customerId: number;
  customerName: string;
  customerEmail: string;
  restaurantId: number;
  restaurantName: string;
  deliveryPartnerId?: number | null;
  deliveryPartnerName?: string | null;
  deliveryAssignmentStatus?: DeliveryAssignmentStatus | null;
  totalAmount: number;
  cancellationReason?: string | null;
  createdAt: string;
}

export interface AdminOrderDetailView {
  summary: AdminOrderSummaryView;
  deliveryAddressLine: string;
  deliveryPhone: string;
  itemSubtotalAmount: number;
  couponDiscountAmount: number;
  deliveryFeeAmount: number;
  packagingFeeAmount: number;
  taxAmount: number;
  couponCode?: string | null;
  items: { foodName: string; quantity: number; unitFinalPrice: number; lineTotal: number }[];
  timeline: {
    fromStatus?: OrderStatus | null;
    toStatus: OrderStatus;
    actorRole: string;
    notes?: string | null;
    changedAt: string;
  }[];
}

export interface PagedAdminOrdersResponse {
  items: AdminOrderSummaryView[];
  page: number;
  size: number;
  totalItems: number;
  totalPages: number;
}

export interface AdminPaymentView {
  id: number;
  paymentReference: string;
  orderId: number;
  orderNumber: string;
  customerEmail: string;
  gateway: string;
  razorpayOrderId: string;
  razorpayPaymentId?: string | null;
  signatureVerified: boolean;
  amountPaise: number;
  amountInr: number;
  currency: string;
  status: PaymentStatus;
  failureReason?: string | null;
  verifiedAt?: string | null;
  createdAt: string;
}

export interface AdminRefundView {
  id: number;
  orderId: number;
  orderNumber: string;
  paymentId: number;
  paymentReference: string;
  requestedByEmail: string;
  reviewedByAdminEmail?: string | null;
  amountPaise: number;
  amountInr: number;
  status: RefundStatus;
  reason: string;
  adminNotes?: string | null;
  gatewayRefundId?: string | null;
  reviewedAt?: string | null;
  completedAt?: string | null;
  createdAt: string;
}

export interface AdminCouponView {
  id: number;
  code: string;
  description: string;
  discountType: DiscountType;
  discountValue: number;
  minOrderAmount: number;
  maxDiscountAmount?: number | null;
  startsAt: string;
  expiresAt: string;
  active: boolean;
  usageLimit?: number | null;
  perCustomerLimit: number;
  usedCount: number;
  restaurantId?: number | null;
  restaurantName?: string | null;
  categoryName?: string | null;
}

export interface AdminCouponPayload {
  code: string;
  description: string;
  discountType: DiscountType;
  discountValue: number;
  minOrderAmount: number;
  maxDiscountAmount?: number | null;
  startsAt: string;
  expiresAt: string;
  active?: boolean;
  usageLimit?: number | null;
  perCustomerLimit?: number;
  restaurantId?: number | null;
  categoryName?: string | null;
}

export interface AdminSupportTicketView {
  id: number;
  ticketNumber: string;
  userId: number;
  userEmail: string;
  orderId?: number | null;
  orderNumber?: string | null;
  subject: string;
  description: string;
  category: string;
  priority: string;
  status: SupportTicketStatus;
  assignedAdminId?: number | null;
  assignedAdminEmail?: string | null;
  adminNotes?: string | null;
  resolutionNotes?: string | null;
  resolvedAt?: string | null;
  createdAt: string;
}

export interface AdminAnalyticsResponse {
  totalOrdersInRange: number;
  completedOrdersInRange: number;
  cancelledOrdersInRange: number;
  refundRequestsInRange: number;
  activeCustomersInRange: number;
  grossSalesInRange: number;
  dailyTrends: { date: string; orderCount: number; grossSales: number; cancelledCount: number }[];
  restaurantPerformance: { restaurantId: number; restaurantName: string; orderCount: number; grossSales: number }[];
  deliveryPerformance: { partnerId: number; partnerName: string; completedCount: number; cancelledCount: number; totalEarnings: number }[];
}
