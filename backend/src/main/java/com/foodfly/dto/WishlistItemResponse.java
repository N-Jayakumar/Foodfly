package com.foodfly.dto;

import com.fasterxml.jackson.annotation.JsonInclude;
import com.foodfly.entity.DietaryType;
import java.math.BigDecimal;
import java.time.Instant;

/**
 * Wishlist item view combining persisted customer bookmark metadata with live dish and restaurant status.
 */
@JsonInclude(JsonInclude.Include.NON_NULL)
public record WishlistItemResponse(
    Long id,
    Long foodItemId,
    Long restaurantId,
    String restaurantName,
    String restaurantLocality,
    boolean restaurantOpen,
    boolean restaurantActive,
    boolean restaurantApproved,
    Long categoryId,
    String categoryName,
    String name,
    String description,
    String imageUrl,
    BigDecimal price,
    BigDecimal discountPrice,
    BigDecimal effectivePrice,
    DietaryType dietaryType,
    int prepTimeMinutes,
    boolean foodAvailable,
    boolean orderable,
    String unavailableReason,
    boolean customizationEnabled,
    int availableStock,
    boolean trackInventory,
    Instant createdAt
) {}
