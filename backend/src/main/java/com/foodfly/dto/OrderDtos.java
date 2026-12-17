package com.foodfly.dto;

import com.fasterxml.jackson.annotation.JsonInclude;
import com.foodfly.dto.CartDtos.CartResponse;
import com.foodfly.dto.CheckoutDtos.TaxBreakdownItem;
import com.foodfly.entity.DietaryType;
import com.foodfly.entity.OrderStatus;
import com.foodfly.entity.PaymentMethod;
import com.foodfly.entity.PaymentStatus;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;

public final class OrderDtos {

    private OrderDtos() {
    }

    @JsonInclude(JsonInclude.Include.NON_NULL)
    public record OrderItemCustomizationView(
        Long optionId,
        String groupName,
        String optionName,
        BigDecimal additionalPrice
    ) {}

    @JsonInclude(JsonInclude.Include.NON_NULL)
    public record OrderItemView(
        Long id,
        Long foodItemId,
        String foodName,
        String imageUrl,
        DietaryType dietaryType,
        BigDecimal unitBasePrice,
        BigDecimal unitCustomizationPrice,
        BigDecimal unitFinalPrice,
        int quantity,
        BigDecimal lineTotal,
        List<OrderItemCustomizationView> customizations
    ) {}

    @JsonInclude(JsonInclude.Include.NON_NULL)
    public record OrderSummaryItemPreview(
        Long foodItemId,
        String foodName,
        String imageUrl,
        int quantity
    ) {}

    @JsonInclude(JsonInclude.Include.NON_NULL)
    public record OrderSummaryView(
        Long id,
        String orderNumber,
        Long restaurantId,
        String restaurantName,
        String restaurantLocality,
        String restaurantLogoUrl,
        OrderStatus orderStatus,
        PaymentStatus paymentStatus,
        PaymentMethod paymentMethod,
        BigDecimal totalAmount,
        int itemCount,
        Instant confirmedAt,
        Instant createdAt,
        List<OrderSummaryItemPreview> items
    ) {}

    @JsonInclude(JsonInclude.Include.NON_NULL)
    public record OrderDetailView(
        Long id,
        String orderNumber,
        Long restaurantId,
        String restaurantName,
        String restaurantLocality,
        String restaurantLogoUrl,
        String deliveryRecipientName,
        String deliveryPhone,
        String deliveryAddressLine,
        BigDecimal itemSubtotalAmount,
        BigDecimal itemDiscountAmount,
        String couponCode,
        BigDecimal couponDiscountAmount,
        int loyaltyPointsRedeemed,
        BigDecimal loyaltyDiscountAmount,
        int loyaltyPointsEarned,
        BigDecimal deliveryFeeAmount,
        BigDecimal packagingFeeAmount,
        BigDecimal taxAmount,
        List<TaxBreakdownItem> taxBreakdown,
        BigDecimal totalAmount,
        OrderStatus orderStatus,
        PaymentStatus paymentStatus,
        PaymentMethod paymentMethod,
        String paymentReference,
        String razorpayOrderId,
        String razorpayPaymentId,
        String customerInstructions,
        Instant confirmedAt,
        Instant acceptedAt,
        Instant preparingAt,
        Instant readyAt,
        Instant pickedUpAt,
        Instant deliveredAt,
        Instant createdAt,
        String rejectionReason,
        Instant cancelledAt,
        String refundStatus,
        boolean cancellable,
        List<OrderItemView> items
    ) {}

    public record CancelOrderRequest(
        String reason,
        String explanation
    ) {}

    @JsonInclude(JsonInclude.Include.NON_NULL)
    public record ReorderItemOutcome(
        Long foodItemId,
        String foodName,
        int quantity,
        String status,
        String reason
    ) {}

    @JsonInclude(JsonInclude.Include.NON_NULL)
    public record ReorderResult(
        CartResponse cart,
        List<ReorderItemOutcome> addedItems,
        List<ReorderItemOutcome> unavailableItems,
        String summaryMessage
    ) {}
}
