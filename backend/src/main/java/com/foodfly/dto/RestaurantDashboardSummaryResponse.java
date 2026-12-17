package com.foodfly.dto;

import com.foodfly.dto.InventoryAdjustRequest.InventoryHistoryResponse;
import com.foodfly.dto.InventoryAdjustRequest.InventoryItemResponse;
import java.util.List;

public record RestaurantDashboardSummaryResponse(
    RestaurantResponse restaurant,
    long totalCategories,
    long activeCategories,
    long totalFoodItems,
    long availableFoodItems,
    long outOfStockFoodItems,
    long lowStockAlertsCount,
    List<InventoryItemResponse> lowStockAlerts,
    List<InventoryHistoryResponse> recentInventoryActivity
) {}
