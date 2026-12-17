package com.foodfly.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;
import java.math.BigDecimal;
import java.time.Instant;

/**
 * Immutable customer order snapshot created during checkout and confirmed upon verified payment.
 */
@Entity
@Table(
    name = "orders",
    uniqueConstraints = {
        @UniqueConstraint(name = "uq_orders_number", columnNames = "order_number"),
        @UniqueConstraint(name = "uq_orders_user_idempotency", columnNames = {"user_id", "idempotency_key"})
    }
)
public class OrderEntity extends BaseAuditableEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "order_number", nullable = false, unique = true, length = 40)
    private String orderNumber;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "user_id", nullable = false)
    private UserAccountEntity user;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "restaurant_id", nullable = false)
    private RestaurantEntity restaurant;

    @Column(name = "restaurant_name_snapshot", nullable = false, length = 140)
    private String restaurantNameSnapshot;

    @Column(name = "restaurant_locality_snapshot", nullable = false, length = 120)
    private String restaurantLocalitySnapshot;

    @Column(name = "delivery_recipient_name", nullable = false, length = 120)
    private String deliveryRecipientName;

    @Column(name = "delivery_phone", nullable = false, length = 20)
    private String deliveryPhone;

    @Column(name = "delivery_address_line", nullable = false, length = 500)
    private String deliveryAddressLine;

    @Column(name = "delivery_address_snapshot", nullable = false, columnDefinition = "TEXT")
    private String deliveryAddressSnapshot;

    @Column(name = "item_subtotal_amount", nullable = false, precision = 12, scale = 2)
    private BigDecimal itemSubtotalAmount;

    @Column(name = "item_discount_amount", nullable = false, precision = 12, scale = 2)
    private BigDecimal itemDiscountAmount = BigDecimal.ZERO;

    @Column(name = "coupon_code", length = 40)
    private String couponCode;

    @Column(name = "coupon_discount_amount", nullable = false, precision = 12, scale = 2)
    private BigDecimal couponDiscountAmount = BigDecimal.ZERO;

    @Column(name = "loyalty_points_redeemed", nullable = false)
    private int loyaltyPointsRedeemed = 0;

    @Column(name = "loyalty_discount_amount", nullable = false, precision = 10, scale = 2)
    private BigDecimal loyaltyDiscountAmount = BigDecimal.ZERO;

    @Column(name = "delivery_fee_amount", nullable = false, precision = 12, scale = 2)
    private BigDecimal deliveryFeeAmount = BigDecimal.ZERO;

    @Column(name = "packaging_fee_amount", nullable = false, precision = 12, scale = 2)
    private BigDecimal packagingFeeAmount = BigDecimal.ZERO;

    @Column(name = "tax_amount", nullable = false, precision = 12, scale = 2)
    private BigDecimal taxAmount = BigDecimal.ZERO;

    @Column(name = "tax_breakdown_json", nullable = false, columnDefinition = "TEXT")
    private String taxBreakdownJson;

    @Column(name = "total_amount", nullable = false, precision = 12, scale = 2)
    private BigDecimal totalAmount;

    @Enumerated(EnumType.STRING)
    @Column(name = "order_status", nullable = false, length = 32)
    private OrderStatus orderStatus = OrderStatus.PAYMENT_PENDING;

    @Enumerated(EnumType.STRING)
    @Column(name = "payment_status", nullable = false, length = 32)
    private PaymentStatus paymentStatus = PaymentStatus.CREATED;

    @Enumerated(EnumType.STRING)
    @Column(name = "payment_method", nullable = false, length = 24)
    private PaymentMethod paymentMethod = PaymentMethod.RAZORPAY;

    @Column(name = "idempotency_key", nullable = false, length = 80)
    private String idempotencyKey;

    @Column(name = "confirmed_at")
    private Instant confirmedAt;

    @Column(name = "customer_instructions", length = 500)
    private String customerInstructions;

    @Column(name = "accepted_at")
    private Instant acceptedAt;

    @Column(name = "preparing_at")
    private Instant preparingAt;

    @Column(name = "ready_at")
    private Instant readyAt;

    @Column(name = "cancelled_at")
    private Instant cancelledAt;

    @Column(name = "rejection_reason", length = 500)
    private String rejectionReason;

    @Column(name = "picked_up_at")
    private Instant pickedUpAt;

    @Column(name = "delivered_at")
    private Instant deliveredAt;

    public Long getId() {
        return id;
    }

    public String getOrderNumber() {
        return orderNumber;
    }

    public void setOrderNumber(String orderNumber) {
        this.orderNumber = orderNumber;
    }

    public UserAccountEntity getUser() {
        return user;
    }

    public void setUser(UserAccountEntity user) {
        this.user = user;
    }

    public RestaurantEntity getRestaurant() {
        return restaurant;
    }

    public void setRestaurant(RestaurantEntity restaurant) {
        this.restaurant = restaurant;
    }

    public String getRestaurantNameSnapshot() {
        return restaurantNameSnapshot;
    }

    public void setRestaurantNameSnapshot(String restaurantNameSnapshot) {
        this.restaurantNameSnapshot = restaurantNameSnapshot;
    }

    public String getRestaurantLocalitySnapshot() {
        return restaurantLocalitySnapshot;
    }

    public void setRestaurantLocalitySnapshot(String restaurantLocalitySnapshot) {
        this.restaurantLocalitySnapshot = restaurantLocalitySnapshot;
    }

    public String getDeliveryRecipientName() {
        return deliveryRecipientName;
    }

    public void setDeliveryRecipientName(String deliveryRecipientName) {
        this.deliveryRecipientName = deliveryRecipientName;
    }

    public String getDeliveryPhone() {
        return deliveryPhone;
    }

    public void setDeliveryPhone(String deliveryPhone) {
        this.deliveryPhone = deliveryPhone;
    }

    public String getDeliveryAddressLine() {
        return deliveryAddressLine;
    }

    public void setDeliveryAddressLine(String deliveryAddressLine) {
        this.deliveryAddressLine = deliveryAddressLine;
    }

    public String getDeliveryAddressSnapshot() {
        return deliveryAddressSnapshot;
    }

    public void setDeliveryAddressSnapshot(String deliveryAddressSnapshot) {
        this.deliveryAddressSnapshot = deliveryAddressSnapshot;
    }

    public BigDecimal getItemSubtotalAmount() {
        return itemSubtotalAmount;
    }

    public void setItemSubtotalAmount(BigDecimal itemSubtotalAmount) {
        this.itemSubtotalAmount = itemSubtotalAmount;
    }

    public BigDecimal getItemDiscountAmount() {
        return itemDiscountAmount;
    }

    public void setItemDiscountAmount(BigDecimal itemDiscountAmount) {
        this.itemDiscountAmount = itemDiscountAmount;
    }

    public String getCouponCode() {
        return couponCode;
    }

    public void setCouponCode(String couponCode) {
        this.couponCode = couponCode;
    }

    public BigDecimal getCouponDiscountAmount() {
        return couponDiscountAmount;
    }

    public void setCouponDiscountAmount(BigDecimal couponDiscountAmount) {
        this.couponDiscountAmount = couponDiscountAmount;
    }

    public int getLoyaltyPointsRedeemed() {
        return loyaltyPointsRedeemed;
    }

    public void setLoyaltyPointsRedeemed(int loyaltyPointsRedeemed) {
        this.loyaltyPointsRedeemed = loyaltyPointsRedeemed;
    }

    public BigDecimal getLoyaltyDiscountAmount() {
        return loyaltyDiscountAmount;
    }

    public void setLoyaltyDiscountAmount(BigDecimal loyaltyDiscountAmount) {
        this.loyaltyDiscountAmount = loyaltyDiscountAmount;
    }

    public BigDecimal getDeliveryFeeAmount() {
        return deliveryFeeAmount;
    }

    public void setDeliveryFeeAmount(BigDecimal deliveryFeeAmount) {
        this.deliveryFeeAmount = deliveryFeeAmount;
    }

    public BigDecimal getPackagingFeeAmount() {
        return packagingFeeAmount;
    }

    public void setPackagingFeeAmount(BigDecimal packagingFeeAmount) {
        this.packagingFeeAmount = packagingFeeAmount;
    }

    public BigDecimal getTaxAmount() {
        return taxAmount;
    }

    public void setTaxAmount(BigDecimal taxAmount) {
        this.taxAmount = taxAmount;
    }

    public String getTaxBreakdownJson() {
        return taxBreakdownJson;
    }

    public void setTaxBreakdownJson(String taxBreakdownJson) {
        this.taxBreakdownJson = taxBreakdownJson;
    }

    public BigDecimal getTotalAmount() {
        return totalAmount;
    }

    public void setTotalAmount(BigDecimal totalAmount) {
        this.totalAmount = totalAmount;
    }

    public OrderStatus getOrderStatus() {
        return orderStatus;
    }

    public void setOrderStatus(OrderStatus orderStatus) {
        this.orderStatus = orderStatus;
    }

    public PaymentStatus getPaymentStatus() {
        return paymentStatus;
    }

    public void setPaymentStatus(PaymentStatus paymentStatus) {
        this.paymentStatus = paymentStatus;
    }

    public String getIdempotencyKey() {
        return idempotencyKey;
    }

    public void setIdempotencyKey(String idempotencyKey) {
        this.idempotencyKey = idempotencyKey;
    }

    public Instant getConfirmedAt() {
        return confirmedAt;
    }

    public void setConfirmedAt(Instant confirmedAt) {
        this.confirmedAt = confirmedAt;
    }

    public String getCustomerInstructions() {
        return customerInstructions;
    }

    public void setCustomerInstructions(String customerInstructions) {
        this.customerInstructions = customerInstructions;
    }

    public Instant getAcceptedAt() {
        return acceptedAt;
    }

    public void setAcceptedAt(Instant acceptedAt) {
        this.acceptedAt = acceptedAt;
    }

    public Instant getPreparingAt() {
        return preparingAt;
    }

    public void setPreparingAt(Instant preparingAt) {
        this.preparingAt = preparingAt;
    }

    public Instant getReadyAt() {
        return readyAt;
    }

    public void setReadyAt(Instant readyAt) {
        this.readyAt = readyAt;
    }

    public Instant getCancelledAt() {
        return cancelledAt;
    }

    public void setCancelledAt(Instant cancelledAt) {
        this.cancelledAt = cancelledAt;
    }

    public String getRejectionReason() {
        return rejectionReason;
    }

    public void setRejectionReason(String rejectionReason) {
        this.rejectionReason = rejectionReason;
    }

    public Instant getPickedUpAt() {
        return pickedUpAt;
    }

    public void setPickedUpAt(Instant pickedUpAt) {
        this.pickedUpAt = pickedUpAt;
    }

    public Instant getDeliveredAt() {
        return deliveredAt;
    }

    public void setDeliveredAt(Instant deliveredAt) {
        this.deliveredAt = deliveredAt;
    }

    public PaymentMethod getPaymentMethod() {
        return paymentMethod;
    }

    public void setPaymentMethod(PaymentMethod paymentMethod) {
        this.paymentMethod = paymentMethod == null ? PaymentMethod.RAZORPAY : paymentMethod;
    }

    /**
     * Orders are eligible for restaurant & delivery processing when paid online (CAPTURED/PAID)
     * or placed as Cash on Delivery with payment PENDING collection.
     */
    public boolean isProcessablePayment() {
        return paymentStatus.isSettled()
            || (paymentMethod == PaymentMethod.COD && paymentStatus == PaymentStatus.PENDING);
    }
}
