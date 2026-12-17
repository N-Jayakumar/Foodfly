import type { OrderItemView, OrderStatus, PaymentStatus } from './phase5';
import type {
  InventoryHistoryItem,
  InventoryItem,
  RestaurantItem,
} from './restaurant';

export type OwnerOrderStatusFilter = OrderStatus | '';

export interface DishSalesMetric {
  foodItemId: number;
  foodName: string;
  quantitySold: number;
  revenue: number;
}

export interface DailySalesPoint {
  date: string;
  orderCount: number;
  revenue: number;
}

export interface OwnerDashboardOverview {
  restaurant: RestaurantItem;
  totalOrders: number;
  todaysOrders: number;
  pendingOrders: number;
  acceptedOrders: number;
  preparingOrders: number;
  readyForPickupOrders: number;
  completedOrders: number;
  cancelledOrders: number;
  todaysSales: number;
  totalSales: number;
  averageOrderValue: number;
  activeCategories: number;
  totalFoodItems: number;
  availableFoodItems: number;
  bestSellingDishes: DishSalesMetric[];
  lowStockAlerts: InventoryItem[];
  recentInventoryHistory: InventoryHistoryItem[];
}

export interface OwnerAnalyticsResponse {
  dailySales: number;
  weeklySales: number;
  monthlySales: number;
  orderCount: number;
  averageOrderValue: number;
  cancelledOrders: number;
  bestSellingFoods: DishSalesMetric[];
  leastSellingFoods: DishSalesMetric[];
  salesTrends: DailySalesPoint[];
}

export interface OwnerOrderSummary {
  id: number;
  orderNumber: string;
  orderStatus: OrderStatus;
  paymentStatus: PaymentStatus;
  totalAmount: number;
  itemCount: number;
  customerInstructions?: string | null;
  createdAt: string;
  confirmedAt?: string | null;
  acceptedAt?: string | null;
  preparingAt?: string | null;
  readyAt?: string | null;
  cancelledAt?: string | null;
}

export interface PagedOwnerOrdersResponse {
  items: OwnerOrderSummary[];
  page: number;
  size: number;
  totalItems: number;
  totalPages: number;
}

export interface OrderStatusHistoryView {
  id: number;
  fromStatus?: OrderStatus | null;
  toStatus: OrderStatus;
  actorRole: string;
  notes?: string | null;
  createdAt: string;
}

export interface OwnerOrderDetail {
  id: number;
  orderNumber: string;
  restaurantId: number;
  restaurantName: string;
  orderStatus: OrderStatus;
  paymentStatus: PaymentStatus;
  deliveryRecipientName: string;
  deliveryPhone: string;
  deliveryAddressLine: string;
  customerInstructions?: string | null;
  itemSubtotalAmount: number;
  itemDiscountAmount: number;
  couponCode?: string | null;
  couponDiscountAmount: number;
  deliveryFeeAmount: number;
  packagingFeeAmount: number;
  taxAmount: number;
  totalAmount: number;
  paymentReference?: string | null;
  rejectionReason?: string | null;
  confirmedAt?: string | null;
  acceptedAt?: string | null;
  preparingAt?: string | null;
  readyAt?: string | null;
  cancelledAt?: string | null;
  createdAt: string;
  items: OrderItemView[];
  statusHistory: OrderStatusHistoryView[];
}
