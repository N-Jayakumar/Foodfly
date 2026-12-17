package com.foodfly.dto;

import com.fasterxml.jackson.annotation.JsonInclude;
import com.foodfly.entity.DeliveryAssignmentStatus;
import com.foodfly.entity.DeliveryAvailabilityStatus;
import com.foodfly.entity.OrderStatus;
import com.foodfly.entity.PaymentMethod;
import com.foodfly.entity.PaymentStatus;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;

public final class DeliveryDtos {

    private DeliveryDtos() {
    }

    public record UpdateAvailabilityRequest(
        @NotNull(message = "Availability status is required")
        DeliveryAvailabilityStatus status
    ) {}

    public record DeliveryActionReasonRequest(
        @Size(max = 500, message = "Reason cannot exceed 500 characters")
        String reason,
        Boolean codCashCollected
    ) {
        public DeliveryActionReasonRequest(String reason) {
            this(reason, null);
        }
    }

    @JsonInclude(JsonInclude.Include.NON_NULL)
    public record DeliveryItemSummaryView(
        String foodName,
        int quantity
    ) {}

    @JsonInclude(JsonInclude.Include.NON_NULL)
    public record DeliveryAssignmentView(
        Long id,
        Long orderId,
        String orderNumber,
        OrderStatus orderStatus,
        PaymentMethod paymentMethod,
        PaymentStatus paymentStatus,
        BigDecimal orderTotalAmount,
        DeliveryAssignmentStatus status,
        String restaurantName,
        String restaurantLocality,
        String restaurantPickupAddress,
        String customerRecipientName,
        String customerPhone,
        String customerDeliveryAddress,
        String customerInstructions,
        BigDecimal estimatedPayoutAmount,
        int estimatedMinutes,
        Instant expiresAt,
        Instant acceptedAt,
        Instant pickedUpAt,
        Instant deliveredAt,
        Instant cancelledAt,
        String failureReason,
        Instant createdAt,
        List<DeliveryItemSummaryView> items
    ) {}

    @JsonInclude(JsonInclude.Include.NON_NULL)
    public record DeliveryDashboardResponse(
        DeliveryAvailabilityStatus availabilityStatus,
        long newAssignmentsCount,
        long activeDeliveriesCount,
        long completedDeliveriesCount,
        long cancelledDeliveriesCount,
        BigDecimal todaysEarnings,
        BigDecimal totalEarnings,
        DeliveryAssignmentView activeAssignment,
        List<DeliveryAssignmentView> newAssignments
    ) {}

    @JsonInclude(JsonInclude.Include.NON_NULL)
    public record DeliveryEarningView(
        Long id,
        Long orderId,
        String orderNumber,
        String restaurantName,
        BigDecimal payoutAmount,
        Instant earnedAt,
        String notes
    ) {}

    @JsonInclude(JsonInclude.Include.NON_NULL)
    public record DeliveryEarningsSummaryResponse(
        BigDecimal dailyEarnings,
        BigDecimal weeklyEarnings,
        BigDecimal monthlyEarnings,
        BigDecimal totalEarnings,
        long completedDeliveriesCount,
        List<DeliveryEarningView> transactions
    ) {}
}
