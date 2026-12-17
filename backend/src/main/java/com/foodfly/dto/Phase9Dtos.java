package com.foodfly.dto;

import com.fasterxml.jackson.annotation.JsonInclude;
import com.foodfly.entity.ScheduledOrderStatus;
import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;

public final class Phase9Dtos {

    private Phase9Dtos() {
    }

    public record UpdateGpsLocationRequest(
        @NotNull(message = "Latitude is required")
        @DecimalMin(value = "-90.0", message = "Latitude must be >= -90")
        @DecimalMax(value = "90.0", message = "Latitude must be <= 90")
        BigDecimal latitude,
        @NotNull(message = "Longitude is required")
        @DecimalMin(value = "-180.0", message = "Longitude must be >= -180")
        @DecimalMax(value = "180.0", message = "Longitude must be <= 180")
        BigDecimal longitude,
        @DecimalMin(value = "0.0")
        BigDecimal accuracyMeters
    ) {}

    @JsonInclude(JsonInclude.Include.NON_NULL)
    public record OrderTrackingLocationView(
        Long orderId,
        String orderNumber,
        String trackingState, // LIVE, STALE, UNAVAILABLE, STOPPED
        boolean partnerAssigned,
        String partnerName,
        BigDecimal latitude,
        BigDecimal longitude,
        BigDecimal accuracyMeters,
        Instant recordedAt,
        long ageSeconds
    ) {}

    @JsonInclude(JsonInclude.Include.NON_NULL)
    public record NotificationView(
        Long id,
        String eventType,
        String title,
        String message,
        String resourceType,
        String resourceId,
        boolean read,
        Instant readAt,
        Instant createdAt
    ) {}

    @JsonInclude(JsonInclude.Include.NON_NULL)
    public record NotificationInboxResponse(
        long unreadCount,
        List<NotificationView> items,
        Long totalCount,
        Boolean hasMore,
        Integer page,
        Integer size
    ) {
        public NotificationInboxResponse(long unreadCount, List<NotificationView> items) {
            this(unreadCount, items, (long) items.size(), false, 0, items.size());
        }
    }

    public record NotificationPreferencesView(
        boolean orderUpdates,
        boolean paymentUpdates,
        boolean deliveryUpdates,
        boolean promotionalOffers,
        boolean accountAlerts
    ) {}

    public record UpdateNotificationPreferencesRequest(
        boolean orderUpdates,
        boolean paymentUpdates,
        boolean deliveryUpdates,
        boolean promotionalOffers
    ) {}

    public record ScheduledOrderItemRequest(
        @NotNull Long foodItemId,
        @NotNull Integer quantity
    ) {}

    public record CreateScheduledOrderRequest(
        @NotNull(message = "Restaurant ID is required")
        Long restaurantId,
        @NotNull(message = "Delivery address ID is required")
        Long addressId,
        @NotNull(message = "Scheduled date/time is required")
        Instant scheduledFor,
        @NotNull(message = "Items are required")
        @Size(min = 1, message = "At least one item is required")
        List<ScheduledOrderItemRequest> items,
        @Size(max = 40)
        String couponCode,
        @Size(max = 500)
        String customerInstructions
    ) {}

    @JsonInclude(JsonInclude.Include.NON_NULL)
    public record ScheduledOrderView(
        Long id,
        Long restaurantId,
        String restaurantName,
        Long addressId,
        String deliveryAddressLine,
        Instant scheduledFor,
        ScheduledOrderStatus status,
        String couponCode,
        String customerInstructions,
        Long executedOrderId,
        String failureReason,
        Instant processedAt,
        Instant createdAt
    ) {}

    @JsonInclude(JsonInclude.Include.NON_NULL)
    public record AssignmentDecisionView(
        Long id,
        Long orderId,
        Long assignmentId,
        Long candidatePartnerId,
        String decision,
        BigDecimal score,
        BigDecimal distanceKm,
        String reason,
        Instant createdAt
    ) {}

    @JsonInclude(JsonInclude.Include.NON_NULL)
    public record RealtimeEventMessage(
        String channel,
        String eventType,
        String title,
        String message,
        Object payload,
        Instant timestamp
    ) {}
}
