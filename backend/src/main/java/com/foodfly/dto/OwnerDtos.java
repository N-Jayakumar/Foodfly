package com.foodfly.dto;

import com.fasterxml.jackson.annotation.JsonInclude;
import com.foodfly.dto.InventoryAdjustRequest.InventoryHistoryResponse;
import com.foodfly.dto.InventoryAdjustRequest.InventoryItemResponse;
import com.foodfly.dto.OrderDtos.OrderItemView;
import com.foodfly.entity.OrderStatus;
import com.foodfly.entity.PaymentStatus;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;

public final class OwnerDtos {

    private OwnerDtos() {
    }

    public record OrderStatusTransitionRequest(
        @NotNull(message = "Target order status is required")
        OrderStatus targetStatus,

        @Size(max = 500, message = "Notes cannot exceed 500 characters")
        String notes
    ) {}

    @JsonInclude(JsonInclude.Include.NON_NULL)
    public record OrderStatusHistoryView(
        Long id,
        OrderStatus fromStatus,
        OrderStatus toStatus,
        String actorRole,
        String notes,
        Instant createdAt
    ) {}

    @JsonInclude(JsonInclude.Include.NON_NULL)
    public record OwnerOrderSummary(
        Long id,
        String orderNumber,
        OrderStatus orderStatus,
        PaymentStatus paymentStatus,
        BigDecimal totalAmount,
        int itemCount,
        String customerInstructions,
        Instant createdAt,
        Instant confirmedAt,
        Instant acceptedAt,
        Instant preparingAt,
        Instant readyAt,
        Instant cancelledAt
    ) {}

    @JsonInclude(JsonInclude.Include.NON_NULL)
    public record PagedOwnerOrdersResponse(
        List<OwnerOrderSummary> items,
        int page,
        int size,
        long totalItems,
        int totalPages
    ) {}

    @JsonInclude(JsonInclude.Include.NON_NULL)
    public record OwnerOrderDetail(
        Long id,
        String orderNumber,
        Long restaurantId,
        String restaurantName,
        OrderStatus orderStatus,
        PaymentStatus paymentStatus,
        String deliveryRecipientName,
        String deliveryPhone,
        String deliveryAddressLine,
        String customerInstructions,
        BigDecimal itemSubtotalAmount,
        BigDecimal itemDiscountAmount,
        String couponCode,
        BigDecimal couponDiscountAmount,
        BigDecimal deliveryFeeAmount,
        BigDecimal packagingFeeAmount,
        BigDecimal taxAmount,
        BigDecimal totalAmount,
        String paymentReference,
        String rejectionReason,
        Instant confirmedAt,
        Instant acceptedAt,
        Instant preparingAt,
        Instant readyAt,
        Instant cancelledAt,
        Instant createdAt,
        List<OrderItemView> items,
        List<OrderStatusHistoryView> statusHistory
    ) {}

    @JsonInclude(JsonInclude.Include.NON_NULL)
    public record DishSalesMetric(
        Long foodItemId,
        String foodName,
        long quantitySold,
        BigDecimal revenue
    ) {}

    @JsonInclude(JsonInclude.Include.NON_NULL)
    public record DailySalesPoint(
        String date,
        long orderCount,
        BigDecimal revenue
    ) {}

    @JsonInclude(JsonInclude.Include.NON_NULL)
    public record OwnerDashboardOverview(
        RestaurantResponse restaurant,
        long totalOrders,
        long todaysOrders,
        long pendingOrders,
        long acceptedOrders,
        long preparingOrders,
        long readyForPickupOrders,
        long completedOrders,
        long cancelledOrders,
        BigDecimal todaysSales,
        BigDecimal totalSales,
        BigDecimal averageOrderValue,
        long activeCategories,
        long totalFoodItems,
        long availableFoodItems,
        List<DishSalesMetric> bestSellingDishes,
        List<InventoryItemResponse> lowStockAlerts,
        List<InventoryHistoryResponse> recentInventoryHistory
    ) {}

    @JsonInclude(JsonInclude.Include.NON_NULL)
    public record OwnerAnalyticsResponse(
        BigDecimal dailySales,
        BigDecimal weeklySales,
        BigDecimal monthlySales,
        long orderCount,
        BigDecimal averageOrderValue,
        long cancelledOrders,
        List<DishSalesMetric> bestSellingFoods,
        List<DishSalesMetric> leastSellingFoods,
        List<DailySalesPoint> salesTrends
    ) {}
}
