package com.foodfly.service;

import com.foodfly.dto.InventoryAdjustRequest.InventoryHistoryResponse;
import com.foodfly.dto.InventoryAdjustRequest.InventoryItemResponse;
import com.foodfly.dto.OwnerDtos.DailySalesPoint;
import com.foodfly.dto.OwnerDtos.DishSalesMetric;
import com.foodfly.dto.OwnerDtos.OwnerAnalyticsResponse;
import com.foodfly.dto.OwnerDtos.OwnerDashboardOverview;
import com.foodfly.entity.OrderEntity;
import com.foodfly.entity.OrderItemEntity;
import com.foodfly.entity.OrderStatus;
import com.foodfly.entity.PaymentStatus;
import com.foodfly.entity.RestaurantEntity;
import com.foodfly.entity.UserAccountEntity;
import com.foodfly.mapper.RestaurantMapper;
import com.foodfly.repository.FoodCategoryRepository;
import com.foodfly.repository.FoodItemRepository;
import com.foodfly.repository.InventoryHistoryRepository;
import com.foodfly.repository.InventoryItemRepository;
import com.foodfly.repository.OrderItemRepository;
import com.foodfly.repository.OrderRepository;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;
import jakarta.transaction.Transactional;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;

/**
 * Computes real MySQL-backed Restaurant Owner dashboard KPIs and revenue analytics.
 */
@ApplicationScoped
public class OwnerAnalyticsService {

    private static final ZoneId CHENNAI_ZONE = ZoneId.of("Asia/Kolkata");

    @Inject
    RestaurantService restaurantService;

    @Inject
    OrderRepository orderRepository;

    @Inject
    OrderItemRepository orderItemRepository;

    @Inject
    FoodCategoryRepository categoryRepository;

    @Inject
    FoodItemRepository foodItemRepository;

    @Inject
    InventoryItemRepository inventoryItemRepository;

    @Inject
    InventoryHistoryRepository inventoryHistoryRepository;

    @Transactional
    public OwnerDashboardOverview getDashboardOverview(UserAccountEntity owner, Long restaurantId) {
        RestaurantEntity restaurant = restaurantService.requireOwnedRestaurant(owner, restaurantId);
        List<OrderEntity> orders = orderRepository.findByRestaurantIdOrdered(restaurantId);

        LocalDate today = LocalDate.now(CHENNAI_ZONE);
        Instant startOfToday = today.atStartOfDay(CHENNAI_ZONE).toInstant();

        List<OrderEntity> visibleOrders = orders.stream()
            .filter(o -> o.getOrderStatus() != OrderStatus.PAYMENT_PENDING
                && o.getOrderStatus() != OrderStatus.PAYMENT_FAILED)
            .toList();

        long totalOrders = visibleOrders.size();
        long todaysOrders = visibleOrders.stream()
            .filter(o -> !o.getCreatedAt().isBefore(startOfToday))
            .count();

        long pendingOrders = visibleOrders.stream()
            .filter(o -> o.getOrderStatus() == OrderStatus.PLACED || o.getOrderStatus() == OrderStatus.CONFIRMED)
            .count();
        long acceptedOrders = visibleOrders.stream()
            .filter(o -> o.getOrderStatus() == OrderStatus.ACCEPTED)
            .count();
        long preparingOrders = visibleOrders.stream()
            .filter(o -> o.getOrderStatus() == OrderStatus.PREPARING)
            .count();
        long readyForPickupOrders = visibleOrders.stream()
            .filter(o -> o.getOrderStatus() == OrderStatus.READY_FOR_PICKUP)
            .count();
        long completedOrders = visibleOrders.stream()
            .filter(o -> o.getOrderStatus() == OrderStatus.DELIVERED)
            .count();
        long cancelledOrders = visibleOrders.stream()
            .filter(o -> o.getOrderStatus() == OrderStatus.CANCELLED || o.getOrderStatus() == OrderStatus.REJECTED)
            .count();

        List<OrderEntity> paidActiveOrders = visibleOrders.stream()
            .filter(o -> o.getPaymentStatus().isSettled()
                && o.getOrderStatus() != OrderStatus.CANCELLED
                && o.getOrderStatus() != OrderStatus.REJECTED)
            .toList();

        BigDecimal totalSales = paidActiveOrders.stream()
            .map(OrderEntity::getTotalAmount)
            .reduce(BigDecimal.ZERO, BigDecimal::add)
            .setScale(2, RoundingMode.HALF_UP);

        BigDecimal todaysSales = paidActiveOrders.stream()
            .filter(o -> !o.getCreatedAt().isBefore(startOfToday))
            .map(OrderEntity::getTotalAmount)
            .reduce(BigDecimal.ZERO, BigDecimal::add)
            .setScale(2, RoundingMode.HALF_UP);

        BigDecimal averageOrderValue = paidActiveOrders.isEmpty()
            ? BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP)
            : totalSales.divide(BigDecimal.valueOf(paidActiveOrders.size()), 2, RoundingMode.HALF_UP);

        List<DishSalesMetric> bestSellingDishes = computeDishMetrics(paidActiveOrders).stream()
            .sorted(Comparator.comparingLong(DishSalesMetric::quantitySold).reversed()
                .thenComparing(DishSalesMetric::revenue).reversed())
            .limit(5)
            .toList();

        long activeCategories = categoryRepository.list("restaurant.id = ?1 and active = true", restaurantId).size();
        var foods = foodItemRepository.findByRestaurantId(restaurantId);
        long totalFoodItems = foods.size();
        long availableFoodItems = foods.stream().filter(f -> f.isAvailable()).count();

        List<InventoryItemResponse> lowStockAlerts = inventoryItemRepository
            .findLowStockByRestaurantId(restaurantId)
            .stream()
            .map(RestaurantMapper::toInventoryItemResponse)
            .toList();

        List<InventoryHistoryResponse> recentHistory = inventoryHistoryRepository
            .findByRestaurantId(restaurantId, 0, 8)
            .stream()
            .map(RestaurantMapper::toInventoryHistoryResponse)
            .toList();

        return new OwnerDashboardOverview(
            RestaurantMapper.toRestaurantResponse(restaurant, restaurant.getOwner().getEmail()),
            totalOrders,
            todaysOrders,
            pendingOrders,
            acceptedOrders,
            preparingOrders,
            readyForPickupOrders,
            completedOrders,
            cancelledOrders,
            todaysSales,
            totalSales,
            averageOrderValue,
            activeCategories,
            totalFoodItems,
            availableFoodItems,
            bestSellingDishes,
            lowStockAlerts,
            recentHistory
        );
    }

    @Transactional
    public OwnerAnalyticsResponse getAnalytics(UserAccountEntity owner, Long restaurantId) {
        restaurantService.requireOwnedRestaurant(owner, restaurantId);
        List<OrderEntity> orders = orderRepository.findByRestaurantIdOrdered(restaurantId);

        LocalDate today = LocalDate.now(CHENNAI_ZONE);
        Instant startOfToday = today.atStartOfDay(CHENNAI_ZONE).toInstant();
        Instant startOfWeek = today.minusDays(6).atStartOfDay(CHENNAI_ZONE).toInstant();
        Instant startOfMonth = today.minusDays(29).atStartOfDay(CHENNAI_ZONE).toInstant();

        long cancelledOrders = orders.stream()
            .filter(o -> o.getOrderStatus() == OrderStatus.CANCELLED || o.getOrderStatus() == OrderStatus.REJECTED)
            .count();

        List<OrderEntity> paidOrders = orders.stream()
            .filter(o -> o.getPaymentStatus().isSettled()
                && o.getOrderStatus() != OrderStatus.CANCELLED
                && o.getOrderStatus() != OrderStatus.REJECTED)
            .toList();

        BigDecimal dailySales = sumSalesSince(paidOrders, startOfToday);
        BigDecimal weeklySales = sumSalesSince(paidOrders, startOfWeek);
        BigDecimal monthlySales = sumSalesSince(paidOrders, startOfMonth);

        long orderCount = paidOrders.size();
        BigDecimal totalRevenue = paidOrders.stream()
            .map(OrderEntity::getTotalAmount)
            .reduce(BigDecimal.ZERO, BigDecimal::add)
            .setScale(2, RoundingMode.HALF_UP);
        BigDecimal averageOrderValue = orderCount == 0
            ? BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP)
            : totalRevenue.divide(BigDecimal.valueOf(orderCount), 2, RoundingMode.HALF_UP);

        List<DishSalesMetric> allDishMetrics = computeDishMetrics(paidOrders);
        List<DishSalesMetric> bestSellingFoods = allDishMetrics.stream()
            .sorted(Comparator.comparingLong(DishSalesMetric::quantitySold).reversed()
                .thenComparing(DishSalesMetric::revenue).reversed())
            .limit(5)
            .toList();
        List<DishSalesMetric> leastSellingFoods = allDishMetrics.stream()
            .sorted(Comparator.comparingLong(DishSalesMetric::quantitySold)
                .thenComparing(DishSalesMetric::revenue))
            .limit(5)
            .toList();

        Map<LocalDate, List<OrderEntity>> byDate = new TreeMap<>();
        for (OrderEntity order : paidOrders) {
            LocalDate date = order.getCreatedAt().atZone(CHENNAI_ZONE).toLocalDate();
            byDate.computeIfAbsent(date, k -> new java.util.ArrayList<>()).add(order);
        }

        List<DailySalesPoint> trends = byDate.entrySet().stream()
            .map(entry -> new DailySalesPoint(
                entry.getKey().toString(),
                entry.getValue().size(),
                entry.getValue().stream()
                    .map(OrderEntity::getTotalAmount)
                    .reduce(BigDecimal.ZERO, BigDecimal::add)
                    .setScale(2, RoundingMode.HALF_UP)
            ))
            .toList();

        return new OwnerAnalyticsResponse(
            dailySales,
            weeklySales,
            monthlySales,
            orderCount,
            averageOrderValue,
            cancelledOrders,
            bestSellingFoods,
            leastSellingFoods,
            trends
        );
    }

    private BigDecimal sumSalesSince(List<OrderEntity> paidOrders, Instant since) {
        return paidOrders.stream()
            .filter(o -> !o.getCreatedAt().isBefore(since))
            .map(OrderEntity::getTotalAmount)
            .reduce(BigDecimal.ZERO, BigDecimal::add)
            .setScale(2, RoundingMode.HALF_UP);
    }

    private List<DishSalesMetric> computeDishMetrics(List<OrderEntity> paidOrders) {
        Map<Long, DishAccumulator> accumulators = new HashMap<>();
        for (OrderEntity order : paidOrders) {
            List<OrderItemEntity> items = orderItemRepository.findByOrderId(order.getId());
            for (OrderItemEntity item : items) {
                long foodId = item.getFoodItem().getId();
                DishAccumulator acc = accumulators.computeIfAbsent(
                    foodId,
                    k -> new DishAccumulator(foodId, item.getFoodNameSnapshot())
                );
                acc.quantity += item.getQuantity();
                acc.revenue = acc.revenue.add(item.getLineTotal());
            }
        }
        return accumulators.values().stream()
            .map(a -> new DishSalesMetric(
                a.foodId,
                a.name,
                a.quantity,
                a.revenue.setScale(2, RoundingMode.HALF_UP)
            ))
            .toList();
    }

    private static final class DishAccumulator {
        final long foodId;
        final String name;
        long quantity = 0;
        BigDecimal revenue = BigDecimal.ZERO;

        DishAccumulator(long foodId, String name) {
            this.foodId = foodId;
            this.name = name;
        }
    }
}
