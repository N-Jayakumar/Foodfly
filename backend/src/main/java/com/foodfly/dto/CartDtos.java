package com.foodfly.dto;

import com.fasterxml.jackson.annotation.JsonInclude;
import com.foodfly.entity.DietaryType;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;

public final class CartDtos {

    private CartDtos() {
    }

    public record AddCartItemRequest(
        @NotNull(message = "Food item ID is required")
        Long foodItemId,

        List<Long> selectedOptionIds,

        @Min(value = 1, message = "Quantity must be at least 1")
        @Max(value = 50, message = "Quantity cannot exceed 50")
        int quantity,

        Boolean replaceExistingCart
    ) {}

    public record UpdateCartItemRequest(
        @Min(value = 1, message = "Quantity must be at least 1")
        @Max(value = 50, message = "Quantity cannot exceed 50")
        int quantity,

        List<Long> selectedOptionIds
    ) {}

    public record ApplyCouponRequest(
        @Size(max = 40, message = "Coupon code cannot exceed 40 characters")
        String couponCode
    ) {}

    @JsonInclude(JsonInclude.Include.NON_NULL)
    public record CartCustomizationView(
        Long optionId,
        String groupName,
        String optionName,
        BigDecimal additionalPrice
    ) {}

    @JsonInclude(JsonInclude.Include.NON_NULL)
    public record CartItemView(
        Long id,
        Long foodItemId,
        String name,
        String imageUrl,
        DietaryType dietaryType,
        BigDecimal originalPrice,
        BigDecimal effectiveBasePrice,
        BigDecimal customizationTotalPerUnit,
        BigDecimal unitPrice,
        int quantity,
        BigDecimal lineTotal,
        boolean orderable,
        String unavailableReason,
        int availableStock,
        boolean trackInventory,
        List<CartCustomizationView> selectedCustomizations
    ) {}

    @JsonInclude(JsonInclude.Include.NON_NULL)
    public record CartRestaurantSummary(
        Long id,
        String name,
        String locality,
        String logoUrl,
        boolean open,
        boolean active,
        BigDecimal minimumOrderAmount,
        int estimatedPrepMinutes
    ) {}

    @JsonInclude(JsonInclude.Include.NON_NULL)
    public record CartResponse(
        Long cartId,
        CartRestaurantSummary restaurant,
        List<CartItemView> items,
        int totalItemsCount,
        BigDecimal originalItemsTotal,
        BigDecimal itemDiscountTotal,
        BigDecimal subtotalAmount,
        String appliedCouponCode,
        boolean hasUnavailableItems,
        Instant updatedAt
    ) {}
}
