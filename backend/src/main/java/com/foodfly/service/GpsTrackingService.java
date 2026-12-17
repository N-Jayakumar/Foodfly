package com.foodfly.service;

import com.foodfly.dto.Phase9Dtos.OrderTrackingLocationView;
import com.foodfly.dto.Phase9Dtos.UpdateGpsLocationRequest;
import com.foodfly.entity.DeliveryAssignmentEntity;
import com.foodfly.entity.DeliveryAssignmentStatus;
import com.foodfly.entity.DeliveryPartnerLocationEntity;
import com.foodfly.entity.OrderEntity;
import com.foodfly.entity.OrderStatus;
import com.foodfly.entity.UserAccountEntity;
import com.foodfly.entity.UserProfileEntity;
import com.foodfly.exception.ApiException;
import com.foodfly.exception.ErrorCode;
import com.foodfly.repository.DeliveryAssignmentRepository;
import com.foodfly.repository.DeliveryPartnerLocationRepository;
import com.foodfly.repository.OrderRepository;
import com.foodfly.repository.UserProfileRepository;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;
import jakarta.transaction.Transactional;
import jakarta.ws.rs.core.Response;
import java.time.Duration;
import java.time.Instant;
import java.util.Map;

@ApplicationScoped
public class GpsTrackingService {

    private static final long STALE_THRESHOLD_SECONDS = 90L;

    @Inject
    DeliveryAssignmentRepository assignmentRepository;

    @Inject
    DeliveryPartnerLocationRepository locationRepository;

    @Inject
    OrderRepository orderRepository;

    @Inject
    UserProfileRepository userProfileRepository;

    @Inject
    RealtimeHubService realtimeHub;

    @Transactional
    public OrderTrackingLocationView updatePartnerLocation(
        UserAccountEntity partner,
        Long assignmentId,
        UpdateGpsLocationRequest req
    ) {
        DeliveryAssignmentEntity assignment = assignmentRepository.findByIdOptional(assignmentId)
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
                "You do not have permission to update location for this assignment"
            );
        }

        if (assignment.getStatus() != DeliveryAssignmentStatus.ACCEPTED
            && assignment.getStatus() != DeliveryAssignmentStatus.PICKED_UP) {
            throw new ApiException(
                Response.Status.CONFLICT,
                ErrorCode.CONFLICT,
                "GPS tracking is only active for ACCEPTED or PICKED_UP deliveries"
            );
        }

        Instant now = Instant.now();
        DeliveryPartnerLocationEntity loc = locationRepository.findByPartnerUserId(partner.getId())
            .orElseGet(() -> {
                DeliveryPartnerLocationEntity created = new DeliveryPartnerLocationEntity();
                created.setPartnerUserId(partner.getId());
                return created;
            });
        loc.setAssignment(assignment);
        loc.setLatitude(req.latitude());
        loc.setLongitude(req.longitude());
        loc.setAccuracyMeters(req.accuracyMeters());
        loc.setActiveTracking(true);
        loc.setRecordedAt(now);
        locationRepository.persist(loc);
        locationRepository.getEntityManager().flush();

        OrderEntity order = assignment.getOrder();
        OrderTrackingLocationView view = buildTrackingView(order, assignment, loc, partner);

        realtimeHub.publish(
            "order:" + order.getId(),
            "GPS_LOCATION_UPDATED",
            "Live Location Updated",
            "Delivery partner location updated for " + order.getOrderNumber(),
            view
        );
        realtimeHub.publish(
            "admin:platform",
            "GPS_LOCATION_UPDATED",
            "Live Location Updated",
            "Partner location updated for " + order.getOrderNumber(),
            Map.of("orderId", order.getId(), "partnerId", partner.getId())
        );

        return view;
    }

    @Transactional
    public void stopTrackingForPartner(Long partnerUserId) {
        locationRepository.findByPartnerUserId(partnerUserId).ifPresent(loc -> {
            loc.setActiveTracking(false);
            loc.setAssignment(null);
        });
    }

    public OrderTrackingLocationView getOrderTrackingForCustomer(UserAccountEntity customer, Long orderId) {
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
                "You cannot track another customer's order"
            );
        }
        return getOrderTrackingInternal(order);
    }

    public OrderTrackingLocationView getOrderTrackingForAdmin(Long orderId) {
        OrderEntity order = orderRepository.findByIdOptional(orderId)
            .orElseThrow(() -> new ApiException(
                Response.Status.NOT_FOUND,
                ErrorCode.RESOURCE_NOT_FOUND,
                "Order not found"
            ));
        return getOrderTrackingInternal(order);
    }

    private OrderTrackingLocationView getOrderTrackingInternal(OrderEntity order) {
        if (order.getOrderStatus() == OrderStatus.DELIVERED
            || order.getOrderStatus() == OrderStatus.CANCELLED
            || order.getOrderStatus() == OrderStatus.REJECTED) {
            return new OrderTrackingLocationView(
                order.getId(),
                order.getOrderNumber(),
                "STOPPED",
                false,
                null,
                null,
                null,
                null,
                null,
                0L
            );
        }

        DeliveryAssignmentEntity assignment = assignmentRepository.find(
            "order.id = ?1 and status in (?2, ?3) ORDER BY id DESC",
            order.getId(),
            DeliveryAssignmentStatus.ACCEPTED,
            DeliveryAssignmentStatus.PICKED_UP
        ).firstResultOptional().orElse(null);

        if (assignment == null || assignment.getDeliveryPartner() == null) {
            // Privacy rule: never expose partner coordinates before an authorized active assignment
            return new OrderTrackingLocationView(
                order.getId(),
                order.getOrderNumber(),
                "UNAVAILABLE",
                false,
                null,
                null,
                null,
                null,
                null,
                0L
            );
        }

        UserAccountEntity partner = assignment.getDeliveryPartner();
        DeliveryPartnerLocationEntity loc = locationRepository.findActiveByAssignmentId(assignment.getId())
            .orElse(null);

        return buildTrackingView(order, assignment, loc, partner);
    }

    private OrderTrackingLocationView buildTrackingView(
        OrderEntity order,
        DeliveryAssignmentEntity assignment,
        DeliveryPartnerLocationEntity loc,
        UserAccountEntity partner
    ) {
        UserProfileEntity profile = userProfileRepository.findByUserId(partner.getId()).orElse(null);
        String partnerName = profile == null ? "Delivery Partner" : profile.getFullName();

        if (loc == null || !loc.isActiveTracking() || loc.getRecordedAt() == null) {
            return new OrderTrackingLocationView(
                order.getId(),
                order.getOrderNumber(),
                "UNAVAILABLE",
                true,
                partnerName,
                null,
                null,
                null,
                null,
                0L
            );
        }

        long ageSeconds = Math.max(0L, Duration.between(loc.getRecordedAt(), Instant.now()).getSeconds());
        String state = ageSeconds > STALE_THRESHOLD_SECONDS ? "STALE" : "LIVE";

        return new OrderTrackingLocationView(
            order.getId(),
            order.getOrderNumber(),
            state,
            true,
            partnerName,
            loc.getLatitude(),
            loc.getLongitude(),
            loc.getAccuracyMeters(),
            loc.getRecordedAt(),
            ageSeconds
        );
    }
}
