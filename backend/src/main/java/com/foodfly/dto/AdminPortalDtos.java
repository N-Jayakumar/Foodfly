package com.foodfly.dto;

import com.fasterxml.jackson.annotation.JsonInclude;
import com.foodfly.entity.DeliveryAssignmentStatus;
import com.foodfly.entity.DeliveryAvailabilityStatus;
import com.foodfly.entity.DiscountType;
import com.foodfly.entity.OrderStatus;
import com.foodfly.entity.PaymentStatus;
import com.foodfly.entity.RefundStatus;
import com.foodfly.entity.SupportTicketStatus;
import com.foodfly.entity.UserStatus;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;

public final class AdminPortalDtos {

    private AdminPortalDtos() {
    }

    @JsonInclude(JsonInclude.Include.NON_NULL)
    public record AdminOverviewResponse(
        long totalCustomers,
        long activeRestaurants,
        long pendingRestaurantApprovals,
        long activeDeliveryPartners,
        long pendingDeliveryPartnerApprovals,
        long totalOrders,
        long completedOrders,
        long cancelledOrders,
        BigDecimal grossSales,
        BigDecimal totalRefunds,
        BigDecimal platformDeliveryFees,
        long openSupportTickets
    ) {}

    @JsonInclude(JsonInclude.Include.NON_NULL)
    public record AdminDeliveryPartnerView(
        Long userId,
        String fullName,
        String email,
        String phone,
        UserStatus status,
        String vehicleType,
        String vehicleNumber,
        String drivingLicenseNumber,
        DeliveryAvailabilityStatus availabilityStatus,
        long completedDeliveriesCount,
        long cancelledDeliveriesCount,
        BigDecimal totalEarnings,
        Instant createdAt
    ) {}

    @JsonInclude(JsonInclude.Include.NON_NULL)
    public record AdminOrderSummaryView(
        Long id,
        String orderNumber,
        OrderStatus orderStatus,
        PaymentStatus paymentStatus,
        RefundStatus refundStatus,
        Long customerId,
        String customerName,
        String customerEmail,
        Long restaurantId,
        String restaurantName,
        Long deliveryPartnerId,
        String deliveryPartnerName,
        DeliveryAssignmentStatus deliveryAssignmentStatus,
        BigDecimal totalAmount,
        String cancellationReason,
        Instant createdAt
    ) {}

    @JsonInclude(JsonInclude.Include.NON_NULL)
    public record AdminOrderTimelineEntry(
        OrderStatus fromStatus,
        OrderStatus toStatus,
        String actorRole,
        String notes,
        Instant changedAt
    ) {}

    @JsonInclude(JsonInclude.Include.NON_NULL)
    public record AdminOrderItemView(
        String foodName,
        int quantity,
        BigDecimal unitFinalPrice,
        BigDecimal lineTotal
    ) {}

    @JsonInclude(JsonInclude.Include.NON_NULL)
    public record AdminOrderDetailView(
        AdminOrderSummaryView summary,
        String deliveryAddressLine,
        String deliveryPhone,
        BigDecimal itemSubtotalAmount,
        BigDecimal couponDiscountAmount,
        BigDecimal deliveryFeeAmount,
        BigDecimal packagingFeeAmount,
        BigDecimal taxAmount,
        String couponCode,
        List<AdminOrderItemView> items,
        List<AdminOrderTimelineEntry> timeline
    ) {}

    @JsonInclude(JsonInclude.Include.NON_NULL)
    public record PagedAdminOrdersResponse(
        List<AdminOrderSummaryView> items,
        int page,
        int size,
        long totalItems,
        int totalPages
    ) {}

    @JsonInclude(JsonInclude.Include.NON_NULL)
    public record AdminPaymentView(
        Long id,
        String paymentReference,
        Long orderId,
        String orderNumber,
        String customerEmail,
        String gateway,
        String razorpayOrderId,
        String razorpayPaymentId,
        boolean signatureVerified,
        long amountPaise,
        BigDecimal amountInr,
        String currency,
        PaymentStatus status,
        String failureReason,
        Instant verifiedAt,
        Instant createdAt
    ) {}

    @JsonInclude(JsonInclude.Include.NON_NULL)
    public record AdminRefundView(
        Long id,
        Long orderId,
        String orderNumber,
        Long paymentId,
        String paymentReference,
        String requestedByEmail,
        String reviewedByAdminEmail,
        long amountPaise,
        BigDecimal amountInr,
        RefundStatus status,
        String reason,
        String adminNotes,
        String gatewayRefundId,
        Instant reviewedAt,
        Instant completedAt,
        Instant createdAt
    ) {}

    public record CreateRefundRequest(
        @NotNull(message = "Order ID is required")
        Long orderId,
        @NotBlank(message = "Refund reason is required")
        @Size(max = 500)
        String reason,
        @Min(value = 1, message = "Amount in paise must be positive")
        Long amountPaise
    ) {}

    public record RefundDecisionRequest(
        @NotNull(message = "Approve flag is required")
        Boolean approve,
        @Size(max = 500)
        String adminNotes,
        @Size(max = 80)
        String gatewayRefundId
    ) {}

    @JsonInclude(JsonInclude.Include.NON_NULL)
    public record AdminCouponView(
        Long id,
        String code,
        String description,
        DiscountType discountType,
        BigDecimal discountValue,
        BigDecimal minOrderAmount,
        BigDecimal maxDiscountAmount,
        Instant startsAt,
        Instant expiresAt,
        boolean active,
        Integer usageLimit,
        int perCustomerLimit,
        int usedCount,
        Long restaurantId,
        String restaurantName,
        String categoryName
    ) {}

    public record AdminCouponRequest(
        @NotBlank(message = "Coupon code is required")
        @Size(min = 3, max = 40)
        String code,
        @NotBlank(message = "Description is required")
        @Size(max = 255)
        String description,
        @NotNull(message = "Discount type is required")
        DiscountType discountType,
        @NotNull(message = "Discount value is required")
        @DecimalMin(value = "0.01", message = "Discount value must be greater than zero")
        BigDecimal discountValue,
        @NotNull(message = "Minimum order amount is required")
        @DecimalMin(value = "0.00", message = "Minimum order amount cannot be negative")
        BigDecimal minOrderAmount,
        BigDecimal maxDiscountAmount,
        @NotNull(message = "Start date is required")
        Instant startsAt,
        @NotNull(message = "Expiry date is required")
        Instant expiresAt,
        Boolean active,
        @Min(1)
        Integer usageLimit,
        @Min(1)
        Integer perCustomerLimit,
        Long restaurantId,
        @Size(max = 80)
        String categoryName
    ) {}

    public record AdminCouponStatusRequest(
        @NotNull(message = "Active flag is required")
        Boolean active
    ) {}

    @JsonInclude(JsonInclude.Include.NON_NULL)
    public record AdminSupportTicketView(
        Long id,
        String ticketNumber,
        Long userId,
        String userEmail,
        Long orderId,
        String orderNumber,
        String subject,
        String description,
        String category,
        String priority,
        SupportTicketStatus status,
        Long assignedAdminId,
        String assignedAdminEmail,
        String adminNotes,
        String resolutionNotes,
        Instant resolvedAt,
        Instant createdAt
    ) {}

    public record CreateSupportTicketRequest(
        @NotNull(message = "User ID is required")
        Long userId,
        Long orderId,
        @NotBlank(message = "Subject is required")
        @Size(max = 160)
        String subject,
        @NotBlank(message = "Description is required")
        @Size(max = 2000)
        String description,
        @Size(max = 40)
        String category,
        @Size(max = 20)
        String priority
    ) {}

    public record UpdateSupportTicketRequest(
        @NotNull(message = "Status is required")
        SupportTicketStatus status,
        Long assignedAdminId,
        @Size(max = 1000)
        String adminNotes,
        @Size(max = 1000)
        String resolutionNotes
    ) {}

    @JsonInclude(JsonInclude.Include.NON_NULL)
    public record DailyTrendPoint(
        String date,
        long orderCount,
        BigDecimal grossSales,
        long cancelledCount
    ) {}

    @JsonInclude(JsonInclude.Include.NON_NULL)
    public record RestaurantPerformancePoint(
        Long restaurantId,
        String restaurantName,
        long orderCount,
        BigDecimal grossSales
    ) {}

    @JsonInclude(JsonInclude.Include.NON_NULL)
    public record DeliveryPerformancePoint(
        Long partnerId,
        String partnerName,
        long completedCount,
        long cancelledCount,
        BigDecimal totalEarnings
    ) {}

    @JsonInclude(JsonInclude.Include.NON_NULL)
    public record AdminAnalyticsResponse(
        long totalOrdersInRange,
        long completedOrdersInRange,
        long cancelledOrdersInRange,
        long refundRequestsInRange,
        long activeCustomersInRange,
        BigDecimal grossSalesInRange,
        List<DailyTrendPoint> dailyTrends,
        List<RestaurantPerformancePoint> restaurantPerformance,
        List<DeliveryPerformancePoint> deliveryPerformance
    ) {}
}
