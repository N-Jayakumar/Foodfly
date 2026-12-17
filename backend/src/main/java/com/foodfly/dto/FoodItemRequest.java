package com.foodfly.dto;

import com.foodfly.entity.DietaryType;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.math.BigDecimal;

public record FoodItemRequest(
    @NotNull(message = "Category ID is required")
    Long categoryId,

    @NotBlank(message = "Food name is required")
    @Size(min = 2, max = 140, message = "Food name must be between 2 and 140 characters")
    String name,

    @NotBlank(message = "Description is required")
    @Size(min = 5, max = 2000, message = "Description must be between 5 and 2000 characters")
    String description,

    @Size(max = 512)
    String imageUrl,

    @NotNull(message = "Price is required")
    @DecimalMin(value = "0.00", message = "Price cannot be negative")
    BigDecimal price,

    @DecimalMin(value = "0.00", message = "Discount price cannot be negative")
    BigDecimal discountPrice,

    @NotNull(message = "Dietary type is required")
    DietaryType dietaryType,

    @Min(value = 1, message = "Preparation time must be at least 1 minute")
    @Max(value = 180, message = "Preparation time cannot exceed 180 minutes")
    int prepTimeMinutes,

    boolean available,
    boolean bestseller,
    boolean featured,
    boolean customizationEnabled,

    @Min(value = 0, message = "Stock quantity cannot be negative")
    int stockQuantity,

    @Min(value = 0, message = "Low-stock threshold cannot be negative")
    int lowStockThreshold,

    boolean trackInventory
) {}
