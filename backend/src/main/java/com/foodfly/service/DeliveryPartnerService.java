package com.foodfly.service;

import com.foodfly.dto.DeliveryDtos.DeliveryAssignmentView;
import com.foodfly.dto.DeliveryDtos.DeliveryDashboardResponse;
import com.foodfly.dto.DeliveryDtos.DeliveryEarningView;
import com.foodfly.dto.DeliveryDtos.DeliveryEarningsSummaryResponse;
import com.foodfly.dto.DeliveryDtos.DeliveryItemSummaryView;
import com.foodfly.entity.DeliveryAssignmentEntity;
import com.foodfly.entity.DeliveryAssignmentStatus;
import com.foodfly.entity.DeliveryAvailabilityStatus;
import com.foodfly.entity.DeliveryEarningEntity;
import com.foodfly.entity.DeliveryPartnerAvailabilityEntity;
import com.foodfly.entity.OrderEntity;
import com.foodfly.entity.OrderStatus;
import com.foodfly.entity.OrderStatusHistoryEntity;
import com.foodfly.entity.PaymentStatus;
import com.foodfly.entity.RestaurantEntity;
import com.foodfly.entity.UserAccountEntity;
import com.foodfly.exception.ApiException;
import com.foodfly.exception.ErrorCode;
import com.foodfly.repository.DeliveryAssignmentRepository;
import com.foodfly.repository.DeliveryEarningRepository;
import com.foodfly.repository.DeliveryPartnerAvailabilityRepository;
import com.foodfly.repository.OrderItemRepository;
import com.foodfly.repository.OrderRepository;
import com.foodfly.repository.OrderStatusHistoryRepository;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;
import jakarta.transaction.Transactional;
import jakarta.ws.rs.core.Response;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Manages Delivery Partner availability, assignment acceptance/rejection, lifecycle transitions,
 * customer privacy masking, and payout earnings.
 */
@ApplicationScoped
public class DeliveryPartnerService {

    private static final ZoneId CHENNAI_ZONE = ZoneId.of("Asia/Kolkata");
    private static final Set<DeliveryAssignmentStatus> HISTORY_STATUSES = Set.of(
        DeliveryAssignmentStatus.DELIVERED,
        DeliveryAssignmentStatus.CANCELLED,
        DeliveryAssignmentStatus.FAILED,
        DeliveryAssignmentStatus.REJECTED
    );

    @Inject
    DeliveryPartnerAvailabilityRepository availabilityRepository;

    @Inject
    DeliveryAssignmentRepository assignmentRepository;

    @Inject
    DeliveryEarningRepository earningRepository;

    @Inject
    OrderRepository orderRepository;

    @Inject
    OrderItemRepository orderItemRepository;

    @Inject
    OrderStatusHistoryRepository orderStatusHistoryRepository;

    @Inject
    com.foodfly.repository.PaymentRepository paymentRepository;

    @Inject
    LoyaltyService loyaltyService;

    @Inject
    GpsTrackingService gpsTrackingService;

    @Inject
    NotificationService notificationService;

    @Inject
    RealtimeHubService realtimeHub;

    @Inject
    AuditService auditService;

    @Transactional
    public DeliveryAvailabilityStatus getAvailability(UserAccountEntity partner) {
        return getOrCreateAvailability(partner).getAvailabilityStatus();
    }

    @Transactional
    public DeliveryAvailabilityStatus updateAvailability(
        UserAccountEntity partner,
        DeliveryAvailabilityStatus target,
        String ipAddress
    ) {
        if (target == DeliveryAvailabilityStatus.BUSY) {
            throw new ApiException(
                Response.Status.BAD_REQUEST,
                ErrorCode.VALIDATION_ERROR,
                "Partners can toggle between ONLINE and OFFLINE only; BUSY is managed by active deliveries"
            );
        }
        DeliveryPartnerAvailabilityEntity avail = getOrCreateAvailability(partner);
        if (target == DeliveryAvailabilityStatus.OFFLINE
            && assignmentRepository.findActiveForPartner(partner.getId()).isPresent()) {
            throw new ApiException(
                Response.Status.CONFLICT,
                ErrorCode.CONFLICT,
                "Cannot go offline while you have an active delivery assignment"
            );
        }
        avail.setAvailabilityStatus(target);
        auditService.record(
            partner,
            "DELIVERY_PARTNER",
            "DELIVERY_AVAILABILITY_UPDATED",
            "USER",
            String.valueOf(partner.getId()),
            ipAddress,
            "{\"status\":\"" + target + "\"}"
        );
        return avail.getAvailabilityStatus();
    }

    @Transactional
    public DeliveryDashboardResponse getDashboard(UserAccountEntity partner) {
        DeliveryPartnerAvailabilityEntity avail = getOrCreateAvailability(partner);
        List<DeliveryAssignmentView> eligible = listEligibleAssignments(partner);
        DeliveryAssignmentView active = assignmentRepository.findActiveForPartner(partner.getId())
            .map(a -> toView(a, true))
            .orElse(null);

        List<DeliveryAssignmentEntity> partnerAssignments = assignmentRepository.findByPartnerOrdered(partner.getId());
        long completedCount = partnerAssignments.stream()
            .filter(a -> a.getStatus() == DeliveryAssignmentStatus.DELIVERED)
            .count();
        long cancelledCount = partnerAssignments.stream()
            .filter(a -> a.getStatus() == DeliveryAssignmentStatus.CANCELLED
                || a.getStatus() == DeliveryAssignmentStatus.FAILED
                || a.getStatus() == DeliveryAssignmentStatus.REJECTED)
            .count();

        LocalDate today = LocalDate.now(CHENNAI_ZONE);
        Instant startOfToday = today.atStartOfDay(CHENNAI_ZONE).toInstant();
        List<DeliveryEarningEntity> earnings = earningRepository.findByPartnerOrdered(partner.getId());

        BigDecimal totalEarnings = earnings.stream()
            .map(DeliveryEarningEntity::getPayoutAmount)
            .reduce(BigDecimal.ZERO, BigDecimal::add)
            .setScale(2, RoundingMode.HALF_UP);
        BigDecimal todaysEarnings = earnings.stream()
            .filter(e -> !e.getEarnedAt().isBefore(startOfToday))
            .map(DeliveryEarningEntity::getPayoutAmount)
            .reduce(BigDecimal.ZERO, BigDecimal::add)
            .setScale(2, RoundingMode.HALF_UP);

        return new DeliveryDashboardResponse(
            avail.getAvailabilityStatus(),
            eligible.size(),
            active == null ? 0 : 1,
            completedCount,
            cancelledCount,
            todaysEarnings,
            totalEarnings,
            active,
            eligible
        );
    }

    @Transactional
    public List<DeliveryAssignmentView> listEligibleAssignments(UserAccountEntity partner) {
        Instant now = Instant.now();
        List<DeliveryAssignmentEntity> openPool = assignmentRepository.findOpenPoolAssignments();
        List<DeliveryAssignmentEntity> direct = assignmentRepository.findByPartnerOrdered(partner.getId()).stream()
            .filter(a -> a.getStatus() == DeliveryAssignmentStatus.ASSIGNED)
            .toList();

        return java.util.stream.Stream.concat(direct.stream(), openPool.stream())
            .filter(a -> a.getExpiresAt() == null || a.getExpiresAt().isAfter(now))
            .filter(a -> a.getOrder().isProcessablePayment())
            .filter(a -> a.getOrder().getOrderStatus() != OrderStatus.CANCELLED
                && a.getOrder().getOrderStatus() != OrderStatus.REJECTED
                && a.getOrder().getOrderStatus() != OrderStatus.DELIVERED)
            .map(a -> toView(a, false))
            .toList();
    }

    @Transactional(dontRollbackOn = ApiException.class)
    public DeliveryAssignmentView acceptAssignment(
        UserAccountEntity partner,
        Long assignmentId,
        String ipAddress
    ) {
        DeliveryPartnerAvailabilityEntity avail = getOrCreateAvailability(partner);
        if (avail.getAvailabilityStatus() != DeliveryAvailabilityStatus.ONLINE) {
            throw new ApiException(
                Response.Status.CONFLICT,
                ErrorCode.CONFLICT,
                "You must be ONLINE to accept a delivery assignment"
            );
        }
        if (assignmentRepository.findActiveForPartner(partner.getId()).isPresent()) {
            throw new ApiException(
                Response.Status.CONFLICT,
                ErrorCode.CONFLICT,
                "Complete your current active delivery before accepting another assignment"
            );
        }

        DeliveryAssignmentEntity assignment = assignmentRepository.findByIdForUpdate(assignmentId)
            .orElseThrow(() -> new ApiException(
                Response.Status.NOT_FOUND,
                ErrorCode.RESOURCE_NOT_FOUND,
                "Delivery assignment not found"
            ));

        if (assignment.getStatus() != DeliveryAssignmentStatus.ASSIGNED) {
            throw new ApiException(
                Response.Status.CONFLICT,
                ErrorCode.CONFLICT,
                "Assignment is no longer available (status: " + assignment.getStatus() + ")"
            );
        }
        if (assignment.getDeliveryPartner() != null
            && !assignment.getDeliveryPartner().getId().equals(partner.getId())) {
            throw new ApiException(
                Response.Status.FORBIDDEN,
                ErrorCode.FORBIDDEN,
                "This assignment belongs to another delivery partner"
            );
        }
        Instant now = Instant.now();
        if (assignment.getExpiresAt() != null && assignment.getExpiresAt().isBefore(now)) {
            assignment.setStatus(DeliveryAssignmentStatus.EXPIRED);
            throw new ApiException(
                Response.Status.CONFLICT,
                ErrorCode.CONFLICT,
                "This delivery assignment has expired"
            );
        }

        OrderEntity order = orderRepository.findByIdForUpdate(assignment.getOrder().getId())
            .orElseThrow(() -> new ApiException(
                Response.Status.NOT_FOUND,
                ErrorCode.RESOURCE_NOT_FOUND,
                "Order not found"
            ));

        if (assignmentRepository.existsActiveOrCompletedForOrder(order.getId())) {
            throw new ApiException(
                Response.Status.CONFLICT,
                ErrorCode.CONFLICT,
                "Another delivery partner has already accepted this order"
            );
        }
        if (!order.isProcessablePayment()) {
            throw new ApiException(
                Response.Status.CONFLICT,
                ErrorCode.CONFLICT,
                "Cannot accept delivery for an unpaid order"
            );
        }
        if (order.getOrderStatus() == OrderStatus.CANCELLED
            || order.getOrderStatus() == OrderStatus.REJECTED
            || order.getOrderStatus() == OrderStatus.DELIVERED) {
            throw new ApiException(
                Response.Status.CONFLICT,
                ErrorCode.CONFLICT,
                "Order is in terminal status " + order.getOrderStatus()
            );
        }

        assignment.setDeliveryPartner(partner);
        assignment.setStatus(DeliveryAssignmentStatus.ACCEPTED);
        assignment.setAcceptedAt(now);
        avail.setAvailabilityStatus(DeliveryAvailabilityStatus.BUSY);

        auditService.record(
            partner,
            "DELIVERY_PARTNER",
            "DELIVERY_ASSIGNMENT_ACCEPTED",
            "ORDER",
            order.getOrderNumber(),
            ipAddress,
            "{\"assignmentId\":" + assignment.getId() + "}"
        );

        return toView(assignment, true);
    }

    @Transactional
    public DeliveryAssignmentView rejectAssignment(
        UserAccountEntity partner,
        Long assignmentId,
        String reason,
        String ipAddress
    ) {
        DeliveryAssignmentEntity assignment = assignmentRepository.findByIdForUpdate(assignmentId)
            .orElseThrow(() -> new ApiException(
                Response.Status.NOT_FOUND,
                ErrorCode.RESOURCE_NOT_FOUND,
                "Delivery assignment not found"
            ));
        if (assignment.getDeliveryPartner() != null
            && !assignment.getDeliveryPartner().getId().equals(partner.getId())) {
            throw new ApiException(
                Response.Status.FORBIDDEN,
                ErrorCode.FORBIDDEN,
                "You do not have permission to reject this assignment"
            );
        }
        if (assignment.getStatus() != DeliveryAssignmentStatus.ASSIGNED) {
            throw new ApiException(
                Response.Status.CONFLICT,
                ErrorCode.CONFLICT,
                "Only pending ASSIGNED offers can be rejected"
            );
        }
        assignment.setDeliveryPartner(partner);
        assignment.setStatus(DeliveryAssignmentStatus.REJECTED);
        assignment.setCancelledAt(Instant.now());
        assignment.setFailureReason(reason == null || reason.isBlank() ? "Rejected by partner" : reason.trim());

        auditService.record(
            partner,
            "DELIVERY_PARTNER",
            "DELIVERY_ASSIGNMENT_REJECTED",
            "ORDER",
            assignment.getOrder().getOrderNumber(),
            ipAddress,
            "{\"assignmentId\":" + assignment.getId() + "}"
        );

        return toView(assignment, false);
    }

    @Transactional
    public DeliveryAssignmentView markPickedUp(
        UserAccountEntity partner,
        Long assignmentId,
        String ipAddress
    ) {
        DeliveryAssignmentEntity assignment = requireOwnedAssignmentForUpdate(partner, assignmentId);
        if (assignment.getStatus() != DeliveryAssignmentStatus.ACCEPTED) {
            throw new ApiException(
                Response.Status.CONFLICT,
                ErrorCode.CONFLICT,
                "Assignment must be ACCEPTED before pickup (current: " + assignment.getStatus() + ")"
            );
        }

        OrderEntity order = orderRepository.findByIdForUpdate(assignment.getOrder().getId()).orElseThrow();
        if (order.getOrderStatus() != OrderStatus.READY_FOR_PICKUP) {
            throw new ApiException(
                Response.Status.CONFLICT,
                ErrorCode.CONFLICT,
                "Restaurant has not marked this order READY_FOR_PICKUP yet (current: " + order.getOrderStatus() + ")"
            );
        }

        Instant now = Instant.now();
        OrderStatus prevStatus = order.getOrderStatus();
        assignment.setStatus(DeliveryAssignmentStatus.PICKED_UP);
        assignment.setPickedUpAt(now);

        order.setOrderStatus(OrderStatus.OUT_FOR_DELIVERY);
        order.setPickedUpAt(now);

        recordHistory(order, prevStatus, OrderStatus.OUT_FOR_DELIVERY, partner, "Picked up by delivery partner");
        orderStatusHistoryRepository.getEntityManager().flush();
        auditService.record(
            partner,
            "DELIVERY_PARTNER",
            "DELIVERY_PICKED_UP",
            "ORDER",
            order.getOrderNumber(),
            ipAddress,
            "{\"assignmentId\":" + assignment.getId() + "}"
        );
        String msg = "Your order " + order.getOrderNumber() + " has been picked up and is out for delivery.";
        notificationService.createAndPush(
            order.getUser(),
            "ORDER_PICKED_UP",
            "Order Out for Delivery",
            msg,
            "ORDER",
            String.valueOf(order.getId()),
            "ORDER_" + order.getId() + "_PICKED_UP"
        );
        Map<String, Object> payload = Map.of(
            "orderId", order.getId(),
            "orderNumber", order.getOrderNumber(),
            "orderStatus", OrderStatus.OUT_FOR_DELIVERY.name()
        );
        realtimeHub.publish("order:" + order.getId(), "ORDER_STATUS_UPDATED", "Order Out for Delivery", msg, payload);
        realtimeHub.publish("restaurant:" + order.getRestaurant().getId(), "ORDER_STATUS_UPDATED", "Order Picked Up", msg, payload);
        realtimeHub.publish("admin:platform", "ORDER_STATUS_UPDATED", "Order Picked Up", msg, payload);

        return toView(assignment, true);
    }

    @Transactional
    public DeliveryAssignmentView markDelivered(
        UserAccountEntity partner,
        Long assignmentId,
        String notes,
        String ipAddress
    ) {
        return markDelivered(partner, assignmentId, notes, null, ipAddress);
    }

    @Transactional(dontRollbackOn = ApiException.class)
    public DeliveryAssignmentView markDelivered(
        UserAccountEntity partner,
        Long assignmentId,
        String notes,
        Boolean codCashCollected,
        String ipAddress
    ) {
        DeliveryAssignmentEntity assignment = requireOwnedAssignmentForUpdate(partner, assignmentId);
        if (assignment.getStatus() == DeliveryAssignmentStatus.DELIVERED) {
            throw new ApiException(
                Response.Status.CONFLICT,
                ErrorCode.CONFLICT,
                "This delivery has already been marked DELIVERED"
            );
        }
        if (assignment.getStatus() != DeliveryAssignmentStatus.PICKED_UP) {
            throw new ApiException(
                Response.Status.CONFLICT,
                ErrorCode.CONFLICT,
                "Order must be PICKED_UP before marking DELIVERED"
            );
        }

        OrderEntity order = orderRepository.findByIdForUpdate(assignment.getOrder().getId()).orElseThrow();
        Instant now = Instant.now();
        if (order.getPaymentMethod() == com.foodfly.entity.PaymentMethod.COD
            && order.getPaymentStatus() == PaymentStatus.PENDING) {
            if (!Boolean.TRUE.equals(codCashCollected)) {
                throw new ApiException(
                    Response.Status.CONFLICT,
                    ErrorCode.CONFLICT,
                    "Confirm Cash on Delivery collection before completing delivery"
                );
            }
            order.setPaymentStatus(PaymentStatus.PAID);
            paymentRepository.findByOrderId(order.getId()).ifPresent(p -> {
                p.setStatus(PaymentStatus.PAID);
                p.setCodCollectedAt(now);
                p.setCodCollectedByUserId(partner.getId());
                p.setVerifiedAt(now);
            });
            auditService.record(
                partner,
                "DELIVERY_PARTNER",
                "COD_CASH_COLLECTED",
                "PAYMENT",
                order.getOrderNumber(),
                ipAddress,
                "{\"amount\":" + order.getTotalAmount() + "}"
            );
        }
        OrderStatus prevStatus = order.getOrderStatus();

        assignment.setStatus(DeliveryAssignmentStatus.DELIVERED);
        assignment.setDeliveredAt(now);
        if (notes != null && !notes.isBlank()) {
            assignment.setNotes(notes.trim());
        }

        order.setOrderStatus(OrderStatus.DELIVERED);
        order.setDeliveredAt(now);
        loyaltyService.awardPointsForDeliveredOrder(order);

        if (!earningRepository.existsByOrderId(order.getId())) {
            DeliveryEarningEntity earning = new DeliveryEarningEntity();
            earning.setDeliveryPartner(partner);
            earning.setOrder(order);
            earning.setAssignment(assignment);
            earning.setPayoutAmount(assignment.getEstimatedPayoutAmount());
            earning.setEarnedAt(now);
            earning.setNotes("Delivery payout for order " + order.getOrderNumber());
            earningRepository.persist(earning);
        }

        DeliveryPartnerAvailabilityEntity avail = getOrCreateAvailability(partner);
        avail.setAvailabilityStatus(DeliveryAvailabilityStatus.ONLINE);
        gpsTrackingService.stopTrackingForPartner(partner.getId());

        recordHistory(order, prevStatus, OrderStatus.DELIVERED, partner, "Delivered to customer");
        orderStatusHistoryRepository.getEntityManager().flush();
        auditService.record(
            partner,
            "DELIVERY_PARTNER",
            "DELIVERY_COMPLETED",
            "ORDER",
            order.getOrderNumber(),
            ipAddress,
            "{\"assignmentId\":" + assignment.getId() + "}"
        );
        String msg = "Your order " + order.getOrderNumber() + " has been delivered!";
        notificationService.createAndPush(
            order.getUser(),
            "ORDER_DELIVERED",
            "Order Delivered",
            msg,
            "ORDER",
            String.valueOf(order.getId()),
            "ORDER_" + order.getId() + "_DELIVERED"
        );
        Map<String, Object> payload = Map.of(
            "orderId", order.getId(),
            "orderNumber", order.getOrderNumber(),
            "orderStatus", OrderStatus.DELIVERED.name()
        );
        realtimeHub.publish("order:" + order.getId(), "ORDER_STATUS_UPDATED", "Order Delivered", msg, payload);
        realtimeHub.publish("restaurant:" + order.getRestaurant().getId(), "ORDER_STATUS_UPDATED", "Order Delivered", msg, payload);
        realtimeHub.publish("admin:platform", "ORDER_STATUS_UPDATED", "Order Delivered", msg, payload);

        return toView(assignment, true);
    }

    @Transactional
    public DeliveryAssignmentView reportFailedOrCancelled(
        UserAccountEntity partner,
        Long assignmentId,
        String reason,
        boolean failed,
        String ipAddress
    ) {
        DeliveryAssignmentEntity assignment = requireOwnedAssignmentForUpdate(partner, assignmentId);
        if (assignment.getStatus() != DeliveryAssignmentStatus.ACCEPTED
            && assignment.getStatus() != DeliveryAssignmentStatus.PICKED_UP) {
            throw new ApiException(
                Response.Status.CONFLICT,
                ErrorCode.CONFLICT,
                "Only active ACCEPTED or PICKED_UP deliveries can be cancelled or marked failed"
            );
        }

        DeliveryAssignmentStatus target = failed
            ? DeliveryAssignmentStatus.FAILED
            : DeliveryAssignmentStatus.CANCELLED;
        assignment.setStatus(target);
        assignment.setCancelledAt(Instant.now());
        assignment.setFailureReason(reason == null || reason.isBlank() ? "Reported by partner" : reason.trim());

        DeliveryPartnerAvailabilityEntity avail = getOrCreateAvailability(partner);
        avail.setAvailabilityStatus(DeliveryAvailabilityStatus.ONLINE);
        gpsTrackingService.stopTrackingForPartner(partner.getId());

        auditService.record(
            partner,
            "DELIVERY_PARTNER",
            failed ? "DELIVERY_FAILED" : "DELIVERY_CANCELLED",
            "ORDER",
            assignment.getOrder().getOrderNumber(),
            ipAddress,
            "{\"assignmentId\":" + assignment.getId() + "}"
        );

        return toView(assignment, true);
    }

    @Transactional
    public List<DeliveryAssignmentView> getDeliveryHistory(UserAccountEntity partner) {
        return assignmentRepository.findByPartnerOrdered(partner.getId()).stream()
            .filter(a -> HISTORY_STATUSES.contains(a.getStatus()))
            .map(a -> toView(a, true))
            .toList();
    }

    @Transactional
    public DeliveryEarningsSummaryResponse getEarningsSummary(UserAccountEntity partner) {
        LocalDate today = LocalDate.now(CHENNAI_ZONE);
        Instant startOfToday = today.atStartOfDay(CHENNAI_ZONE).toInstant();
        Instant startOfWeek = today.minusDays(6).atStartOfDay(CHENNAI_ZONE).toInstant();
        Instant startOfMonth = today.minusDays(29).atStartOfDay(CHENNAI_ZONE).toInstant();

        List<DeliveryEarningEntity> earnings = earningRepository.findByPartnerOrdered(partner.getId());

        BigDecimal daily = sumSince(earnings, startOfToday);
        BigDecimal weekly = sumSince(earnings, startOfWeek);
        BigDecimal monthly = sumSince(earnings, startOfMonth);
        BigDecimal total = earnings.stream()
            .map(DeliveryEarningEntity::getPayoutAmount)
            .reduce(BigDecimal.ZERO, BigDecimal::add)
            .setScale(2, RoundingMode.HALF_UP);

        List<DeliveryEarningView> tx = earnings.stream()
            .map(e -> new DeliveryEarningView(
                e.getId(),
                e.getOrder().getId(),
                e.getOrder().getOrderNumber(),
                e.getOrder().getRestaurantNameSnapshot(),
                e.getPayoutAmount(),
                e.getEarnedAt(),
                e.getNotes()
            ))
            .toList();

        return new DeliveryEarningsSummaryResponse(daily, weekly, monthly, total, earnings.size(), tx);
    }

    private DeliveryAssignmentEntity requireOwnedAssignmentForUpdate(
        UserAccountEntity partner,
        Long assignmentId
    ) {
        DeliveryAssignmentEntity assignment = assignmentRepository.findByIdForUpdate(assignmentId)
            .orElseThrow(() -> new ApiException(
                Response.Status.NOT_FOUND,
                ErrorCode.RESOURCE_NOT_FOUND,
                "Delivery assignment not found"
            ));
        if (assignment.getDeliveryPartner() == null
            || !assignment.getDeliveryPartner().getId().equals(partner.getId())) {
            throw new ApiException(
                Response.Status.FORBIDDEN,
                ErrorCode.FORBIDDEN,
                "You do not have permission to manage this delivery assignment"
            );
        }
        return assignment;
    }

    private DeliveryPartnerAvailabilityEntity getOrCreateAvailability(UserAccountEntity partner) {
        return availabilityRepository.findByUserId(partner.getId())
            .orElseGet(() -> {
                DeliveryPartnerAvailabilityEntity created = new DeliveryPartnerAvailabilityEntity();
                created.setUserId(partner.getId());
                created.setAvailabilityStatus(DeliveryAvailabilityStatus.OFFLINE);
                availabilityRepository.persist(created);
                return created;
            });
    }

    private DeliveryAssignmentView toView(DeliveryAssignmentEntity a, boolean includeCustomerDetails) {
        OrderEntity order = a.getOrder();
        RestaurantEntity rest = order.getRestaurant();
        String pickupAddress = rest.getAddressLine() + ", " + rest.getLocality() + ", " + rest.getCity();

        List<DeliveryItemSummaryView> items = includeCustomerDetails
            ? orderItemRepository.findByOrderId(order.getId()).stream()
                .map(i -> new DeliveryItemSummaryView(i.getFoodNameSnapshot(), i.getQuantity()))
                .toList()
            : List.of();

        return new DeliveryAssignmentView(
            a.getId(),
            order.getId(),
            order.getOrderNumber(),
            order.getOrderStatus(),
            order.getPaymentMethod(),
            order.getPaymentStatus(),
            order.getTotalAmount(),
            a.getStatus(),
            order.getRestaurantNameSnapshot(),
            order.getRestaurantLocalitySnapshot(),
            pickupAddress,
            includeCustomerDetails ? order.getDeliveryRecipientName() : "Hidden until accepted",
            includeCustomerDetails ? order.getDeliveryPhone() : "Hidden",
            includeCustomerDetails ? order.getDeliveryAddressLine() : "Hidden until accepted",
            includeCustomerDetails ? order.getCustomerInstructions() : null,
            a.getEstimatedPayoutAmount(),
            a.getEstimatedMinutes(),
            a.getExpiresAt(),
            a.getAcceptedAt(),
            a.getPickedUpAt(),
            a.getDeliveredAt(),
            a.getCancelledAt(),
            a.getFailureReason(),
            a.getCreatedAt(),
            items
        );
    }

    private void recordHistory(
        OrderEntity order,
        OrderStatus fromStatus,
        OrderStatus toStatus,
        UserAccountEntity actor,
        String notes
    ) {
        OrderStatusHistoryEntity history = new OrderStatusHistoryEntity();
        history.setOrder(order);
        history.setFromStatus(fromStatus);
        history.setToStatus(toStatus);
        history.setChangedByUser(actor);
        history.setActorRole("DELIVERY_PARTNER");
        history.setNotes(notes);
        orderStatusHistoryRepository.persist(history);
    }

    private static BigDecimal sumSince(List<DeliveryEarningEntity> list, Instant since) {
        return list.stream()
            .filter(e -> !e.getEarnedAt().isBefore(since))
            .map(DeliveryEarningEntity::getPayoutAmount)
            .reduce(BigDecimal.ZERO, BigDecimal::add)
            .setScale(2, RoundingMode.HALF_UP);
    }
}
