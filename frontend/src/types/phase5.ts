import type { AddressItem } from './address';
import type { DietaryType } from './restaurant';

export type DiscountType = 'PERCENTAGE' | 'FIXED';

export type OrderStatus =
  | 'PAYMENT_PENDING'
  | 'PLACED'
  | 'CONFIRMED'
  | 'ACCEPTED'
  | 'PREPARING'
  | 'READY_FOR_PICKUP'
  | 'OUT_FOR_DELIVERY'
  | 'DELIVERED'
  | 'PAYMENT_FAILED'
  | 'CANCELLED'
  | 'REJECTED';

export type PaymentMethod = 'RAZORPAY' | 'COD';

export type PaymentStatus =
  | 'CREATED'
  | 'PENDING'
  | 'ATTEMPTED'
  | 'AUTHORIZED'
  | 'CAPTURED'
  | 'PAID'
  | 'FAILED'
  | 'CANCELLED';

export interface CartCustomizationView {
  optionId: number;
  groupName: string;
  optionName: string;
  additionalPrice: number;
}

export interface CartItemView {
  id: number;
  foodItemId: number;
  name: string;
  imageUrl?: string | null;
  dietaryType: DietaryType;
  originalPrice: number;
  effectiveBasePrice: number;
  customizationTotalPerUnit: number;
  unitPrice: number;
  quantity: number;
  lineTotal: number;
  orderable: boolean;
  unavailableReason?: string | null;
  availableStock: number;
  trackInventory: boolean;
  selectedCustomizations: CartCustomizationView[];
}

export interface CartRestaurantSummary {
  id: number;
  name: string;
  locality: string;
  logoUrl?: string | null;
  open: boolean;
  active: boolean;
  minimumOrderAmount: number;
  estimatedPrepMinutes: number;
}

export interface CartResponse {
  cartId?: number | null;
  restaurant?: CartRestaurantSummary | null;
  items: CartItemView[];
  totalItemsCount: number;
  originalItemsTotal: number;
  itemDiscountTotal: number;
  subtotalAmount: number;
  appliedCouponCode?: string | null;
  hasUnavailableItems: boolean;
  updatedAt?: string | null;
}

export interface AddCartItemRequest {
  foodItemId: number;
  selectedOptionIds?: number[];
  quantity: number;
  replaceExistingCart?: boolean;
}

export interface UpdateCartItemRequest {
  quantity: number;
  selectedOptionIds?: number[];
}

export interface CouponSummaryView {
  code: string;
  description: string;
  discountType: DiscountType;
  discountValue: number;
  minOrderAmount: number;
  maxDiscountAmount?: number | null;
  expiresAt: string;
}

export interface TaxBreakdownItem {
  label: string;
  ratePercent: number;
  amount: number;
}

export interface BillSummaryView {
  itemSubtotal: number;
  itemDiscount: number;
  customizationTotal: number;
  netItemSubtotal: number;
  couponDiscount: number;
  loyaltyPointsAvailable?: number;
  maxRedeemablePoints?: number;
  loyaltyPointsRedeemed?: number;
  loyaltyDiscount?: number;
  deliveryFee: number;
  packagingFee: number;
  taxableAmount: number;
  taxBreakdown: TaxBreakdownItem[];
  totalTax: number;
  finalPayableAmount: number;
  freeDeliveryApplied: boolean;
  freeDeliveryThreshold: number;
}

export interface CheckoutQuoteResponse {
  validForCheckout: boolean;
  validationMessages: string[];
  restaurant?: CartRestaurantSummary | null;
  selectedAddress?: AddressItem | null;
  items: CartItemView[];
  appliedCoupon?: CouponSummaryView | null;
  availableCoupons: CouponSummaryView[];
  bill: BillSummaryView;
}

export interface OrderItemCustomizationView {
  optionId: number;
  groupName: string;
  optionName: string;
  additionalPrice: number;
}

export interface OrderItemView {
  id: number;
  foodItemId: number;
  foodName: string;
  imageUrl?: string | null;
  dietaryType: DietaryType;
  unitBasePrice: number;
  unitCustomizationPrice: number;
  unitFinalPrice: number;
  quantity: number;
  lineTotal: number;
  customizations: OrderItemCustomizationView[];
}

export interface OrderSummaryItemPreview {
  foodItemId?: number | null;
  foodName: string;
  imageUrl?: string | null;
  quantity: number;
}

export interface OrderSummaryView {
  id: number;
  orderNumber: string;
  restaurantId: number;
  restaurantName: string;
  restaurantLocality: string;
  restaurantLogoUrl?: string | null;
  orderStatus: OrderStatus;
  paymentStatus: PaymentStatus;
  paymentMethod?: PaymentMethod;
  totalAmount: number;
  itemCount: number;
  confirmedAt?: string | null;
  createdAt: string;
  items?: OrderSummaryItemPreview[];
}

export interface OrderDetailView {
  id: number;
  orderNumber: string;
  restaurantId: number;
  restaurantName: string;
  restaurantLocality: string;
  restaurantLogoUrl?: string | null;
  deliveryRecipientName: string;
  deliveryPhone: string;
  deliveryAddressLine: string;
  itemSubtotalAmount: number;
  itemDiscountAmount: number;
  couponCode?: string | null;
  couponDiscountAmount: number;
  loyaltyPointsRedeemed?: number;
  loyaltyDiscountAmount?: number;
  loyaltyPointsEarned?: number;
  deliveryFeeAmount: number;
  packagingFeeAmount: number;
  taxAmount: number;
  taxBreakdown: TaxBreakdownItem[];
  totalAmount: number;
  orderStatus: OrderStatus;
  paymentStatus: PaymentStatus;
  paymentMethod?: PaymentMethod;
  paymentReference?: string | null;
  razorpayOrderId?: string | null;
  razorpayPaymentId?: string | null;
  customerInstructions?: string | null;
  confirmedAt?: string | null;
  acceptedAt?: string | null;
  preparingAt?: string | null;
  readyAt?: string | null;
  pickedUpAt?: string | null;
  deliveredAt?: string | null;
  createdAt: string;
  rejectionReason?: string | null;
  cancelledAt?: string | null;
  refundStatus?: string | null;
  cancellable?: boolean;
  items: OrderItemView[];
}

export interface ReorderItemOutcome {
  foodItemId?: number | null;
  foodName: string;
  quantity: number;
  status: 'ADDED' | 'UNAVAILABLE';
  reason?: string | null;
}

export interface ReorderResult {
  cart: CartResponse;
  addedItems: ReorderItemOutcome[];
  unavailableItems: ReorderItemOutcome[];
  summaryMessage: string;
}

export interface RazorpayClientConfigResponse {
  configured: boolean;
  keyId?: string | null;
  mode: string;
  currency: string;
}

export interface RazorpayOrderCreatedResponse {
  paymentId: number;
  paymentReference: string;
  orderId: number;
  orderNumber: string;
  razorpayOrderId: string;
  keyId: string;
  amountPaise: number;
  amountInr: number;
  currency: string;
  paymentStatus: PaymentStatus;
  orderStatus: OrderStatus;
  customerName: string;
  customerEmail: string;
  customerPhone?: string | null;
}

export interface PaymentVerificationResponse {
  paymentId: number;
  paymentReference: string;
  paymentStatus: PaymentStatus;
  orderStatus: OrderStatus;
  signatureVerified: boolean;
  verifiedAt?: string | null;
  order: OrderDetailView;
}

export interface PaymentStatusView {
  paymentId: number;
  paymentReference: string;
  orderId: number;
  orderNumber: string;
  razorpayOrderId: string;
  razorpayPaymentId?: string | null;
  signatureVerified: boolean;
  amountPaise: number;
  currency: string;
  status: PaymentStatus;
  orderStatus: OrderStatus;
  failureReason?: string | null;
  verifiedAt?: string | null;
  createdAt: string;
}
