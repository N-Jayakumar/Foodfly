package com.foodfly.dto;

import com.fasterxml.jackson.annotation.JsonInclude;
import java.time.Instant;

@JsonInclude(JsonInclude.Include.NON_NULL)
public record FoodCategoryResponse(
    Long id,
    Long restaurantId,
    String name,
    String description,
    String imageUrl,
    int displayOrder,
    boolean active,
    long itemCount,
    Instant createdAt,
    Instant updatedAt
) {}
