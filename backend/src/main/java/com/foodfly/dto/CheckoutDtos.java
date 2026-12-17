package com.foodfly.dto;

import com.fasterxml.jackson.annotation.JsonInclude;
import com.foodfly.dto.CartDtos.CartItemView;
import com.foodfly.dto.CartDtos.CartRestaurantSummary;
import com.foodfly.entity.DiscountType;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.Size;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;

public final class CheckoutDtos {

    private CheckoutDtos() {
    }

    public record CheckoutQuoteRequest(
        Long addressId,
        @Size(max = 40, message = "Coupon code cannot exceed 40 characters")
        String couponCode,
        @Min(value = 0, message = "Redeem points cannot be negative")
        Integer redeemPoints
    ) {
        public CheckoutQuoteRequest(Long addressId, String couponCode) {
            this(addressId, couponCode, null);
        }
    }

    @JsonInclude(JsonInclude.Include.NON_NULL)
    public record CouponSummaryView(
        String code,
        String description,
        DiscountType discountType,
        BigDecimal discountValue,
        BigDecimal minOrderAmount,
        BigDecimal maxDiscountAmount,
        Instant expiresAt
    ) {}

    @JsonInclude(JsonInclude.Include.NON_NULL)
    public record TaxBreakdownItem(
        String label,
        BigDecimal ratePercent,
        BigDecimal amount
    ) {}

    @JsonInclude(JsonInclude.Include.NON_NULL)
    public record BillSummaryView(
        BigDecimal itemSubtotal,
        BigDecimal itemDiscount,
        BigDecimal customizationTotal,
        BigDecimal netItemSubtotal,
        BigDecimal couponDiscount,
        int loyaltyPointsAvailable,
        int maxRedeemablePoints,
        int loyaltyPointsRedeemed,
        BigDecimal loyaltyDiscount,
        BigDecimal deliveryFee,
        BigDecimal packagingFee,
        BigDecimal taxableAmount,
        List<TaxBreakdownItem> taxBreakdown,
        BigDecimal totalTax,
        BigDecimal finalPayableAmount,
        boolean freeDeliveryApplied,
        BigDecimal freeDeliveryThreshold
    ) {}

    @JsonInclude(JsonInclude.Include.NON_NULL)
    public record CheckoutQuoteResponse(
        boolean validForCheckout,
        List<String> validationMessages,
        CartRestaurantSummary restaurant,
        AddressResponse selectedAddress,
        List<CartItemView> items,
        CouponSummaryView appliedCoupon,
        List<CouponSummaryView> availableCoupons,
        BillSummaryView bill
    ) {}
}
