package com.foodfly.service;

import com.foodfly.dto.OrderDtos.OrderItemCustomizationView;
import com.foodfly.dto.OrderDtos.OrderItemView;
import com.foodfly.dto.OwnerDtos.OrderStatusHistoryView;
import com.foodfly.dto.OwnerDtos.OrderStatusTransitionRequest;
import com.foodfly.dto.OwnerDtos.OwnerOrderDetail;
import com.foodfly.dto.OwnerDtos.OwnerOrderSummary;
import com.foodfly.dto.OwnerDtos.PagedOwnerOrdersResponse;
import com.foodfly.entity.DeliveryAssignmentEntity;
import com.foodfly.entity.DeliveryAssignmentStatus;
import com.foodfly.entity.OrderEntity;
import com.foodfly.entity.OrderItemEntity;
import com.foodfly.entity.OrderStatus;
import com.foodfly.entity.OrderStatusHistoryEntity;
import com.foodfly.entity.PaymentEntity;
import com.foodfly.entity.PaymentStatus;
import com.foodfly.entity.RestaurantApprovalStatus;
import com.foodfly.entity.RestaurantEntity;
import com.foodfly.entity.UserAccountEntity;
import com.foodfly.exception.ApiException;
import com.foodfly.exception.ErrorCode;
import com.foodfly.repository.DeliveryAssignmentRepository;
import com.foodfly.repository.OrderItemCustomizationRepository;
import com.foodfly.repository.OrderItemRepository;
import com.foodfly.repository.OrderRepository;
import com.foodfly.repository.OrderStatusHistoryRepository;
import com.foodfly.repository.PaymentRepository;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;
import jakarta.transaction.Transactional;
import jakarta.ws.rs.core.Response;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

/**
 * Manages Restaurant Owner order listing, filtering, detail inspection, and strict lifecycle transitions.
 */
@ApplicationScoped
public class OwnerOrderService {

    private static final Set<OrderStatus> INITIAL_OWNER_QUEUE_STATUSES = Set.of(
        OrderStatus.PLACED,
        OrderStatus.CONFIRMED
    );

    @Inject
    RestaurantService restaurantService;

    @Inject
    OrderRepository orderRepository;

    @Inject
    OrderItemRepository orderItemRepository;

    @Inject
    OrderItemCustomizationRepository orderItemCustomizationRepository;

    @Inject
    OrderStatusHistoryRepository orderStatusHistoryRepository;

    @Inject
    NotificationService notificationService;

    @Inject
    RealtimeHubService realtimeHub;

    @Inject
    PaymentRepository paymentRepository;

    @Inject
    AuditService auditService;

    @Inject
    DeliveryAssignmentRepository deliveryAssignmentRepository;

    @Transactional
    public PagedOwnerOrdersResponse listOrders(
        UserAccountEntity owner,
        Long restaurantId,
        OrderStatus statusFilter,
        String search,
        String sortBy,
        int page,
        int size
    ) {
        restaurantService.requireOwnedRestaurant(owner, restaurantId);

        List<OrderEntity> all = orderRepository.findByRestaurantIdOrdered(restaurantId);
        String normalizedSearch = search == null ? "" : search.trim().toLowerCase(Locale.ROOT);

        List<OrderEntity> filtered = all.stream()
            .filter(o -> {
                if (statusFilter == null) {
                    return o.getOrderStatus() != OrderStatus.PAYMENT_PENDING
                        && o.getOrderStatus() != OrderStatus.PAYMENT_FAILED;
                }
                if (statusFilter == OrderStatus.PLACED || statusFilter == OrderStatus.CONFIRMED) {
                    return o.getOrderStatus() == statusFilter;
                }
                return o.getOrderStatus() == statusFilter;
            })
            .filter(o -> normalizedSearch.isEmpty()
                || o.getOrderNumber().toLowerCase(Locale.ROOT).contains(normalizedSearch))
            .sorted(resolveComparator(sortBy))
            .toList();

        int safePage = Math.max(0, page);
        int safeSize = Math.max(1, Math.min(size, 50));
        int totalItems = filtered.size();
        int totalPages = totalItems == 0 ? 0 : (int) Math.ceil((double) totalItems / safeSize);
        int fromIndex = Math.min(safePage * safeSize, totalItems);
        int toIndex = Math.min(fromIndex + safeSize, totalItems);

        List<OwnerOrderSummary> pageItems = filtered.subList(fromIndex, toIndex).stream()
            .map(o -> {
                int itemCount = orderItemRepository.findByOrderId(o.getId()).stream()
                    .mapToInt(OrderItemEntity::getQuantity)
                    .sum();
                return new OwnerOrderSummary(
                    o.getId(),
                    o.getOrderNumber(),
                    o.getOrderStatus(),
                    o.getPaymentStatus(),
                    o.getTotalAmount(),
                    itemCount,
                    o.getCustomerInstructions(),
                    o.getCreatedAt(),
                    o.getConfirmedAt(),
                    o.getAcceptedAt(),
                    o.getPreparingAt(),
                    o.getReadyAt(),
                    o.getCancelledAt()
                );
            })
            .toList();

        return new PagedOwnerOrdersResponse(pageItems, safePage, safeSize, totalItems, totalPages);
    }

    @Transactional
    public OwnerOrderDetail getOrderDetail(UserAccountEntity owner, Long restaurantId, Long orderId) {
        restaurantService.requireOwnedRestaurant(owner, restaurantId);
        OrderEntity order = requireOrderInRestaurant(orderId, restaurantId, false);
        return toOwnerOrderDetail(order);
    }

    @Transactional
    public OwnerOrderDetail transitionOrderStatus(
        UserAccountEntity owner,
        Long restaurantId,
        Long orderId,
        OrderStatusTransitionRequest request,
        String ipAddress
    ) {
        RestaurantEntity restaurant = restaurantService.requireOwnedRestaurant(owner, restaurantId);
        OrderEntity order = requireOrderInRestaurant(orderId, restaurantId, true);

        OrderStatus current = order.getOrderStatus();
        OrderStatus target = request.targetStatus();

        if (target == OrderStatus.DELIVERED) {
            throw new ApiException(
                Response.Status.FORBIDDEN,
                ErrorCode.FORBIDDEN,
                "Restaurant owners cannot mark orders as DELIVERED"
            );
        }
        if (target == OrderStatus.PAYMENT_PENDING
            || target == OrderStatus.PAYMENT_FAILED
            || target == OrderStatus.PLACED
            || target == OrderStatus.CONFIRMED) {
            throw new ApiException(
                Response.Status.BAD_REQUEST,
                ErrorCode.VALIDATION_ERROR,
                "Invalid owner target order status: " + target
            );
        }
        if (current == target) {
            throw new ApiException(
                Response.Status.CONFLICT,
                ErrorCode.CONFLICT,
                "Order is already in status " + current
            );
        }
        if (!order.isProcessablePayment()) {
            throw new ApiException(
                Response.Status.CONFLICT,
                ErrorCode.CONFLICT,
                "Order cannot be processed because payment is not verified"
            );
        }

        boolean validTransition = switch (current) {
            case PLACED, CONFIRMED -> target == OrderStatus.ACCEPTED
                || target == OrderStatus.REJECTED
                || target == OrderStatus.CANCELLED;
            case ACCEPTED -> target == OrderStatus.PREPARING || target == OrderStatus.CANCELLED;
            case PREPARING -> target == OrderStatus.READY_FOR_PICKUP || target == OrderStatus.CANCELLED;
            default -> false;
        };

        if (!validTransition) {
            throw new ApiException(
                Response.Status.CONFLICT,
                ErrorCode.CONFLICT,
                "Invalid order status transition from " + current + " to " + target
            );
        }

        if (target == OrderStatus.ACCEPTED) {
            if (!restaurant.isActive()
                || restaurant.getApprovalStatus() != RestaurantApprovalStatus.APPROVED
                || !restaurant.isOpen()) {
                throw new ApiException(
                    Response.Status.CONFLICT,
                    ErrorCode.CONFLICT,
                    "Restaurant must be open, active, and approved to accept new orders"
                );
            }
        }

        Instant now = Instant.now();
        order.setOrderStatus(target);
        switch (target) {
            case ACCEPTED -> order.setAcceptedAt(now);
            case PREPARING -> order.setPreparingAt(now);
            case READY_FOR_PICKUP -> {
                order.setReadyAt(now);
                long existingAssignments = deliveryAssignmentRepository.count(
                    "order.id = ?1 and status in ?2",
                    order.getId(),
                    List.of(
                        DeliveryAssignmentStatus.ASSIGNED,
                        DeliveryAssignmentStatus.ACCEPTED,
                        DeliveryAssignmentStatus.PICKED_UP,
                        DeliveryAssignmentStatus.DELIVERED
                    )
                );
                if (existingAssignments == 0) {
                    DeliveryAssignmentEntity assignment = new DeliveryAssignmentEntity();
                    assignment.setOrder(order);
                    assignment.setStatus(DeliveryAssignmentStatus.ASSIGNED);
                    assignment.setEstimatedPayoutAmount(
                        order.getDeliveryFeeAmount() != null
                            && order.getDeliveryFeeAmount().compareTo(BigDecimal.valueOf(35)) >= 0
                            ? order.getDeliveryFeeAmount()
                            : BigDecimal.valueOf(40)
                    );
                    assignment.setEstimatedMinutes(Math.max(15, restaurant.getEstimatedPrepMinutes()));
                    assignment.setExpiresAt(now.plusSeconds(1800));
                    deliveryAssignmentRepository.persist(assignment);
                }
            }
            case CANCELLED, REJECTED -> {
                order.setCancelledAt(now);
                if (request.notes() != null && !request.notes().isBlank()) {
                    order.setRejectionReason(request.notes().trim());
                }
            }
            default -> { }
        }

        OrderStatusHistoryEntity history = new OrderStatusHistoryEntity();
        history.setOrder(order);
        history.setFromStatus(current);
        history.setToStatus(target);
        history.setChangedByUser(owner);
        history.setActorRole("RESTAURANT_OWNER");
        history.setNotes(request.notes() == null || request.notes().isBlank() ? null : request.notes().trim());
        orderStatusHistoryRepository.persist(history);
        orderStatusHistoryRepository.getEntityManager().flush();

        auditService.record(
            owner,
            "RESTAURANT_OWNER",
            "OWNER_ORDER_STATUS_UPDATED",
            "ORDER",
            order.getOrderNumber(),
            ipAddress,
            "{\"from\":\"" + current + "\",\"to\":\"" + target + "\"}"
        );

        String title = "Order " + order.getOrderNumber() + " " + target.name();
        String msg = restaurant.getName() + " updated your order status to " + target.name();
        notificationService.createAndPush(
            order.getUser(),
            "ORDER_" + target.name(),
            title,
            msg,
            "ORDER",
            String.valueOf(order.getId()),
            "ORDER_" + order.getId() + "_STATUS_" + target.name()
        );
        Map<String, Object> payload = Map.of(
            "orderId", order.getId(),
            "orderNumber", order.getOrderNumber(),
            "orderStatus", target.name()
        );
        realtimeHub.publish("order:" + order.getId(), "ORDER_STATUS_UPDATED", title, msg, payload);
        realtimeHub.publish("restaurant:" + restaurant.getId(), "ORDER_STATUS_UPDATED", title, msg, payload);
        realtimeHub.publish("admin:platform", "ORDER_STATUS_UPDATED", title, msg, payload);

        return toOwnerOrderDetail(order);
    }

    private OrderEntity requireOrderInRestaurant(Long orderId, Long restaurantId, boolean lockForUpdate) {
        OrderEntity order = (lockForUpdate
            ? orderRepository.findByIdForUpdate(orderId)
            : orderRepository.findByIdOptional(orderId))
            .orElseThrow(() -> new ApiException(
                Response.Status.NOT_FOUND,
                ErrorCode.RESOURCE_NOT_FOUND,
                "Order not found"
            ));
        if (!order.getRestaurant().getId().equals(restaurantId)) {
            throw new ApiException(
                Response.Status.FORBIDDEN,
                ErrorCode.FORBIDDEN,
                "You do not have permission to access this order"
            );
        }
        return order;
    }

    private OwnerOrderDetail toOwnerOrderDetail(OrderEntity order) {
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

        List<OrderStatusHistoryView> historyViews = orderStatusHistoryRepository
            .findByOrderIdOrdered(order.getId())
            .stream()
            .map(h -> new OrderStatusHistoryView(
                h.getId(),
                h.getFromStatus(),
                h.getToStatus(),
                h.getActorRole(),
                h.getNotes(),
                h.getCreatedAt()
            ))
            .toList();

        PaymentEntity payment = paymentRepository.findByOrderId(order.getId()).orElse(null);
        boolean deliveryVisible = order.isProcessablePayment()
            && (INITIAL_OWNER_QUEUE_STATUSES.contains(order.getOrderStatus())
                || order.getOrderStatus() == OrderStatus.ACCEPTED
                || order.getOrderStatus() == OrderStatus.PREPARING
                || order.getOrderStatus() == OrderStatus.READY_FOR_PICKUP
                || order.getOrderStatus() == OrderStatus.DELIVERED);

        return new OwnerOrderDetail(
            order.getId(),
            order.getOrderNumber(),
            order.getRestaurant().getId(),
            order.getRestaurantNameSnapshot(),
            order.getOrderStatus(),
            order.getPaymentStatus(),
            deliveryVisible ? order.getDeliveryRecipientName() : "Hidden until payment verified",
            deliveryVisible ? order.getDeliveryPhone() : "Hidden",
            deliveryVisible ? order.getDeliveryAddressLine() : "Hidden until payment verified",
            order.getCustomerInstructions(),
            order.getItemSubtotalAmount(),
            order.getItemDiscountAmount(),
            order.getCouponCode(),
            order.getCouponDiscountAmount(),
            order.getDeliveryFeeAmount(),
            order.getPackagingFeeAmount(),
            order.getTaxAmount(),
            order.getTotalAmount(),
            payment == null ? null : payment.getPaymentReference(),
            order.getRejectionReason(),
            order.getConfirmedAt(),
            order.getAcceptedAt(),
            order.getPreparingAt(),
            order.getReadyAt(),
            order.getCancelledAt(),
            order.getCreatedAt(),
            itemViews,
            historyViews
        );
    }

    private static Comparator<OrderEntity> resolveComparator(String sortBy) {
        if ("oldest".equalsIgnoreCase(sortBy)) {
            return Comparator.comparing(OrderEntity::getCreatedAt).thenComparing(OrderEntity::getId);
        }
        if ("highest_total".equalsIgnoreCase(sortBy)) {
            return Comparator.comparing(OrderEntity::getTotalAmount).reversed();
        }
        if ("lowest_total".equalsIgnoreCase(sortBy)) {
            return Comparator.comparing(OrderEntity::getTotalAmount);
        }
        return Comparator.comparing(OrderEntity::getCreatedAt).reversed();
    }
}
