package com.foodfly.dto;

import com.fasterxml.jackson.annotation.JsonInclude;
import java.util.List;

/**
 * Aggregated real-time data for the Customer Home discovery experience.
 */
@JsonInclude(JsonInclude.Include.NON_NULL)
public record CustomerHomeResponse(
    List<CuisineSummary> cuisines,
    List<RestaurantResponse> featuredRestaurants,
    List<RestaurantResponse> newlyAddedRestaurants,
    List<FoodItemResponse> popularFoods,
    List<FoodItemResponse> discountedFoods
) {
    public record CuisineSummary(
        String name,
        long restaurantCount
    ) {}
}
