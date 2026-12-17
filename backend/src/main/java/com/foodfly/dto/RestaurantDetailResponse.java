package com.foodfly.dto;

import java.time.LocalTime;
import java.util.List;

public record RestaurantDetailResponse(
    RestaurantResponse restaurant,
    List<OperatingHourView> operatingHours,
    List<FoodCategoryResponse> categories,
    List<FoodItemResponse> menuItems
) {
    public record OperatingHourView(
        int dayOfWeek,
        LocalTime openTime,
        LocalTime closeTime,
        boolean closed
    ) {}
}
