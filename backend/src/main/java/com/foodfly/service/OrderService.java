package com.foodfly.service;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.foodfly.config.FoodFlyConfig;
import com.foodfly.dto.CartDtos.AddCartItemRequest;
import com.foodfly.dto.CartDtos.CartResponse;
import com.foodfly.dto.CheckoutDtos.TaxBreakdownItem;
import com.foodfly.dto.OrderDtos.OrderDetailView;
import com.foodfly.dto.OrderDtos.OrderItemCustomizationView;
import com.foodfly.dto.OrderDtos.OrderItemView;
import com.foodfly.dto.OrderDtos.OrderSummaryItemPreview;
import com.foodfly.dto.OrderDtos.OrderSummaryView;
import com.foodfly.dto.OrderDtos.ReorderItemOutcome;
import com.foodfly.dto.OrderDtos.ReorderResult;
import com.foodfly.entity.OrderEntity;
import com.foodfly.entity.OrderItemCustomizationEntity;
import com.foodfly.entity.OrderItemEntity;
import com.foodfly.entity.OrderStatus;
import com.foodfly.entity.OrderStatusHistoryEntity;
import com.foodfly.entity.PaymentEntity;
import com.foodfly.entity.PaymentMethod;
import com.foodfly.entity.PaymentStatus;
import com.foodfly.entity.RefundRequestEntity;
import com.foodfly.entity.RefundStatus;
import com.foodfly.entity.UserAccountEntity;
import com.foodfly.exception.ApiException;
import com.foodfly.exception.ErrorCode;
import com.foodfly.repository.OrderItemCustomizationRepository;
import com.foodfly.repository.OrderItemRepository;
import com.foodfly.repository.OrderRepository;
import com.foodfly.repository.OrderStatusHistoryRepository;
import com.foodfly.repository.PaymentRepository;
import com.foodfly.repository.RefundRequestRepository;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;
import jakarta.transaction.Transactional;
import jakarta.ws.rs.core.Response;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * Provides customer order history and immutable order detail snapshots.
 */
@ApplicationScoped
public class OrderService {

    @Inject
    OrderRepository orderRepository;

    @Inject
    OrderItemRepository orderItemRepository;

    @Inject
    OrderItemCustomizationRepository orderItemCustomizationRepository;

    @Inject
    PaymentRepository paymentRepository;

    @Inject
    ObjectMapper objectMapper;

    @Inject
    CartService cartService;

    @Inject
    InventoryService inventoryService;

    @Inject
    OrderStatusHistoryRepository orderStatusHistoryRepository;

    @Inject
    AuditService auditService;

    @Inject
    NotificationService notificationService;

    @Inject
    RefundRequestRepository refundRequestRepository;

    @Inject
    LoyaltyService loyaltyService;

    @Inject
    FoodFlyConfig foodFlyConfig;

    @Transactional
    public List<OrderSummaryView> listMyOrders(UserAccountEntity customer) {
        List<OrderEntity> orders = orderRepository.findByUserIdOrdered(customer.getId());
        if (orders.isEmpty()) {
            return List.of();
        }
        List<Long> orderIds = orders.stream().map(OrderEntity::getId).toList();
        List<Object[]> itemRows = orderItemRepository.getEntityManager().createQuery(
            "SELECT oi.order.id, oi.foodItem.id, oi.foodNameSnapshot, fi.imageUrl, oi.quantity "
                + "FROM OrderItemEntity oi LEFT JOIN oi.foodItem fi "
                + "WHERE oi.order.id IN :ids ORDER BY oi.id ASC",
            Object[].class
        ).setParameter("ids", orderIds).getResultList();
        java.util.Map<Long, Integer> countsByOrder = new java.util.HashMap<>();
        java.util.Map<Long, List<OrderSummaryItemPreview>> itemsByOrder = new java.util.HashMap<>();
        for (Object[] row : itemRows) {
            Long oid = ((Number) row[0]).longValue();
            Long foodItemId = row[1] == null ? null : ((Number) row[1]).longValue();
            String foodName = (String) row[2];
            String imageUrl = (String) row[3];
            int qty = ((Number) row[4]).intValue();
            countsByOrder.merge(oid, qty, Integer::sum);
            itemsByOrder.computeIfAbsent(oid, ignored -> new java.util.ArrayList<>())
                .add(new OrderSummaryItemPreview(foodItemId, foodName, imageUrl, qty));
        }
        return orders.stream()
            .map(order -> new OrderSummaryView(
                order.getId(),
                order.getOrderNumber(),
                order.getRestaurant().getId(),
                order.getRestaurantNameSnapshot(),
                order.getRestaurantLocalitySnapshot(),
                order.getRestaurant().getLogoUrl(),
                order.getOrderStatus(),
                order.getPaymentStatus(),
                order.getPaymentMethod(),
                order.getTotalAmount(),
                countsByOrder.getOrDefault(order.getId(), 0),
                order.getConfirmedAt(),
                order.getCreatedAt(),
                itemsByOrder.getOrDefault(order.getId(), List.of())
            ))
            .toList();
    }

    @Transactional
    public OrderDetailView getMyOrderDetail(UserAccountEntity customer, Long orderId) {
        OrderEntity order = orderRepository.findByIdOptional(orderId)
            .orElseThrow(() -> new ApiException(
                Response.Status.NOT_FOUND,
                ErrorCode.RESOURCE_NOT_FOUND,
                "Order not found"
            ));
        if (!order.getUser().getId().equals(customer.getId())) {
            throw new ApiException(
                Response.Status.FORBIDDEN,
                ErrorCode.FORBIDDEN,
                "You do not have permission to view this order"
            );
        }
        return toOrderDetailView(order);
    }

    @Transactional
    public ReorderResult reorderToCart(UserAccountEntity customer, Long orderId) {
        OrderEntity order = orderRepository.findByIdOptional(orderId)
            .orElseThrow(() -> new ApiException(
                Response.Status.NOT_FOUND,
                ErrorCode.RESOURCE_NOT_FOUND,
                "Order not found"
            ));
        if (!order.getUser().getId().equals(customer.getId())) {
            throw new ApiException(
                Response.Status.FORBIDDEN,
                ErrorCode.FORBIDDEN,
                "You do not have permission to reorder this order"
            );
        }
        if (order.getRestaurant() == null || !order.getRestaurant().isActive() || !order.getRestaurant().isOpen()) {
            throw new ApiException(
                Response.Status.CONFLICT,
                ErrorCode.CONFLICT,
                "Restaurant is currently closed or unavailable for reorder"
            );
        }
        List<OrderItemEntity> items = orderItemRepository.findByOrderId(order.getId());
        if (items.isEmpty()) {
            throw new ApiException(
                Response.Status.BAD_REQUEST,
                ErrorCode.VALIDATION_ERROR,
                "This order has no items to reorder"
            );
        }

        List<ReorderItemOutcome> addedItems = new ArrayList<>();
        List<ReorderItemOutcome> unavailableItems = new ArrayList<>();

        cartService.clearCart(customer);
        CartResponse latestCart = null;
        for (OrderItemEntity item : items) {
            if (item.getFoodItem() == null || !item.getFoodItem().isAvailable()) {
                unavailableItems.add(new ReorderItemOutcome(
                    item.getFoodItem() == null ? null : item.getFoodItem().getId(),
                    item.getFoodNameSnapshot(),
                    item.getQuantity(),
                    "UNAVAILABLE",
                    "Dish is currently unavailable"
                ));
                continue;
            }
            List<Long> optionIds = orderItemCustomizationRepository.findByOrderItemId(item.getId())
                .stream()
                .map(OrderItemCustomizationEntity::getOptionId)
                .toList();
            try {
                latestCart = cartService.addItem(
                    customer,
                    new AddCartItemRequest(item.getFoodItem().getId(), optionIds, item.getQuantity(), addedItems.isEmpty())
                );
                addedItems.add(new ReorderItemOutcome(
                    item.getFoodItem().getId(),
                    item.getFoodNameSnapshot(),
                    item.getQuantity(),
                    "ADDED",
                    null
                ));
            } catch (ApiException ex) {
                unavailableItems.add(new ReorderItemOutcome(
                    item.getFoodItem().getId(),
                    item.getFoodNameSnapshot(),
                    item.getQuantity(),
                    "UNAVAILABLE",
                    ex.getMessage()
                ));
            }
        }
        if (addedItems.isEmpty() || latestCart == null) {
            throw new ApiException(
                Response.Status.CONFLICT,
                ErrorCode.CONFLICT,
                "All items from this order are currently unavailable for reorder"
            );
        }
        String summaryMessage = unavailableItems.isEmpty()
            ? addedItems.size() + " item(s) added to your cart at current prices."
            : addedItems.size() + " item(s) added to cart; " + unavailableItems.size() + " unavailable item(s) skipped.";
        return new ReorderResult(latestCart, addedItems, unavailableItems, summaryMessage);
    }

    @Transactional
    public OrderDetailView cancelMyOrder(
        UserAccountEntity customer,
        Long orderId,
        String reason,
        String explanation,
        String ipAddress
    ) {
        OrderEntity order = orderRepository.findByIdForUpdate(orderId)
            .orElseThrow(() -> new ApiException(
                Response.Status.NOT_FOUND,
                ErrorCode.RESOURCE_NOT_FOUND,
                "Order not found"
            ));
        if (!order.getUser().getId().equals(customer.getId())) {
            throw new ApiException(
                Response.Status.FORBIDDEN,
                ErrorCode.FORBIDDEN,
                "You do not have permission to cancel this order"
            );
        }
        OrderStatus current = order.getOrderStatus();
        if (current == OrderStatus.CANCELLED) {
            throw new ApiException(
                Response.Status.CONFLICT,
                ErrorCode.CONFLICT,
                "Order has already been cancelled"
            );
        }
        if (!isOrderCancellable(order)) {
            throw new ApiException(
                Response.Status.CONFLICT,
                ErrorCode.CONFLICT,
                "Order cannot be cancelled at this stage (status: " + current + ")"
            );
        }

        Instant now = Instant.now();
        order.setOrderStatus(OrderStatus.CANCELLED);
        order.setCancelledAt(now);
        String baseReason = reason != null && !reason.isBlank() ? reason.trim() : "Cancelled by customer";
        String extra = explanation != null && !explanation.isBlank() ? explanation.trim() : null;
        String note = extra == null ? baseReason : baseReason + " — " + extra;
        order.setRejectionReason(note);

        List<OrderItemEntity> items = orderItemRepository.findByOrderId(order.getId());
        for (OrderItemEntity item : items) {
            inventoryService.restockCancelledOrderIdempotent(
                customer,
                item.getFoodItem().getId(),
                item.getQuantity(),
                "order-cancel-restock-" + order.getId() + "-" + item.getFoodItem().getId(),
                order.getOrderNumber(),
                note
            );
        }

        loyaltyService.restoreRedeemedPointsForOrderIdempotent(order, note);
        loyaltyService.reverseEarnedPointsForOrderIdempotent(order, java.math.BigDecimal.ONE, "cancel", note);

        // Payment & Refund Safety: COD cancels without creating a fake refund;
        // captured prepaid Razorpay orders create an idempotent REQUESTED refund awaiting gateway confirmation.
        if (order.getPaymentMethod() != PaymentMethod.COD && order.getPaymentStatus() == PaymentStatus.CAPTURED) {
            PaymentEntity payment = paymentRepository.findByOrderId(order.getId()).orElse(null);
            if (payment != null && !refundRequestRepository.existsActiveOrCompletedForPayment(payment.getId())) {
                RefundRequestEntity refund = new RefundRequestEntity();
                refund.setOrder(order);
                refund.setPayment(payment);
                refund.setRequestedByUser(customer);
                refund.setAmountPaise(payment.getAmountPaise());
                refund.setReason(note);
                refund.setStatus(RefundStatus.REQUESTED);
                refundRequestRepository.persist(refund);
            }
        }

        OrderStatusHistoryEntity history = new OrderStatusHistoryEntity();
        history.setOrder(order);
        history.setFromStatus(current);
        history.setToStatus(OrderStatus.CANCELLED);
        history.setChangedByUser(customer);
        history.setActorRole("CUSTOMER");
        history.setNotes(note);
        orderStatusHistoryRepository.persist(history);

        auditService.record(
            customer,
            "CUSTOMER",
            "CUSTOMER_ORDER_CANCELLED",
            "ORDER",
            order.getOrderNumber(),
            ipAddress,
            "{\"reason\":\"" + note.replace("\"", "'") + "\"}"
        );

        if (order.getRestaurant().getOwner() != null) {
            notificationService.createAndPush(
                order.getRestaurant().getOwner(),
                "ORDER_CANCELLED",
                "Order Cancelled by Customer",
                "Order " + order.getOrderNumber() + " was cancelled by the customer (" + baseReason + ").",
                "ORDER",
                String.valueOf(order.getId()),
                "ORDER_" + order.getId() + "_CUST_CANCELLED"
            );
        }

        return toOrderDetailView(order);
    }

    private boolean isOrderCancellable(OrderEntity order) {
        Set<OrderStatus> allowed = Arrays.stream(foodFlyConfig.orders().cancellableStatuses().split(","))
            .map(String::trim)
            .filter(s -> !s.isEmpty())
            .map(OrderStatus::valueOf)
            .collect(Collectors.toSet());
        if (!allowed.contains(order.getOrderStatus())) {
            return false;
        }
        long maxMinutes = foodFlyConfig.orders().maxCancelMinutes();
        if (maxMinutes > 0 && order.getCreatedAt() != null) {
            long elapsed = Duration.between(order.getCreatedAt(), Instant.now()).toMinutes();
            return elapsed <= maxMinutes;
        }
        return true;
    }

    public OrderDetailView toOrderDetailView(OrderEntity order) {
        List<OrderItemView> itemViews = orderItemRepository.findByOrderId(order.getId()).stream()
            .map(item -> {
                List<OrderItemCustomizationView> customViews = orderItemCustomizationRepository
                    .findByOrderItemId(item.getId())
                    .stream()
                    .map(c -> new OrderItemCustomizationView(
                        c.getOptionId(),
                        c.getGroupNameSnapshot(),
                        c.getOptionNameSnapshot(),
                        c.getAdditionalPriceSnapshot()
                    ))
                    .toList();
                return new OrderItemView(
                    item.getId(),
                    item.getFoodItem().getId(),
                    item.getFoodNameSnapshot(),
                    item.getFoodItem().getImageUrl(),
                    item.getDietaryTypeSnapshot(),
                    item.getUnitBasePrice(),
                    item.getUnitCustomizationPrice(),
                    item.getUnitFinalPrice(),
                    item.getQuantity(),
                    item.getLineTotal(),
                    customViews
                );
            })
            .toList();

        PaymentEntity payment = paymentRepository.findByOrderId(order.getId()).orElse(null);
        String refundStatus = refundRequestRepository.findLatestByOrderId(order.getId())
            .map(r -> r.getStatus().name())
            .orElse(null);

        List<TaxBreakdownItem> taxBreakdown = parseTaxBreakdown(order.getTaxBreakdownJson());
        Integer earnedPts = orderItemRepository.getEntityManager().createQuery(
            "SELECT COALESCE(SUM(t.points), 0) FROM LoyaltyTransactionEntity t "
                + "WHERE t.order.id = :oid AND t.transactionType = 'EARN' AND t.points > 0",
            Long.class
        ).setParameter("oid", order.getId()).getSingleResult().intValue();

        return new OrderDetailView(
            order.getId(),
            order.getOrderNumber(),
            order.getRestaurant().getId(),
            order.getRestaurantNameSnapshot(),
            order.getRestaurantLocalitySnapshot(),
            order.getRestaurant().getLogoUrl(),
            order.getDeliveryRecipientName(),
            order.getDeliveryPhone(),
            order.getDeliveryAddressLine(),
            order.getItemSubtotalAmount(),
            order.getItemDiscountAmount(),
            order.getCouponCode(),
            order.getCouponDiscountAmount(),
            order.getLoyaltyPointsRedeemed(),
            order.getLoyaltyDiscountAmount(),
            earnedPts == null ? 0 : earnedPts,
            order.getDeliveryFeeAmount(),
            order.getPackagingFeeAmount(),
            order.getTaxAmount(),
            taxBreakdown,
            order.getTotalAmount(),
            order.getOrderStatus(),
            order.getPaymentStatus(),
            order.getPaymentMethod(),
            payment == null ? null : payment.getPaymentReference(),
            payment == null ? null : payment.getRazorpayOrderId(),
            payment == null ? null : payment.getRazorpayPaymentId(),
            order.getCustomerInstructions(),
            order.getConfirmedAt(),
            order.getAcceptedAt(),
            order.getPreparingAt(),
            order.getReadyAt(),
            order.getPickedUpAt(),
            order.getDeliveredAt(),
            order.getCreatedAt(),
            order.getRejectionReason(),
            order.getCancelledAt(),
            refundStatus,
            isOrderCancellable(order),
            itemViews
        );
    }

    private List<TaxBreakdownItem> parseTaxBreakdown(String json) {
        if (json == null || json.isBlank()) {
            return List.of();
        }
        try {
            return objectMapper.readValue(json, new TypeReference<List<TaxBreakdownItem>>() {});
        } catch (Exception ignored) {
            return List.of();
        }
    }
}
