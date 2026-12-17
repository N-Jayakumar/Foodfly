export type TrackingState = 'LIVE' | 'STALE' | 'UNAVAILABLE' | 'STOPPED';

export interface OrderTrackingLocationView {
  orderId: number;
  orderNumber: string;
  trackingState: TrackingState;
  partnerAssigned: boolean;
  partnerName?: string | null;
  latitude?: number | null;
  longitude?: number | null;
  accuracyMeters?: number | null;
  recordedAt?: string | null;
  ageSeconds: number;
}

export interface NotificationView {
  id: number;
  eventType: string;
  title: string;
  message: string;
  resourceType?: string | null;
  resourceId?: string | null;
  read: boolean;
  readAt?: string | null;
  createdAt: string;
}

export interface NotificationInboxResponse {
  unreadCount: number;
  items: NotificationView[];
  totalCount?: number;
  hasMore?: boolean;
  page?: number;
  size?: number;
}

export interface NotificationPreferencesView {
  orderUpdates: boolean;
  paymentUpdates: boolean;
  deliveryUpdates: boolean;
  promotionalOffers: boolean;
  accountAlerts: boolean;
}

export type ScheduledOrderStatus = 'SCHEDULED' | 'PROCESSING' | 'EXECUTED' | 'FAILED' | 'CANCELLED';

export interface ScheduledOrderView {
  id: number;
  restaurantId: number;
  restaurantName: string;
  addressId: number;
  deliveryAddressLine: string;
  scheduledFor: string;
  status: ScheduledOrderStatus;
  couponCode?: string | null;
  customerInstructions?: string | null;
  executedOrderId?: number | null;
  failureReason?: string | null;
  processedAt?: string | null;
  createdAt: string;
}

export interface RealtimeEventMessage {
  channel?: string;
  eventType: string;
  title?: string;
  message?: string;
  payload?: unknown;
  timestamp?: string;
}
