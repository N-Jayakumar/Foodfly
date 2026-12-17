package com.foodfly.service;

import com.foodfly.dto.DeliveryDtos.DeliveryAssignmentView;
import com.foodfly.dto.Phase9Dtos.AssignmentDecisionView;
import com.foodfly.entity.DeliveryAssignmentEntity;
import com.foodfly.entity.DeliveryAssignmentLogEntity;
import com.foodfly.entity.DeliveryAssignmentStatus;
import com.foodfly.entity.DeliveryAvailabilityStatus;
import com.foodfly.entity.DeliveryPartnerAvailabilityEntity;
import com.foodfly.entity.DeliveryPartnerLocationEntity;
import com.foodfly.entity.OrderEntity;
import com.foodfly.entity.OrderStatus;
import com.foodfly.entity.PaymentStatus;
import com.foodfly.entity.RestaurantEntity;
import com.foodfly.entity.UserAccountEntity;
import com.foodfly.entity.UserRoleEntity;
import com.foodfly.entity.UserStatus;
import com.foodfly.exception.ApiException;
import com.foodfly.exception.ErrorCode;
import com.foodfly.repository.DeliveryAssignmentLogRepository;
import com.foodfly.repository.DeliveryAssignmentRepository;
import com.foodfly.repository.DeliveryPartnerAvailabilityRepository;
import com.foodfly.repository.DeliveryPartnerLocationRepository;
import com.foodfly.repository.OrderRepository;
import com.foodfly.repository.UserRoleRepository;
import com.foodfly.security.RoleConstants;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;
import jakarta.transaction.Transactional;
import jakarta.ws.rs.core.Response;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * Smart delivery assignment scoring and timeout/reassignment engine.
 * Scoring strategy: lower distance_km from restaurant + lower completed-today workload = higher score.
 */
@ApplicationScoped
public class SmartAssignmentService {

    private static final BigDecimal DEFAULT_PAYOUT = new BigDecimal("40.00");
    private static final int ASSIGNMENT_EXPIRY_MINUTES = 5;

    @Inject
    OrderRepository orderRepository;

    @Inject
    UserRoleRepository userRoleRepository;

    @Inject
    DeliveryPartnerAvailabilityRepository availabilityRepository;

    @Inject
    DeliveryPartnerLocationRepository locationRepository;

    @Inject
    DeliveryAssignmentRepository assignmentRepository;

    @Inject
    DeliveryAssignmentLogRepository assignmentLogRepository;

    @Inject
    NotificationService notificationService;

    @Inject
    RealtimeHubService realtimeHub;

    private record ScoredCandidate(
        UserAccountEntity partner,
        BigDecimal score,
        BigDecimal distanceKm,
        long totalWorkload
    ) {}

    @Transactional
    public DeliveryAssignmentView assignBestPartner(Long orderId) {
        OrderEntity order = orderRepository.findByIdForUpdate(orderId)
            .orElseThrow(() -> new ApiException(
                Response.Status.NOT_FOUND,
                ErrorCode.RESOURCE_NOT_FOUND,
                "Order not found"
            ));

        if (!order.isProcessablePayment()) {
            throw new ApiException(
                Response.Status.CONFLICT,
                ErrorCode.CONFLICT,
                "Cannot assign delivery partner to an unpaid order"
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
        if (assignmentRepository.existsActiveOrCompletedForOrder(orderId)) {
            throw new ApiException(
                Response.Status.CONFLICT,
                ErrorCode.CONFLICT,
                "Order already has an active or completed delivery assignment"
            );
        }

        // Exclude partners who already rejected or expired on this order
        Set<Long> excludedPartnerIds = assignmentRepository.find("order.id = ?1", orderId)
            .<DeliveryAssignmentEntity>list().stream()
            .filter(a -> a.getDeliveryPartner() != null
                && (a.getStatus() == DeliveryAssignmentStatus.REJECTED
                    || a.getStatus() == DeliveryAssignmentStatus.EXPIRED
                    || a.getStatus() == DeliveryAssignmentStatus.ASSIGNED))
            .map(a -> a.getDeliveryPartner().getId())
            .collect(Collectors.toSet());

        RestaurantEntity rest = order.getRestaurant();
        List<UserAccountEntity> verifiedPartners = userRoleRepository.listAll().stream()
            .filter(ur -> RoleConstants.DELIVERY_PARTNER.equals(ur.getRole().getCode()))
            .map(UserRoleEntity::getUser)
            .distinct()
            .filter(u -> u.getStatus() == UserStatus.ACTIVE)
            .filter(u -> !excludedPartnerIds.contains(u.getId()))
            .toList();

        List<ScoredCandidate> candidates = verifiedPartners.stream()
            .filter(p -> {
                DeliveryPartnerAvailabilityEntity avail = availabilityRepository.findByUserId(p.getId()).orElse(null);
                if (avail == null || avail.getAvailabilityStatus() != DeliveryAvailabilityStatus.ONLINE) {
                    return false;
                }
                return assignmentRepository.findActiveForPartner(p.getId()).isEmpty();
            })
            .map(p -> scoreCandidate(p, rest))
            .sorted(Comparator.comparing(ScoredCandidate::score).reversed())
            .toList();

        if (candidates.isEmpty()) {
            recordLog(order, null, null, "NO_CANDIDATE", BigDecimal.ZERO, null,
                "No verified ONLINE partners without active deliveries available");
            throw new ApiException(
                Response.Status.CONFLICT,
                ErrorCode.CONFLICT,
                "No eligible online delivery partner available right now"
            );
        }

        ScoredCandidate winner = candidates.get(0);
        DeliveryAssignmentEntity assignment = new DeliveryAssignmentEntity();
        assignment.setOrder(order);
        assignment.setDeliveryPartner(winner.partner());
        assignment.setStatus(DeliveryAssignmentStatus.ASSIGNED);
        assignment.setEstimatedPayoutAmount(DEFAULT_PAYOUT);
        assignment.setEstimatedMinutes(rest.getEstimatedPrepMinutes() + 15);
        assignment.setExpiresAt(Instant.now().plus(ASSIGNMENT_EXPIRY_MINUTES, ChronoUnit.MINUTES));
        assignmentRepository.persist(assignment);
        assignmentRepository.getEntityManager().flush();

        recordLog(
            order,
            assignment,
            winner.partner(),
            "ASSIGNED",
            winner.score(),
            winner.distanceKm(),
            "Selected best partner (workload=" + winner.totalWorkload() + ")"
        );

        notificationService.createAndPush(
            winner.partner(),
            "DELIVERY_ASSIGNED",
            "New Delivery Offer: " + order.getOrderNumber(),
            "Pickup from " + rest.getName() + " (" + rest.getLocality() + ")",
            "ASSIGNMENT",
            String.valueOf(assignment.getId()),
            "ASSIGN_" + assignment.getId() + "_P_" + winner.partner().getId()
        );

        notificationService.createAndPush(
            order.getUser(),
            "DELIVERY_PARTNER_ASSIGNED",
            "Delivery Partner Assigned",
            "A delivery partner has been matched for order " + order.getOrderNumber(),
            "ORDER",
            String.valueOf(order.getId()),
            "ORDER_ASSIGNED_" + order.getId() + "_" + assignment.getId()
        );

        realtimeHub.publish(
            "partner:" + winner.partner().getId(),
            "ASSIGNMENT_OFFER",
            "New Delivery Offer",
            order.getOrderNumber() + " from " + rest.getName(),
            Map.of("assignmentId", assignment.getId(), "orderId", order.getId())
        );

        return new DeliveryAssignmentView(
            assignment.getId(),
            order.getId(),
            order.getOrderNumber(),
            order.getOrderStatus(),
            order.getPaymentMethod(),
            order.getPaymentStatus(),
            order.getTotalAmount(),
            assignment.getStatus(),
            order.getRestaurantNameSnapshot(),
            order.getRestaurantLocalitySnapshot(),
            rest.getAddressLine() + ", " + rest.getLocality() + ", " + rest.getCity(),
            "Hidden until accepted",
            "Hidden",
            "Hidden until accepted",
            null,
            assignment.getEstimatedPayoutAmount(),
            assignment.getEstimatedMinutes(),
            assignment.getExpiresAt(),
            null,
            null,
            null,
            null,
            null,
            assignment.getCreatedAt(),
            List.of()
        );
    }

    @Transactional
    public int processExpiredAssignmentsAndReassign() {
        Instant now = Instant.now();
        List<DeliveryAssignmentEntity> expired = assignmentRepository.find(
            "status = ?1 and expiresAt is not null and expiresAt < ?2",
            DeliveryAssignmentStatus.ASSIGNED,
            now
        ).list();

        int processed = 0;
        for (DeliveryAssignmentEntity a : expired) {
            a.setStatus(DeliveryAssignmentStatus.EXPIRED);
            a.setCancelledAt(now);
            a.setFailureReason("Assignment offer timed out");
            recordLog(
                a.getOrder(),
                a,
                a.getDeliveryPartner(),
                "EXPIRED",
                null,
                null,
                "Offer expired after timeout"
            );
            processed++;
            try {
                assignBestPartner(a.getOrder().getId());
            } catch (ApiException ignored) {
                // No fallback partner available right now; logged inside assignBestPartner
            }
        }
        return processed;
    }

    public List<AssignmentDecisionView> getDecisionLogs(Long orderId) {
        return assignmentLogRepository.findByOrderId(orderId).stream()
            .map(l -> new AssignmentDecisionView(
                l.getId(),
                l.getOrder().getId(),
                l.getAssignment() == null ? null : l.getAssignment().getId(),
                l.getCandidatePartner() == null ? null : l.getCandidatePartner().getId(),
                l.getDecision(),
                l.getScore(),
                l.getDistanceKm(),
                l.getReason(),
                l.getCreatedAt()
            ))
            .toList();
    }

    private ScoredCandidate scoreCandidate(UserAccountEntity partner, RestaurantEntity rest) {
        DeliveryPartnerLocationEntity loc = locationRepository.findByPartnerUserId(partner.getId()).orElse(null);
        BigDecimal distKm = null;
        double distancePenalty = 5.0; // Default neutral penalty if partner has no stored GPS yet
        if (loc != null && rest.getLatitude() != null && rest.getLongitude() != null) {
            double km = haversineKm(
                loc.getLatitude().doubleValue(),
                loc.getLongitude().doubleValue(),
                rest.getLatitude().doubleValue(),
                rest.getLongitude().doubleValue()
            );
            distKm = BigDecimal.valueOf(km).setScale(3, RoundingMode.HALF_UP);
            distancePenalty = km * 2.0;
        }
        long workload = assignmentRepository.count("deliveryPartner.id = ?1", partner.getId());
        double rawScore = 100.0 - distancePenalty - (workload * 1.5);
        BigDecimal score = BigDecimal.valueOf(Math.max(0.0, rawScore)).setScale(4, RoundingMode.HALF_UP);
        return new ScoredCandidate(partner, score, distKm, workload);
    }

    private void recordLog(
        OrderEntity order,
        DeliveryAssignmentEntity assignment,
        UserAccountEntity partner,
        String decision,
        BigDecimal score,
        BigDecimal distanceKm,
        String reason
    ) {
        DeliveryAssignmentLogEntity log = new DeliveryAssignmentLogEntity();
        log.setOrder(order);
        log.setAssignment(assignment);
        log.setCandidatePartner(partner);
        log.setDecision(decision);
        log.setScore(score);
        log.setDistanceKm(distanceKm);
        log.setReason(reason);
        assignmentLogRepository.persist(log);
    }

    private static double haversineKm(double lat1, double lon1, double lat2, double lon2) {
        double r = 6371.0;
        double dLat = Math.toRadians(lat2 - lat1);
        double dLon = Math.toRadians(lon2 - lon1);
        double a = Math.sin(dLat / 2) * Math.sin(dLat / 2)
            + Math.cos(Math.toRadians(lat1)) * Math.cos(Math.toRadians(lat2))
            * Math.sin(dLon / 2) * Math.sin(dLon / 2);
        return 2 * r * Math.atan2(Math.sqrt(a), Math.sqrt(1 - a));
    }
}
