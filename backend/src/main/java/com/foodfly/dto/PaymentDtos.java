package com.foodfly.dto;

import com.fasterxml.jackson.annotation.JsonInclude;
import com.foodfly.dto.OrderDtos.OrderDetailView;
import com.foodfly.entity.OrderStatus;
import com.foodfly.entity.PaymentStatus;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.math.BigDecimal;
import java.time.Instant;

public final class PaymentDtos {

    private PaymentDtos() {
    }

    @JsonInclude(JsonInclude.Include.NON_NULL)
    public record RazorpayClientConfigResponse(
        boolean configured,
        String keyId,
        String mode,
        String currency
    ) {}

    public record CreateRazorpayOrderRequest(
        @NotNull(message = "Delivery address ID is required")
        Long addressId,

        @Size(max = 40)
        String couponCode,

        Integer redeemPoints,

        @NotBlank(message = "Idempotency key is required")
        @Size(min = 8, max = 80, message = "Idempotency key must be between 8 and 80 characters")
        String idempotencyKey
    ) {}

    public record CreateCodOrderRequest(
        @NotNull(message = "Delivery address ID is required")
        Long addressId,

        @Size(max = 40)
        String couponCode,

        @Size(max = 500)
        String customerInstructions,

        Integer redeemPoints,

        @NotBlank(message = "Idempotency key is required")
        @Size(min = 8, max = 80, message = "Idempotency key must be between 8 and 80 characters")
        String idempotencyKey
    ) {}

    @JsonInclude(JsonInclude.Include.NON_NULL)
    public record RazorpayOrderCreatedResponse(
        Long paymentId,
        String paymentReference,
        Long orderId,
        String orderNumber,
        String razorpayOrderId,
        String keyId,
        long amountPaise,
        BigDecimal amountInr,
        String currency,
        PaymentStatus paymentStatus,
        OrderStatus orderStatus,
        String customerName,
        String customerEmail,
        String customerPhone
    ) {}

    public record VerifyRazorpayPaymentRequest(
        @NotBlank(message = "Razorpay order ID is required")
        String razorpayOrderId,

        @NotBlank(message = "Razorpay payment ID is required")
        String razorpayPaymentId,

        @NotBlank(message = "Razorpay signature is required")
        String razorpaySignature
    ) {}

    public record PaymentFailureRequest(
        @Size(max = 500)
        String reason
    ) {}

    @JsonInclude(JsonInclude.Include.NON_NULL)
    public record PaymentVerificationResponse(
        Long paymentId,
        String paymentReference,
        PaymentStatus paymentStatus,
        OrderStatus orderStatus,
        boolean signatureVerified,
        Instant verifiedAt,
        OrderDetailView order
    ) {}

    @JsonInclude(JsonInclude.Include.NON_NULL)
    public record PaymentStatusView(
        Long paymentId,
        String paymentReference,
        Long orderId,
        String orderNumber,
        String razorpayOrderId,
        String razorpayPaymentId,
        boolean signatureVerified,
        long amountPaise,
        String currency,
        PaymentStatus status,
        OrderStatus orderStatus,
        String failureReason,
        Instant verifiedAt,
        Instant createdAt
    ) {}
}
