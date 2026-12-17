import type { OrderStatus, PaymentMethod, PaymentStatus } from './phase5';

export type DeliveryAvailabilityStatus = 'ONLINE' | 'OFFLINE' | 'BUSY';

export type DeliveryAssignmentStatus =
  | 'ASSIGNED'
  | 'ACCEPTED'
  | 'REJECTED'
  | 'PICKED_UP'
  | 'DELIVERED'
  | 'CANCELLED'
  | 'FAILED';

export interface DeliveryItemSummaryView {
  foodName: string;
  quantity: number;
}

export interface DeliveryAssignmentView {
  id: number;
  orderId: number;
  orderNumber: string;
  orderStatus: OrderStatus;
  paymentMethod?: PaymentMethod;
  paymentStatus?: PaymentStatus;
  orderTotalAmount?: number;
  status: DeliveryAssignmentStatus;
  restaurantName: string;
  restaurantLocality: string;
  restaurantPickupAddress: string;
  customerRecipientName: string;
  customerPhone: string;
  customerDeliveryAddress: string;
  customerInstructions?: string | null;
  estimatedPayoutAmount: number;
  estimatedMinutes: number;
  expiresAt?: string | null;
  acceptedAt?: string | null;
  pickedUpAt?: string | null;
  deliveredAt?: string | null;
  cancelledAt?: string | null;
  failureReason?: string | null;
  createdAt: string;
  items: DeliveryItemSummaryView[];
}

export interface DeliveryDashboardResponse {
  availabilityStatus: DeliveryAvailabilityStatus;
  newAssignmentsCount: number;
  activeDeliveriesCount: number;
  completedDeliveriesCount: number;
  cancelledDeliveriesCount: number;
  todaysEarnings: number;
  totalEarnings: number;
  activeAssignment?: DeliveryAssignmentView | null;
  newAssignments: DeliveryAssignmentView[];
}

export interface DeliveryEarningView {
  id: number;
  orderId: number;
  orderNumber: string;
  restaurantName: string;
  payoutAmount: number;
  earnedAt: string;
  notes?: string | null;
}

export interface DeliveryEarningsSummaryResponse {
  dailyEarnings: number;
  weeklyEarnings: number;
  monthlyEarnings: number;
  totalEarnings: number;
  completedDeliveriesCount: number;
  transactions: DeliveryEarningView[];
}
