package com.foodfly.service;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.foodfly.config.FoodFlyConfig;
import com.foodfly.dto.AddressResponse;
import com.foodfly.dto.CartDtos.CartCustomizationView;
import com.foodfly.dto.CartDtos.CartItemView;
import com.foodfly.dto.CheckoutDtos.CheckoutQuoteRequest;
import com.foodfly.dto.CheckoutDtos.CheckoutQuoteResponse;
import com.foodfly.dto.OrderDtos.OrderDetailView;
import com.foodfly.dto.PaymentDtos.CreateCodOrderRequest;
import com.foodfly.dto.PaymentDtos.CreateRazorpayOrderRequest;
import com.foodfly.dto.PaymentDtos.PaymentStatusView;
import com.foodfly.dto.PaymentDtos.PaymentVerificationResponse;
import com.foodfly.dto.PaymentDtos.RazorpayClientConfigResponse;
import com.foodfly.dto.PaymentDtos.RazorpayOrderCreatedResponse;
import com.foodfly.dto.PaymentDtos.VerifyRazorpayPaymentRequest;
import com.foodfly.entity.CouponEntity;
import com.foodfly.entity.FoodItemEntity;
import com.foodfly.entity.OrderEntity;
import com.foodfly.entity.OrderItemCustomizationEntity;
import com.foodfly.entity.OrderItemEntity;
import com.foodfly.entity.OrderStatus;
import com.foodfly.entity.OrderStatusHistoryEntity;
import com.foodfly.entity.PaymentEntity;
import com.foodfly.entity.PaymentMethod;
import com.foodfly.entity.PaymentStatus;
import com.foodfly.entity.PaymentWebhookEventEntity;
import com.foodfly.entity.RestaurantEntity;
import com.foodfly.entity.UserAccountEntity;
import com.foodfly.entity.UserProfileEntity;
import com.foodfly.exception.ApiException;
import com.foodfly.exception.ErrorCode;
import com.foodfly.repository.CouponRepository;
import com.foodfly.repository.FoodItemRepository;
import com.foodfly.repository.OrderItemCustomizationRepository;
import com.foodfly.repository.OrderItemRepository;
import com.foodfly.repository.OrderRepository;
import com.foodfly.repository.OrderStatusHistoryRepository;
import com.foodfly.repository.PaymentRepository;
import com.foodfly.repository.PaymentWebhookEventRepository;
import com.foodfly.repository.RestaurantRepository;
import com.foodfly.repository.UserProfileRepository;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;
import jakarta.transaction.Transactional;
import jakarta.ws.rs.core.Response;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.time.Instant;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.HexFormat;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

/**
 * Orchestrates Razorpay Test Mode order creation, HMAC-SHA256 verification, webhook deduplication,
 * and atomic inventory reservation/commit/release.
 */
@ApplicationScoped
public class PaymentService {

    private static final DateTimeFormatter DATE_FMT = DateTimeFormatter.BASIC_ISO_DATE;

    @Inject
    FoodFlyConfig foodFlyConfig;

    @Inject
    CheckoutService checkoutService;

    @Inject
    CartService cartService;

    @Inject
    CouponService couponService;

    @Inject
    OrderService orderService;

    @Inject
    LoyaltyService loyaltyService;

    @Inject
    InventoryService inventoryService;

    @Inject
    AuditService auditService;

    @Inject
    RazorpayGatewayClient razorpayGatewayClient;

    @Inject
    RazorpaySignatureVerifier signatureVerifier;

    @Inject
    OrderRepository orderRepository;

    @Inject
    OrderItemRepository orderItemRepository;

    @Inject
    OrderItemCustomizationRepository orderItemCustomizationRepository;

    @Inject
    PaymentRepository paymentRepository;

    @Inject
    PaymentWebhookEventRepository webhookEventRepository;

    @Inject
    RestaurantRepository restaurantRepository;

    @Inject
    UserProfileRepository userProfileRepository;

    @Inject
    FoodItemRepository foodItemRepository;

    @Inject
    CouponRepository couponRepository;

    @Inject
    ObjectMapper objectMapper;

    @Inject
    OrderStatusHistoryRepository orderStatusHistoryRepository;

    @Inject
    NotificationService notificationService;

    @Inject
    RealtimeHubService realtimeHub;

    @Transactional
    public OrderDetailView placeCodOrder(
        UserAccountEntity customer,
        CreateCodOrderRequest request,
        String ipAddress
    ) {
        String idempotencyKey = request.idempotencyKey().trim();
        Optional<OrderEntity> existingOpt = orderRepository.findByUserAndIdempotencyKey(
            customer.getId(),
            idempotencyKey
        );
        if (existingOpt.isPresent()) {
            return orderService.toOrderDetailView(existingOpt.get());
        }

        CheckoutQuoteResponse quote = checkoutService.quoteCheckout(
            customer,
            new CheckoutQuoteRequest(request.addressId(), request.couponCode(), request.redeemPoints())
        );

        if (!quote.validForCheckout()) {
            String message = quote.validationMessages().isEmpty()
                ? "Cart is not ready for checkout"
                : quote.validationMessages().get(0);
            throw new ApiException(Response.Status.BAD_REQUEST, ErrorCode.VALIDATION_ERROR, message);
        }

        RestaurantEntity restaurant = restaurantRepository.findByIdOptional(quote.restaurant().id())
            .orElseThrow(() -> new ApiException(
                Response.Status.NOT_FOUND,
                ErrorCode.RESOURCE_NOT_FOUND,
                "Restaurant not found"
            ));

        for (CartItemView item : quote.items()) {
            inventoryService.reserveStockForCheckout(item.foodItemId(), item.quantity());
        }

        String orderNumber = generateOrderNumber();
        String paymentReference = generatePaymentReference();
        Instant now = Instant.now();

        OrderEntity order = persistOrderFromQuote(
            customer,
            quote,
            restaurant,
            orderNumber,
            OrderStatus.CONFIRMED,
            PaymentStatus.PENDING,
            PaymentMethod.COD,
            now,
            request.customerInstructions(),
            idempotencyKey
        );

        for (CartItemView item : quote.items()) {
            inventoryService.commitReservedStockIdempotent(
                customer,
                item.foodItemId(),
                item.quantity(),
                "order-commit-" + order.getId() + "-" + item.foodItemId(),
                orderNumber
            );
        }

        if (order.getCouponCode() != null && !order.getCouponCode().isBlank()) {
            couponRepository.findByCodeIgnoreCase(order.getCouponCode())
                .ifPresent(coupon -> couponService.recordRedemptionIdempotent(coupon, customer, order));
        }
        if (quote.bill().loyaltyPointsRedeemed() > 0) {
            BigDecimal eligibleSubtotal = quote.bill().netItemSubtotal()
                .subtract(quote.bill().couponDiscount())
                .max(BigDecimal.ZERO);
            loyaltyService.redeemPointsForOrderIdempotent(
                customer,
                order,
                quote.bill().loyaltyPointsRedeemed(),
                eligibleSubtotal
            );
        }

        long amountPaise = quote.bill().finalPayableAmount()
            .multiply(BigDecimal.valueOf(100))
            .longValueExact();

        PaymentEntity payment = new PaymentEntity();
        payment.setPaymentReference(paymentReference);
        payment.setOrder(order);
        payment.setUser(customer);
        payment.setGateway("COD");
        payment.setPaymentMethod(PaymentMethod.COD);
        payment.setRazorpayOrderId("COD-" + orderNumber);
        payment.setSignatureVerified(false);
        payment.setAmountPaise(amountPaise);
        payment.setCurrency("INR");
        payment.setStatus(PaymentStatus.PENDING);
        payment.setIdempotencyKey(idempotencyKey);
        paymentRepository.persist(payment);

        OrderStatusHistoryEntity history = new OrderStatusHistoryEntity();
        history.setOrder(order);
        history.setFromStatus(null);
        history.setToStatus(OrderStatus.CONFIRMED);
        history.setChangedByUser(customer);
        history.setActorRole("CUSTOMER");
        history.setNotes("Order placed with Cash on Delivery (payment pending collection)");
        orderStatusHistoryRepository.persist(history);

        cartService.clearCartAfterVerifiedOrder(customer);

        auditService.record(
            customer,
            "CUSTOMER",
            "COD_ORDER_PLACED",
            "ORDER",
            orderNumber,
            ipAddress,
            toJson(Map.of("paymentReference", paymentReference, "amount", order.getTotalAmount()))
        );

        notificationService.createAndPush(
            customer,
            "ORDER_PLACED",
            "Order Placed (Cash on Delivery)",
            "Your COD order " + orderNumber + " has been placed. Pay ₹" + order.getTotalAmount() + " on delivery.",
            "ORDER",
            String.valueOf(order.getId()),
            "COD_ORDER_CUST_" + order.getId()
        );
        if (restaurant.getOwner() != null) {
            notificationService.createAndPush(
                restaurant.getOwner(),
                "NEW_ORDER",
                "New COD Order Received",
                "New Cash on Delivery order " + orderNumber + " received for " + restaurant.getName() + ".",
                "ORDER",
                String.valueOf(order.getId()),
                "COD_ORDER_OWNER_" + order.getId()
            );
            realtimeHub.publish(
                "restaurant:" + restaurant.getId(),
                "ORDER_PLACED",
                "New COD Order",
                "Order " + orderNumber + " placed (COD)",
                Map.of("orderId", order.getId(), "orderNumber", orderNumber)
            );
        }

        return orderService.toOrderDetailView(order);
    }

    private OrderEntity persistOrderFromQuote(
        UserAccountEntity customer,
        CheckoutQuoteResponse quote,
        RestaurantEntity restaurant,
        String orderNumber,
        OrderStatus orderStatus,
        PaymentStatus paymentStatus,
        PaymentMethod paymentMethod,
        Instant confirmedAt,
        String customerInstructions,
        String idempotencyKey
    ) {
        OrderEntity order = new OrderEntity();
        order.setOrderNumber(orderNumber);
        order.setUser(customer);
        order.setRestaurant(restaurant);
        order.setRestaurantNameSnapshot(restaurant.getName());
        order.setRestaurantLocalitySnapshot(restaurant.getLocality());

        AddressResponse address = quote.selectedAddress();
        order.setDeliveryRecipientName(address.recipientName());
        order.setDeliveryPhone(address.phoneNumber());
        order.setDeliveryAddressLine(formatAddressLine(address));
        order.setDeliveryAddressSnapshot(toJson(address));

        order.setItemSubtotalAmount(quote.bill().itemSubtotal());
        order.setItemDiscountAmount(quote.bill().itemDiscount());
        order.setCouponCode(quote.appliedCoupon() == null ? null : quote.appliedCoupon().code());
        order.setCouponDiscountAmount(quote.bill().couponDiscount());
        order.setDeliveryFeeAmount(quote.bill().deliveryFee());
        order.setPackagingFeeAmount(quote.bill().packagingFee());
        order.setTaxAmount(quote.bill().totalTax());
        order.setTaxBreakdownJson(toJson(quote.bill().taxBreakdown()));
        order.setTotalAmount(quote.bill().finalPayableAmount());
        order.setOrderStatus(orderStatus);
        order.setPaymentStatus(paymentStatus);
        order.setPaymentMethod(paymentMethod);
        order.setConfirmedAt(confirmedAt);
        if (customerInstructions != null && !customerInstructions.isBlank()) {
            order.setCustomerInstructions(customerInstructions.trim());
        }
        order.setIdempotencyKey(idempotencyKey);
        orderRepository.persist(order);

        for (CartItemView itemView : quote.items()) {
            FoodItemEntity food = foodItemRepository.findByIdOptional(itemView.foodItemId())
                .orElseThrow(() -> new ApiException(
                    Response.Status.NOT_FOUND,
                    ErrorCode.RESOURCE_NOT_FOUND,
                    "Food item not found"
                ));

            OrderItemEntity orderItem = new OrderItemEntity();
            orderItem.setOrder(order);
            orderItem.setFoodItem(food);
            orderItem.setFoodNameSnapshot(itemView.name());
            orderItem.setDietaryTypeSnapshot(itemView.dietaryType());
            orderItem.setUnitBasePrice(itemView.effectiveBasePrice());
            orderItem.setUnitCustomizationPrice(itemView.customizationTotalPerUnit());
            orderItem.setUnitFinalPrice(itemView.unitPrice());
            orderItem.setQuantity(itemView.quantity());
            orderItem.setLineTotal(itemView.lineTotal());
            orderItemRepository.persist(orderItem);

            for (CartCustomizationView cust : itemView.selectedCustomizations()) {
                OrderItemCustomizationEntity custEntity = new OrderItemCustomizationEntity();
                custEntity.setOrderItem(orderItem);
                custEntity.setOptionId(cust.optionId());
                custEntity.setGroupNameSnapshot(cust.groupName());
                custEntity.setOptionNameSnapshot(cust.optionName());
                custEntity.setAdditionalPriceSnapshot(cust.additionalPrice());
                orderItemCustomizationRepository.persist(custEntity);
            }
        }
        return order;
    }

    public RazorpayClientConfigResponse getClientConfig() {
        String keyId = foodFlyConfig.razorpay().keyId().orElse("").trim();
        String keySecret = foodFlyConfig.razorpay().keySecret().orElse("").trim();
        boolean configured = !keyId.isEmpty() && !keySecret.isEmpty() && keyId.startsWith("rzp_test_");
        return new RazorpayClientConfigResponse(
            configured,
            configured ? keyId : null,
            "TEST",
            "INR"
        );
    }

    @Transactional
    public RazorpayOrderCreatedResponse createRazorpayOrder(
        UserAccountEntity customer,
        CreateRazorpayOrderRequest request,
        String ipAddress
    ) {
        String idempotencyKey = request.idempotencyKey().trim();
        Optional<PaymentEntity> existingPaymentOpt = paymentRepository.findByUserAndIdempotencyKey(
            customer.getId(),
            idempotencyKey
        );
        if (existingPaymentOpt.isPresent()) {
            PaymentEntity existing = existingPaymentOpt.get();
            OrderEntity existingOrder = existing.getOrder();
            String keyId = foodFlyConfig.razorpay().keyId().orElse("");
            String customerName = resolveCustomerName(customer);
            return new RazorpayOrderCreatedResponse(
                existing.getId(),
                existing.getPaymentReference(),
                existingOrder.getId(),
                existingOrder.getOrderNumber(),
                existing.getRazorpayOrderId(),
                keyId,
                existing.getAmountPaise(),
                existingOrder.getTotalAmount(),
                existing.getCurrency(),
                existing.getStatus(),
                existingOrder.getOrderStatus(),
                customerName,
                customer.getEmail(),
                customer.getPhone()
            );
        }

        String keyId = foodFlyConfig.razorpay().keyId().orElse("").trim();
        String keySecret = foodFlyConfig.razorpay().keySecret().orElse("").trim();
        if (keyId.isEmpty() || keySecret.isEmpty() || !keyId.startsWith("rzp_test_")) {
            throw new ApiException(
                Response.Status.SERVICE_UNAVAILABLE,
                ErrorCode.SERVICE_UNAVAILABLE,
                "Razorpay test mode credentials are not configured on the server"
            );
        }

        CheckoutQuoteResponse quote = checkoutService.quoteCheckout(
            customer,
            new CheckoutQuoteRequest(request.addressId(), request.couponCode(), request.redeemPoints())
        );

        if (!quote.validForCheckout()) {
            String message = quote.validationMessages().isEmpty()
                ? "Cart is not ready for checkout"
                : quote.validationMessages().get(0);
            throw new ApiException(Response.Status.BAD_REQUEST, ErrorCode.VALIDATION_ERROR, message);
        }

        RestaurantEntity restaurant = restaurantRepository.findByIdOptional(quote.restaurant().id())
            .orElseThrow(() -> new ApiException(
                Response.Status.NOT_FOUND,
                ErrorCode.RESOURCE_NOT_FOUND,
                "Restaurant not found"
            ));

        // Reserve stock atomically before creating Razorpay order.
        for (CartItemView item : quote.items()) {
            inventoryService.reserveStockForCheckout(item.foodItemId(), item.quantity());
        }

        String orderNumber = generateOrderNumber();
        String paymentReference = generatePaymentReference();

        OrderEntity order = persistOrderFromQuote(
            customer,
            quote,
            restaurant,
            orderNumber,
            OrderStatus.PAYMENT_PENDING,
            PaymentStatus.CREATED,
            PaymentMethod.RAZORPAY,
            null,
            null,
            idempotencyKey
        );

        if (quote.bill().loyaltyPointsRedeemed() > 0) {
            BigDecimal eligibleSubtotal = quote.bill().netItemSubtotal()
                .subtract(quote.bill().couponDiscount())
                .max(BigDecimal.ZERO);
            loyaltyService.redeemPointsForOrderIdempotent(
                customer,
                order,
                quote.bill().loyaltyPointsRedeemed(),
                eligibleSubtotal
            );
        }

        long amountPaise = quote.bill().finalPayableAmount()
            .multiply(BigDecimal.valueOf(100))
            .longValueExact();

        RazorpayGatewayClient.RazorpayOrderResult rzpOrder = razorpayGatewayClient.createOrder(
            amountPaise,
            "INR",
            orderNumber,
            Map.of(
                "orderNumber", orderNumber,
                "customerId", String.valueOf(customer.getId()),
                "restaurantId", String.valueOf(restaurant.getId())
            )
        );

        PaymentEntity payment = new PaymentEntity();
        payment.setPaymentReference(paymentReference);
        payment.setOrder(order);
        payment.setUser(customer);
        payment.setGateway("RAZORPAY");
        payment.setPaymentMethod(PaymentMethod.RAZORPAY);
        payment.setRazorpayOrderId(rzpOrder.razorpayOrderId());
        payment.setSignatureVerified(false);
        payment.setAmountPaise(amountPaise);
        payment.setCurrency("INR");
        payment.setStatus(PaymentStatus.CREATED);
        payment.setIdempotencyKey(idempotencyKey);
        paymentRepository.persist(payment);

        auditService.record(
            customer,
            "CUSTOMER",
            "PAYMENT_ORDER_CREATED",
            "PAYMENT",
            paymentReference,
            ipAddress,
            toJson(Map.of("orderNumber", orderNumber, "razorpayOrderId", rzpOrder.razorpayOrderId(), "amountPaise", amountPaise))
        );

        String customerName = resolveCustomerName(customer);
        return new RazorpayOrderCreatedResponse(
            payment.getId(),
            payment.getPaymentReference(),
            order.getId(),
            order.getOrderNumber(),
            rzpOrder.razorpayOrderId(),
            keyId,
            amountPaise,
            order.getTotalAmount(),
            "INR",
            payment.getStatus(),
            order.getOrderStatus(),
            customerName,
            customer.getEmail(),
            customer.getPhone()
        );
    }

    @Transactional(dontRollbackOn = ApiException.class)
    public PaymentVerificationResponse verifyPayment(
        UserAccountEntity customer,
        VerifyRazorpayPaymentRequest request,
        String ipAddress
    ) {
        PaymentEntity payment = paymentRepository.findByRazorpayOrderIdForUpdate(request.razorpayOrderId().trim())
            .orElseThrow(() -> new ApiException(
                Response.Status.NOT_FOUND,
                ErrorCode.RESOURCE_NOT_FOUND,
                "Payment order not found"
            ));

        if (!payment.getUser().getId().equals(customer.getId())) {
            throw new ApiException(
                Response.Status.FORBIDDEN,
                ErrorCode.FORBIDDEN,
                "You do not have permission to verify this payment"
            );
        }

        OrderEntity order = payment.getOrder();

        if (payment.getStatus() == PaymentStatus.CAPTURED && payment.isSignatureVerified()) {
            return new PaymentVerificationResponse(
                payment.getId(),
                payment.getPaymentReference(),
                payment.getStatus(),
                order.getOrderStatus(),
                true,
                payment.getVerifiedAt(),
                orderService.toOrderDetailView(order)
            );
        }

        String keySecret = foodFlyConfig.razorpay().keySecret().orElse("").trim();
        boolean valid = signatureVerifier.verifyPaymentSignature(
            request.razorpayOrderId().trim(),
            request.razorpayPaymentId().trim(),
            request.razorpaySignature().trim(),
            keySecret
        );

        if (!valid) {
            finalizeFailedOrCancelled(
                customer,
                payment,
                order,
                PaymentStatus.FAILED,
                OrderStatus.PAYMENT_FAILED,
                "Invalid Razorpay payment signature",
                ipAddress
            );
            throw new ApiException(
                Response.Status.BAD_REQUEST,
                ErrorCode.VALIDATION_ERROR,
                "Payment signature verification failed"
            );
        }

        confirmPaymentAndOrder(
            customer,
            payment,
            order,
            request.razorpayPaymentId().trim(),
            true,
            "PAYMENT_VERIFIED",
            ipAddress
        );

        return new PaymentVerificationResponse(
            payment.getId(),
            payment.getPaymentReference(),
            payment.getStatus(),
            order.getOrderStatus(),
            true,
            payment.getVerifiedAt(),
            orderService.toOrderDetailView(order)
        );
    }

    @Transactional
    public PaymentStatusView markPaymentFailed(
        UserAccountEntity customer,
        Long paymentId,
        String reason,
        String ipAddress
    ) {
        PaymentEntity payment = requireOwnedPayment(customer, paymentId);
        OrderEntity order = payment.getOrder();
        if (payment.getStatus() == PaymentStatus.CAPTURED) {
            throw new ApiException(
                Response.Status.CONFLICT,
                ErrorCode.CONFLICT,
                "Payment has already been captured and cannot be marked failed"
            );
        }
        finalizeFailedOrCancelled(
            customer,
            payment,
            order,
            PaymentStatus.FAILED,
            OrderStatus.PAYMENT_FAILED,
            reason == null || reason.isBlank() ? "Payment failed at gateway" : reason.trim(),
            ipAddress
        );
        return toStatusView(payment);
    }

    @Transactional
    public PaymentStatusView markPaymentCancelled(
        UserAccountEntity customer,
        Long paymentId,
        String reason,
        String ipAddress
    ) {
        PaymentEntity payment = requireOwnedPayment(customer, paymentId);
        OrderEntity order = payment.getOrder();
        if (payment.getStatus() == PaymentStatus.CAPTURED) {
            throw new ApiException(
                Response.Status.CONFLICT,
                ErrorCode.CONFLICT,
                "Payment has already been captured and cannot be cancelled"
            );
        }
        finalizeFailedOrCancelled(
            customer,
            payment,
            order,
            PaymentStatus.CANCELLED,
            OrderStatus.CANCELLED,
            reason == null || reason.isBlank() ? "Payment cancelled by customer" : reason.trim(),
            ipAddress
        );
        return toStatusView(payment);
    }

    @Transactional
    public PaymentStatusView getPaymentStatus(UserAccountEntity customer, Long paymentId) {
        PaymentEntity payment = requireOwnedPayment(customer, paymentId);
        return toStatusView(payment);
    }

    @Transactional
    public void handleWebhook(String rawBody, String signatureHeader, String eventIdHeader, String ipAddress) {
        String webhookSecret = foodFlyConfig.razorpay().webhookSecret().orElse("").trim();
        if (webhookSecret.isEmpty()) {
            throw new ApiException(
                Response.Status.SERVICE_UNAVAILABLE,
                ErrorCode.SERVICE_UNAVAILABLE,
                "Razorpay webhook secret is not configured"
            );
        }
        if (!signatureVerifier.verifyWebhookSignature(rawBody, signatureHeader, webhookSecret)) {
            throw new ApiException(
                Response.Status.UNAUTHORIZED,
                ErrorCode.UNAUTHORIZED,
                "Invalid Razorpay webhook signature"
            );
        }

        JsonNode root;
        try {
            root = objectMapper.readTree(rawBody);
        } catch (Exception ex) {
            throw new ApiException(Response.Status.BAD_REQUEST, ErrorCode.BAD_REQUEST, "Malformed webhook JSON");
        }

        String eventType = root.path("event").asText("unknown");
        String razorpayOrderId = root.path("payload").path("payment").path("entity").path("order_id").asText(null);
        String razorpayPaymentId = root.path("payload").path("payment").path("entity").path("id").asText(null);
        String eventId = (eventIdHeader != null && !eventIdHeader.isBlank())
            ? eventIdHeader.trim()
            : sha256Hex(rawBody);

        Optional<PaymentWebhookEventEntity> existingEvent = webhookEventRepository.findByEventId(eventId);
        if (existingEvent.isPresent() && existingEvent.get().isProcessed()) {
            return;
        }

        PaymentWebhookEventEntity eventLog = existingEvent.orElseGet(() -> {
            PaymentWebhookEventEntity entity = new PaymentWebhookEventEntity();
            entity.setEventId(eventId);
            entity.setEventType(eventType);
            entity.setRazorpayOrderId(razorpayOrderId);
            entity.setRazorpayPaymentId(razorpayPaymentId);
            entity.setPayloadJson(rawBody);
            entity.setProcessed(false);
            webhookEventRepository.persist(entity);
            return entity;
        });

        if (razorpayOrderId != null && !razorpayOrderId.isBlank()) {
            paymentRepository.findByRazorpayOrderIdForUpdate(razorpayOrderId).ifPresent(payment -> {
                OrderEntity order = payment.getOrder();
                UserAccountEntity customer = payment.getUser();
                if ("payment.captured".equals(eventType) || "order.paid".equals(eventType)) {
                    if (payment.getStatus() != PaymentStatus.CAPTURED) {
                        confirmPaymentAndOrder(
                            customer,
                            payment,
                            order,
                            razorpayPaymentId,
                            true,
                            "PAYMENT_WEBHOOK_CAPTURED",
                            ipAddress
                        );
                    }
                } else if ("payment.failed".equals(eventType)) {
                    if (payment.getStatus() != PaymentStatus.CAPTURED
                        && payment.getStatus() != PaymentStatus.FAILED
                        && payment.getStatus() != PaymentStatus.CANCELLED) {
                        String failureReason = root.path("payload").path("payment").path("entity")
                            .path("error_description").asText("Payment failed via webhook");
                        finalizeFailedOrCancelled(
                            customer,
                            payment,
                            order,
                            PaymentStatus.FAILED,
                            OrderStatus.PAYMENT_FAILED,
                            failureReason,
                            ipAddress
                        );
                    }
                }
            });
        }

        eventLog.setProcessed(true);
        eventLog.setProcessedAt(Instant.now());
    }

    private void confirmPaymentAndOrder(
        UserAccountEntity customer,
        PaymentEntity payment,
        OrderEntity order,
        String razorpayPaymentId,
        boolean signatureVerified,
        String auditAction,
        String ipAddress
    ) {
        if (razorpayPaymentId != null && !razorpayPaymentId.isBlank()) {
            payment.setRazorpayPaymentId(razorpayPaymentId);
        }
        payment.setSignatureVerified(signatureVerified);
        payment.setStatus(PaymentStatus.CAPTURED);
        payment.setFailureReason(null);
        payment.setVerifiedAt(Instant.now());

        order.setPaymentStatus(PaymentStatus.CAPTURED);
        order.setOrderStatus(OrderStatus.CONFIRMED);
        if (order.getConfirmedAt() == null) {
            order.setConfirmedAt(Instant.now());
        }

        List<OrderItemEntity> orderItems = orderItemRepository.findByOrderId(order.getId());
        for (OrderItemEntity item : orderItems) {
            inventoryService.commitReservedStockIdempotent(
                customer,
                item.getFoodItem().getId(),
                item.getQuantity(),
                "order-commit-" + order.getId() + "-" + item.getFoodItem().getId(),
                order.getOrderNumber()
            );
        }

        if (order.getCouponCode() != null && !order.getCouponCode().isBlank()) {
            couponRepository.findByCodeIgnoreCase(order.getCouponCode())
                .ifPresent(coupon -> couponService.recordRedemptionIdempotent(coupon, customer, order));
        }

        cartService.clearCartAfterVerifiedOrder(customer);

        auditService.record(
            customer,
            "CUSTOMER",
            auditAction,
            "ORDER",
            order.getOrderNumber(),
            ipAddress,
            toJson(Map.of(
                "paymentReference", payment.getPaymentReference(),
                "razorpayOrderId", payment.getRazorpayOrderId(),
                "razorpayPaymentId", razorpayPaymentId == null ? "" : razorpayPaymentId
            ))
        );
    }

    private void finalizeFailedOrCancelled(
        UserAccountEntity customer,
        PaymentEntity payment,
        OrderEntity order,
        PaymentStatus targetPaymentStatus,
        OrderStatus targetOrderStatus,
        String reason,
        String ipAddress
    ) {
        if (payment.getStatus() == PaymentStatus.FAILED || payment.getStatus() == PaymentStatus.CANCELLED) {
            return;
        }
        payment.setStatus(targetPaymentStatus);
        payment.setFailureReason(reason);
        order.setPaymentStatus(targetPaymentStatus);
        order.setOrderStatus(targetOrderStatus);

        List<OrderItemEntity> orderItems = orderItemRepository.findByOrderId(order.getId());
        for (OrderItemEntity item : orderItems) {
            inventoryService.releaseReservedStockIdempotent(
                customer,
                item.getFoodItem().getId(),
                item.getQuantity(),
                "order-release-" + order.getId() + "-" + item.getFoodItem().getId(),
                order.getOrderNumber(),
                reason
            );
        }

        auditService.record(
            customer,
            "CUSTOMER",
            targetPaymentStatus == PaymentStatus.CANCELLED ? "PAYMENT_CANCELLED" : "PAYMENT_FAILED",
            "ORDER",
            order.getOrderNumber(),
            ipAddress,
            toJson(Map.of("paymentReference", payment.getPaymentReference(), "reason", reason))
        );
    }

    private String resolveCustomerName(UserAccountEntity customer) {
        return userProfileRepository.findByUserId(customer.getId())
            .map(UserProfileEntity::getFullName)
            .filter(name -> name != null && !name.isBlank())
            .orElse(customer.getEmail());
    }

    private PaymentEntity requireOwnedPayment(UserAccountEntity customer, Long paymentId) {
        PaymentEntity payment = paymentRepository.findByIdOptional(paymentId)
            .orElseThrow(() -> new ApiException(
                Response.Status.NOT_FOUND,
                ErrorCode.RESOURCE_NOT_FOUND,
                "Payment not found"
            ));
        if (!payment.getUser().getId().equals(customer.getId())) {
            throw new ApiException(
                Response.Status.FORBIDDEN,
                ErrorCode.FORBIDDEN,
                "You do not have permission to access this payment"
            );
        }
        return payment;
    }

    private PaymentStatusView toStatusView(PaymentEntity payment) {
        OrderEntity order = payment.getOrder();
        return new PaymentStatusView(
            payment.getId(),
            payment.getPaymentReference(),
            order.getId(),
            order.getOrderNumber(),
            payment.getRazorpayOrderId(),
            payment.getRazorpayPaymentId(),
            payment.isSignatureVerified(),
            payment.getAmountPaise(),
            payment.getCurrency(),
            payment.getStatus(),
            order.getOrderStatus(),
            payment.getFailureReason(),
            payment.getVerifiedAt(),
            payment.getCreatedAt()
        );
    }

    private static String generateOrderNumber() {
        String date = DATE_FMT.format(LocalDate.now());
        String suffix = UUID.randomUUID().toString().replace("-", "").substring(0, 8).toUpperCase();
        return "FF-" + date + "-" + suffix;
    }

    private static String generatePaymentReference() {
        return "PAY-" + UUID.randomUUID().toString().replace("-", "").substring(0, 12).toUpperCase();
    }

    private static String formatAddressLine(AddressResponse address) {
        StringBuilder sb = new StringBuilder();
        sb.append(address.buildingDetails()).append(", ").append(address.street())
            .append(", ").append(address.area())
            .append(", ").append(address.city())
            .append(", ").append(address.state())
            .append(" - ").append(address.postalCode());
        if (address.landmark() != null && !address.landmark().isBlank()) {
            sb.append(" (Near ").append(address.landmark().trim()).append(")");
        }
        return sb.toString();
    }

    private String toJson(Object value) {
        try {
            return objectMapper.writeValueAsString(value);
        } catch (Exception ex) {
            return "{}";
        }
    }

    private static String sha256Hex(String input) {
        try {
            MessageDigest md = MessageDigest.getInstance("SHA-256");
            return HexFormat.of().formatHex(md.digest(input.getBytes(StandardCharsets.UTF_8)));
        } catch (Exception ex) {
            return UUID.randomUUID().toString();
        }
    }
}
