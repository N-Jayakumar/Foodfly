package com.foodfly.dto;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record FoodCategoryRequest(
    @NotBlank(message = "Category name is required")
    @Size(min = 2, max = 80, message = "Category name must be between 2 and 80 characters")
    String name,

    @Size(max = 255, message = "Description cannot exceed 255 characters")
    String description,

    @Size(max = 512, message = "Image URL cannot exceed 512 characters")
    String imageUrl,

    @Min(value = 0, message = "Display order cannot be negative")
    int displayOrder,

    boolean active
) {}
