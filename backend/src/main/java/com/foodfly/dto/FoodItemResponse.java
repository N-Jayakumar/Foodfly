package com.foodfly.dto;

import com.fasterxml.jackson.annotation.JsonInclude;
import com.foodfly.entity.DietaryType;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;

@JsonInclude(JsonInclude.Include.NON_NULL)
public record FoodItemResponse(
    Long id,
    Long restaurantId,
    String restaurantName,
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
    boolean available,
    boolean orderable,
    boolean bestseller,
    boolean featured,
    boolean customizationEnabled,
    int stockQuantity,
    int availableStock,
    int lowStockThreshold,
    boolean trackInventory,
    boolean lowStock,
    boolean outOfStock,
    List<CustomizationGroupResponse> customizationGroups,
    Instant createdAt,
    Instant updatedAt
) {}
