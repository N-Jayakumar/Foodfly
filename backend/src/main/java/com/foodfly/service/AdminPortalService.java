package com.foodfly.service;

import com.foodfly.dto.AdminPortalDtos.AdminAnalyticsResponse;
import com.foodfly.dto.AdminPortalDtos.AdminCouponRequest;
import com.foodfly.dto.AdminPortalDtos.AdminCouponView;
import com.foodfly.dto.AdminPortalDtos.AdminDeliveryPartnerView;
import com.foodfly.dto.AdminPortalDtos.AdminOrderDetailView;
import com.foodfly.dto.AdminPortalDtos.AdminOrderItemView;
import com.foodfly.dto.AdminPortalDtos.AdminOrderSummaryView;
import com.foodfly.dto.AdminPortalDtos.AdminOrderTimelineEntry;
import com.foodfly.dto.AdminPortalDtos.AdminOverviewResponse;
import com.foodfly.dto.AdminPortalDtos.AdminPaymentView;
import com.foodfly.dto.AdminPortalDtos.AdminRefundView;
import com.foodfly.dto.AdminPortalDtos.AdminSupportTicketView;
import com.foodfly.dto.AdminPortalDtos.CreateRefundRequest;
import com.foodfly.dto.AdminPortalDtos.CreateSupportTicketRequest;
import com.foodfly.dto.AdminPortalDtos.DailyTrendPoint;
import com.foodfly.dto.AdminPortalDtos.DeliveryPerformancePoint;
import com.foodfly.dto.AdminPortalDtos.PagedAdminOrdersResponse;
import com.foodfly.dto.AdminPortalDtos.RefundDecisionRequest;
import com.foodfly.dto.AdminPortalDtos.RestaurantPerformancePoint;
import com.foodfly.dto.AdminPortalDtos.UpdateSupportTicketRequest;
import com.foodfly.entity.CouponEntity;
import com.foodfly.entity.DeliveryAssignmentEntity;
import com.foodfly.entity.DeliveryAssignmentStatus;
import com.foodfly.entity.DeliveryAvailabilityStatus;
import com.foodfly.entity.DeliveryEarningEntity;
import com.foodfly.entity.DiscountType;
import com.foodfly.entity.OrderEntity;
import com.foodfly.entity.OrderStatus;
import com.foodfly.entity.PaymentEntity;
import com.foodfly.entity.PaymentStatus;
import com.foodfly.entity.RefundRequestEntity;
import com.foodfly.entity.RefundStatus;
import com.foodfly.entity.RestaurantApprovalStatus;
import com.foodfly.entity.RestaurantEntity;
import com.foodfly.entity.SupportTicketEntity;
import com.foodfly.entity.SupportTicketStatus;
import com.foodfly.entity.UserAccountEntity;
import com.foodfly.entity.UserProfileEntity;
import com.foodfly.entity.UserRoleEntity;
import com.foodfly.entity.UserStatus;
import com.foodfly.exception.ApiException;
import com.foodfly.exception.ErrorCode;
import com.foodfly.repository.CouponRepository;
import com.foodfly.repository.DeliveryAssignmentRepository;
import com.foodfly.repository.DeliveryEarningRepository;
import com.foodfly.repository.DeliveryPartnerAvailabilityRepository;
import com.foodfly.repository.OrderItemRepository;
import com.foodfly.repository.OrderRepository;
import com.foodfly.repository.OrderStatusHistoryRepository;
import com.foodfly.repository.PaymentRepository;
import com.foodfly.repository.RefundRequestRepository;
import com.foodfly.repository.RestaurantRepository;
import com.foodfly.repository.SupportTicketRepository;
import com.foodfly.repository.UserAccountRepository;
import com.foodfly.repository.UserProfileRepository;
import com.foodfly.repository.UserRoleRepository;
import com.foodfly.security.RoleConstants;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;
import jakarta.transaction.Transactional;
import jakarta.ws.rs.core.Response;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;

@ApplicationScoped
public class AdminPortalService {

    @Inject
    UserAccountRepository userAccountRepository;

    @Inject
    UserProfileRepository userProfileRepository;

    @Inject
    UserRoleRepository userRoleRepository;

    @Inject
    RestaurantRepository restaurantRepository;

    @Inject
    OrderRepository orderRepository;

    @Inject
    OrderItemRepository orderItemRepository;

    @Inject
    OrderStatusHistoryRepository orderStatusHistoryRepository;

    @Inject
    PaymentRepository paymentRepository;

    @Inject
    RefundRequestRepository refundRequestRepository;

    @Inject
    CouponRepository couponRepository;

    @Inject
    SupportTicketRepository supportTicketRepository;

    @Inject
    DeliveryPartnerAvailabilityRepository availabilityRepository;

    @Inject
    DeliveryAssignmentRepository assignmentRepository;

    @Inject
    DeliveryEarningRepository earningRepository;

    @Inject
    AuditService auditService;

    public AdminOverviewResponse getOverview(LocalDate fromDate, LocalDate toDate) {
        Instant from = fromDate == null ? null : fromDate.atStartOfDay().toInstant(ZoneOffset.UTC);
        Instant to = toDate == null ? null : toDate.plusDays(1).atStartOfDay().toInstant(ZoneOffset.UTC);

        List<UserRoleEntity> allRoles = userRoleRepository.listAll();
        long totalCustomers = allRoles.stream()
            .filter(ur -> RoleConstants.CUSTOMER.equals(ur.getRole().getCode()))
            .map(ur -> ur.getUser().getId())
            .distinct()
            .count();

        List<UserAccountEntity> partners = allRoles.stream()
            .filter(ur -> RoleConstants.DELIVERY_PARTNER.equals(ur.getRole().getCode()))
            .map(UserRoleEntity::getUser)
            .distinct()
            .toList();
        long activePartners = partners.stream().filter(u -> u.getStatus() == UserStatus.ACTIVE).count();
        long pendingPartners = partners.stream().filter(u -> u.getStatus() == UserStatus.PENDING_APPROVAL).count();

        List<RestaurantEntity> restaurants = restaurantRepository.listAll();
        long activeRestaurants = restaurants.stream()
            .filter(r -> r.isActive() && r.getApprovalStatus() == RestaurantApprovalStatus.APPROVED)
            .count();
        long pendingRestaurants = restaurants.stream()
            .filter(r -> r.getApprovalStatus() == RestaurantApprovalStatus.PENDING_APPROVAL)
            .count();

        List<OrderEntity> orders = orderRepository.listAll().stream()
            .filter(o -> withinRange(o.getCreatedAt(), from, to))
            .toList();

        long totalOrders = orders.size();
        long completedOrders = orders.stream().filter(o -> o.getOrderStatus() == OrderStatus.DELIVERED).count();
        long cancelledOrders = orders.stream()
            .filter(o -> o.getOrderStatus() == OrderStatus.CANCELLED || o.getOrderStatus() == OrderStatus.REJECTED)
            .count();

        BigDecimal grossSales = orders.stream()
            .filter(o -> o.getPaymentStatus().isSettled())
            .map(OrderEntity::getTotalAmount)
            .reduce(BigDecimal.ZERO, BigDecimal::add)
            .setScale(2, RoundingMode.HALF_UP);

        BigDecimal platformDeliveryFees = orders.stream()
            .filter(o -> o.getPaymentStatus().isSettled())
            .map(OrderEntity::getDeliveryFeeAmount)
            .reduce(BigDecimal.ZERO, BigDecimal::add)
            .setScale(2, RoundingMode.HALF_UP);

        BigDecimal totalRefunds = refundRequestRepository.listAllRecent().stream()
            .filter(r -> r.getStatus() == RefundStatus.COMPLETED && withinRange(r.getCreatedAt(), from, to))
            .map(r -> BigDecimal.valueOf(r.getAmountPaise()).divide(BigDecimal.valueOf(100), 2, RoundingMode.HALF_UP))
            .reduce(BigDecimal.ZERO, BigDecimal::add)
            .setScale(2, RoundingMode.HALF_UP);

        long openTickets = supportTicketRepository.listAllRecent().stream()
            .filter(t -> t.getStatus() == SupportTicketStatus.OPEN || t.getStatus() == SupportTicketStatus.IN_PROGRESS)
            .count();

        return new AdminOverviewResponse(
            totalCustomers,
            activeRestaurants,
            pendingRestaurants,
            activePartners,
            pendingPartners,
            totalOrders,
            completedOrders,
            cancelledOrders,
            grossSales,
            totalRefunds,
            platformDeliveryFees,
            openTickets
        );
    }

    public List<AdminDeliveryPartnerView> listDeliveryPartners(UserStatus statusFilter) {
        List<UserAccountEntity> partners = userRoleRepository.listAll().stream()
            .filter(ur -> RoleConstants.DELIVERY_PARTNER.equals(ur.getRole().getCode()))
            .map(UserRoleEntity::getUser)
            .distinct()
            .filter(u -> statusFilter == null || u.getStatus() == statusFilter)
            .sorted(Comparator.comparing(UserAccountEntity::getCreatedAt).reversed())
            .toList();

        return partners.stream().map(partner -> {
            UserProfileEntity profile = userProfileRepository.findByUserId(partner.getId()).orElse(null);
            DeliveryAvailabilityStatus avail = availabilityRepository.findByUserId(partner.getId())
                .map(a -> a.getAvailabilityStatus())
                .orElse(DeliveryAvailabilityStatus.OFFLINE);

            List<DeliveryAssignmentEntity> assignments = assignmentRepository.find(
                "deliveryPartner.id = ?1",
                partner.getId()
            ).list();
            long completed = assignments.stream()
                .filter(a -> a.getStatus() == DeliveryAssignmentStatus.DELIVERED)
                .count();
            long cancelled = assignments.stream()
                .filter(a -> a.getStatus() == DeliveryAssignmentStatus.CANCELLED
                    || a.getStatus() == DeliveryAssignmentStatus.FAILED)
                .count();

            BigDecimal earnings = earningRepository.findByPartnerOrdered(partner.getId()).stream()
                .map(DeliveryEarningEntity::getPayoutAmount)
                .reduce(BigDecimal.ZERO, BigDecimal::add)
                .setScale(2, RoundingMode.HALF_UP);

            return new AdminDeliveryPartnerView(
                partner.getId(),
                profile == null ? partner.getEmail() : profile.getFullName(),
                partner.getEmail(),
                partner.getPhone(),
                partner.getStatus(),
                profile == null ? null : profile.getVehicleType(),
                profile == null ? null : profile.getVehicleNumber(),
                profile == null ? null : profile.getDrivingLicenseNumber(),
                avail,
                completed,
                cancelled,
                earnings,
                partner.getCreatedAt()
            );
        }).toList();
    }

    public PagedAdminOrdersResponse listOrders(
        OrderStatus status,
        String search,
        LocalDate fromDate,
        LocalDate toDate,
        int page,
        int size
    ) {
        Instant from = fromDate == null ? null : fromDate.atStartOfDay().toInstant(ZoneOffset.UTC);
        Instant to = toDate == null ? null : toDate.plusDays(1).atStartOfDay().toInstant(ZoneOffset.UTC);
        String q = search == null ? "" : search.trim().toLowerCase(Locale.ROOT);

        List<OrderEntity> filtered = orderRepository.find("ORDER BY createdAt DESC").<OrderEntity>list().stream()
            .filter(o -> status == null || o.getOrderStatus() == status)
            .filter(o -> withinRange(o.getCreatedAt(), from, to))
            .filter(o -> q.isBlank()
                || o.getOrderNumber().toLowerCase(Locale.ROOT).contains(q)
                || o.getUser().getEmail().toLowerCase(Locale.ROOT).contains(q)
                || o.getRestaurantNameSnapshot().toLowerCase(Locale.ROOT).contains(q))
            .toList();

        int safePage = Math.max(page, 0);
        int safeSize = Math.min(Math.max(size, 1), 100);
        int fromIdx = Math.min(safePage * safeSize, filtered.size());
        int toIdx = Math.min(fromIdx + safeSize, filtered.size());
        List<AdminOrderSummaryView> items = filtered.subList(fromIdx, toIdx).stream()
            .map(this::toOrderSummary)
            .toList();

        int totalPages = filtered.isEmpty() ? 0 : (int) Math.ceil((double) filtered.size() / safeSize);
        return new PagedAdminOrdersResponse(items, safePage, safeSize, filtered.size(), totalPages);
    }

    public AdminOrderDetailView getOrderDetail(Long orderId) {
        OrderEntity order = orderRepository.findByIdOptional(orderId)
            .orElseThrow(() -> new ApiException(
                Response.Status.NOT_FOUND,
                ErrorCode.RESOURCE_NOT_FOUND,
                "Order not found"
            ));

        List<AdminOrderItemView> items = orderItemRepository.findByOrderId(order.getId()).stream()
            .map(i -> new AdminOrderItemView(
                i.getFoodNameSnapshot(),
                i.getQuantity(),
                i.getUnitFinalPrice(),
                i.getLineTotal()
            ))
            .toList();

        List<AdminOrderTimelineEntry> timeline = orderStatusHistoryRepository.findByOrderIdOrdered(order.getId()).stream()
            .map(h -> new AdminOrderTimelineEntry(
                h.getFromStatus(),
                h.getToStatus(),
                h.getActorRole(),
                h.getNotes(),
                h.getCreatedAt()
            ))
            .toList();

        return new AdminOrderDetailView(
            toOrderSummary(order),
            order.getDeliveryAddressLine(),
            order.getDeliveryPhone(),
            order.getItemSubtotalAmount(),
            order.getCouponDiscountAmount(),
            order.getDeliveryFeeAmount(),
            order.getPackagingFeeAmount(),
            order.getTaxAmount(),
            order.getCouponCode(),
            items,
            timeline
        );
    }

    public List<AdminPaymentView> listPayments(PaymentStatus statusFilter) {
        return paymentRepository.find("ORDER BY createdAt DESC").<PaymentEntity>list().stream()
            .filter(p -> statusFilter == null || p.getStatus() == statusFilter)
            .map(p -> new AdminPaymentView(
                p.getId(),
                p.getPaymentReference(),
                p.getOrder().getId(),
                p.getOrder().getOrderNumber(),
                p.getUser().getEmail(),
                p.getGateway(),
                p.getRazorpayOrderId(),
                p.getRazorpayPaymentId(),
                p.isSignatureVerified(),
                p.getAmountPaise(),
                BigDecimal.valueOf(p.getAmountPaise()).divide(BigDecimal.valueOf(100), 2, RoundingMode.HALF_UP),
                p.getCurrency(),
                p.getStatus(),
                p.getFailureReason(),
                p.getVerifiedAt(),
                p.getCreatedAt()
            ))
            .toList();
    }

    public List<AdminRefundView> listRefunds() {
        return refundRequestRepository.listAllRecent().stream()
            .map(this::toRefundView)
            .toList();
    }

    @Transactional
    public AdminRefundView createRefundRequest(UserAccountEntity actor, CreateRefundRequest req, String ip) {
        OrderEntity order = orderRepository.findByIdOptional(req.orderId())
            .orElseThrow(() -> new ApiException(
                Response.Status.NOT_FOUND,
                ErrorCode.RESOURCE_NOT_FOUND,
                "Order not found"
            ));
        PaymentEntity payment = paymentRepository.findByOrderId(order.getId())
            .orElseThrow(() -> new ApiException(
                Response.Status.CONFLICT,
                ErrorCode.CONFLICT,
                "No payment record exists for this order"
            ));
        if (payment.getStatus() != PaymentStatus.CAPTURED) {
            throw new ApiException(
                Response.Status.CONFLICT,
                ErrorCode.CONFLICT,
                "Refunds can only be requested for CAPTURED payments"
            );
        }
        if (refundRequestRepository.existsActiveOrCompletedForPayment(payment.getId())) {
            throw new ApiException(
                Response.Status.CONFLICT,
                ErrorCode.CONFLICT,
                "An active or completed refund already exists for this payment"
            );
        }
        long amountPaise = req.amountPaise() == null ? payment.getAmountPaise() : req.amountPaise();
        if (amountPaise <= 0 || amountPaise > payment.getAmountPaise()) {
            throw new ApiException(
                Response.Status.BAD_REQUEST,
                ErrorCode.VALIDATION_ERROR,
                "Refund amount must be between 1 paise and the captured payment amount"
            );
        }

        RefundRequestEntity entity = new RefundRequestEntity();
        entity.setOrder(order);
        entity.setPayment(payment);
        entity.setRequestedByUser(actor);
        entity.setAmountPaise(amountPaise);
        entity.setStatus(RefundStatus.REQUESTED);
        entity.setReason(req.reason().trim());
        refundRequestRepository.persist(entity);
        refundRequestRepository.getEntityManager().flush();

        auditService.record(
            actor,
            "ADMIN",
            "REFUND_REQUEST_CREATED",
            "REFUND_REQUEST",
            String.valueOf(entity.getId()),
            ip,
            "{\"orderNumber\":\"" + order.getOrderNumber() + "\",\"amountPaise\":" + amountPaise + "}"
        );
        return toRefundView(entity);
    }

    @Transactional
    public AdminRefundView decideRefund(UserAccountEntity admin, Long refundId, RefundDecisionRequest req, String ip) {
        RefundRequestEntity refund = refundRequestRepository.findByIdForUpdate(refundId)
            .orElseThrow(() -> new ApiException(
                Response.Status.NOT_FOUND,
                ErrorCode.RESOURCE_NOT_FOUND,
                "Refund request not found"
            ));
        if (refund.getStatus() == RefundStatus.COMPLETED || refund.getStatus() == RefundStatus.REJECTED) {
            throw new ApiException(
                Response.Status.CONFLICT,
                ErrorCode.CONFLICT,
                "Refund request is already in terminal status " + refund.getStatus()
            );
        }

        Instant now = Instant.now();
        refund.setReviewedByAdmin(admin);
        refund.setReviewedAt(now);
        refund.setAdminNotes(req.adminNotes() == null ? null : req.adminNotes().trim());

        if (!Boolean.TRUE.equals(req.approve())) {
            refund.setStatus(RefundStatus.REJECTED);
        } else if (req.gatewayRefundId() != null && !req.gatewayRefundId().isBlank()) {
            refund.setGatewayRefundId(req.gatewayRefundId().trim());
            refund.setStatus(RefundStatus.COMPLETED);
            refund.setCompletedAt(now);
        } else {
            // Never claim a refund is COMPLETED until gateway confirmation ID is provided
            refund.setStatus(RefundStatus.APPROVED_PENDING_GATEWAY);
        }

        auditService.record(
            admin,
            "ADMIN",
            "REFUND_DECISION_" + refund.getStatus().name(),
            "REFUND_REQUEST",
            String.valueOf(refund.getId()),
            ip,
            "{\"orderNumber\":\"" + refund.getOrder().getOrderNumber() + "\"}"
        );
        return toRefundView(refund);
    }

    public List<AdminCouponView> listCoupons() {
        return couponRepository.find("ORDER BY id DESC").<CouponEntity>list().stream()
            .map(this::toCouponView)
            .toList();
    }

    @Transactional
    public AdminCouponView createCoupon(UserAccountEntity admin, AdminCouponRequest req, String ip) {
        String normalizedCode = req.code().trim().toUpperCase(Locale.ROOT);
        if (couponRepository.findByCodeIgnoreCase(normalizedCode).isPresent()) {
            throw new ApiException(
                Response.Status.CONFLICT,
                ErrorCode.CONFLICT,
                "Coupon code '" + normalizedCode + "' already exists"
            );
        }
        validateCouponRequest(req);

        CouponEntity coupon = new CouponEntity();
        applyCouponFields(coupon, req, normalizedCode);
        couponRepository.persist(coupon);
        couponRepository.getEntityManager().flush();

        auditService.record(admin, "ADMIN", "COUPON_CREATED", "COUPON", normalizedCode, ip, null);
        return toCouponView(coupon);
    }

    @Transactional
    public AdminCouponView updateCoupon(UserAccountEntity admin, Long couponId, AdminCouponRequest req, String ip) {
        CouponEntity coupon = couponRepository.findByIdOptional(couponId)
            .orElseThrow(() -> new ApiException(
                Response.Status.NOT_FOUND,
                ErrorCode.RESOURCE_NOT_FOUND,
                "Coupon not found"
            ));
        String normalizedCode = req.code().trim().toUpperCase(Locale.ROOT);
        couponRepository.findByCodeIgnoreCase(normalizedCode)
            .filter(existing -> !existing.getId().equals(couponId))
            .ifPresent(existing -> {
                throw new ApiException(
                    Response.Status.CONFLICT,
                    ErrorCode.CONFLICT,
                    "Coupon code '" + normalizedCode + "' already exists"
                );
            });
        validateCouponRequest(req);
        applyCouponFields(coupon, req, normalizedCode);

        auditService.record(admin, "ADMIN", "COUPON_UPDATED", "COUPON", normalizedCode, ip, null);
        return toCouponView(coupon);
    }

    @Transactional
    public AdminCouponView updateCouponStatus(UserAccountEntity admin, Long couponId, boolean active, String ip) {
        CouponEntity coupon = couponRepository.findByIdOptional(couponId)
            .orElseThrow(() -> new ApiException(
                Response.Status.NOT_FOUND,
                ErrorCode.RESOURCE_NOT_FOUND,
                "Coupon not found"
            ));
        coupon.setActive(active);
        auditService.record(
            admin,
            "ADMIN",
            active ? "COUPON_ENABLED" : "COUPON_DISABLED",
            "COUPON",
            coupon.getCode(),
            ip,
            null
        );
        return toCouponView(coupon);
    }

    public List<AdminSupportTicketView> listSupportTickets(SupportTicketStatus status) {
        return supportTicketRepository.listAllRecent().stream()
            .filter(t -> status == null || t.getStatus() == status)
            .map(this::toSupportTicketView)
            .toList();
    }

    @Transactional
    public AdminSupportTicketView createSupportTicket(UserAccountEntity admin, CreateSupportTicketRequest req, String ip) {
        UserAccountEntity user = userAccountRepository.findByIdOptional(req.userId())
            .orElseThrow(() -> new ApiException(
                Response.Status.NOT_FOUND,
                ErrorCode.RESOURCE_NOT_FOUND,
                "User not found"
            ));
        OrderEntity order = req.orderId() == null ? null : orderRepository.findByIdOptional(req.orderId())
            .orElseThrow(() -> new ApiException(
                Response.Status.NOT_FOUND,
                ErrorCode.RESOURCE_NOT_FOUND,
                "Order not found"
            ));

        SupportTicketEntity ticket = new SupportTicketEntity();
        ticket.setTicketNumber("SUP-" + UUID.randomUUID().toString().substring(0, 8).toUpperCase(Locale.ROOT));
        ticket.setUser(user);
        ticket.setOrder(order);
        ticket.setSubject(req.subject().trim());
        ticket.setDescription(req.description().trim());
        ticket.setCategory(req.category() == null || req.category().isBlank() ? "GENERAL" : req.category().trim().toUpperCase(Locale.ROOT));
        ticket.setPriority(req.priority() == null || req.priority().isBlank() ? "MEDIUM" : req.priority().trim().toUpperCase(Locale.ROOT));
        ticket.setStatus(SupportTicketStatus.OPEN);
        supportTicketRepository.persist(ticket);
        supportTicketRepository.getEntityManager().flush();

        auditService.record(admin, "ADMIN", "SUPPORT_TICKET_CREATED", "SUPPORT_TICKET", ticket.getTicketNumber(), ip, null);
        return toSupportTicketView(ticket);
    }

    @Transactional
    public AdminSupportTicketView updateSupportTicket(
        UserAccountEntity admin,
        Long ticketId,
        UpdateSupportTicketRequest req,
        String ip
    ) {
        SupportTicketEntity ticket = supportTicketRepository.findByIdOptional(ticketId)
            .orElseThrow(() -> new ApiException(
                Response.Status.NOT_FOUND,
                ErrorCode.RESOURCE_NOT_FOUND,
                "Support ticket not found"
            ));
        ticket.setStatus(req.status());
        if (req.assignedAdminId() != null) {
            UserAccountEntity assignee = userAccountRepository.findByIdOptional(req.assignedAdminId())
                .orElseThrow(() -> new ApiException(
                    Response.Status.NOT_FOUND,
                    ErrorCode.RESOURCE_NOT_FOUND,
                    "Assigned admin not found"
                ));
            ticket.setAssignedAdmin(assignee);
        } else if (ticket.getAssignedAdmin() == null) {
            ticket.setAssignedAdmin(admin);
        }
        if (req.adminNotes() != null) {
            ticket.setAdminNotes(req.adminNotes().trim());
        }
        if (req.resolutionNotes() != null) {
            ticket.setResolutionNotes(req.resolutionNotes().trim());
        }
        if (req.status() == SupportTicketStatus.RESOLVED || req.status() == SupportTicketStatus.CLOSED) {
            if (ticket.getResolvedAt() == null) {
                ticket.setResolvedAt(Instant.now());
            }
        }

        auditService.record(
            admin,
            "ADMIN",
            "SUPPORT_TICKET_UPDATED_" + req.status().name(),
            "SUPPORT_TICKET",
            ticket.getTicketNumber(),
            ip,
            null
        );
        return toSupportTicketView(ticket);
    }

    public AdminAnalyticsResponse getAnalytics(LocalDate fromDate, LocalDate toDate) {
        Instant from = fromDate == null ? null : fromDate.atStartOfDay().toInstant(ZoneOffset.UTC);
        Instant to = toDate == null ? null : toDate.plusDays(1).atStartOfDay().toInstant(ZoneOffset.UTC);

        List<OrderEntity> orders = orderRepository.listAll().stream()
            .filter(o -> withinRange(o.getCreatedAt(), from, to))
            .toList();

        long totalOrders = orders.size();
        long completedOrders = orders.stream().filter(o -> o.getOrderStatus() == OrderStatus.DELIVERED).count();
        long cancelledOrders = orders.stream()
            .filter(o -> o.getOrderStatus() == OrderStatus.CANCELLED || o.getOrderStatus() == OrderStatus.REJECTED)
            .count();
        long activeCustomers = orders.stream().map(o -> o.getUser().getId()).distinct().count();
        BigDecimal grossSales = orders.stream()
            .filter(o -> o.getPaymentStatus().isSettled())
            .map(OrderEntity::getTotalAmount)
            .reduce(BigDecimal.ZERO, BigDecimal::add)
            .setScale(2, RoundingMode.HALF_UP);

        long refundCount = refundRequestRepository.listAllRecent().stream()
            .filter(r -> withinRange(r.getCreatedAt(), from, to))
            .count();

        Map<String, List<OrderEntity>> byDate = new LinkedHashMap<>();
        orders.stream()
            .sorted(Comparator.comparing(OrderEntity::getCreatedAt))
            .forEach(o -> {
                String day = o.getCreatedAt().atOffset(ZoneOffset.UTC).toLocalDate().toString();
                byDate.computeIfAbsent(day, k -> new java.util.ArrayList<>()).add(o);
            });

        List<DailyTrendPoint> dailyTrends = byDate.entrySet().stream()
            .map(e -> new DailyTrendPoint(
                e.getKey(),
                e.getValue().size(),
                e.getValue().stream()
                    .filter(o -> o.getPaymentStatus().isSettled())
                    .map(OrderEntity::getTotalAmount)
                    .reduce(BigDecimal.ZERO, BigDecimal::add)
                    .setScale(2, RoundingMode.HALF_UP),
                e.getValue().stream()
                    .filter(o -> o.getOrderStatus() == OrderStatus.CANCELLED || o.getOrderStatus() == OrderStatus.REJECTED)
                    .count()
            ))
            .toList();

        Map<Long, List<OrderEntity>> byRest = new LinkedHashMap<>();
        for (OrderEntity o : orders) {
            byRest.computeIfAbsent(o.getRestaurant().getId(), k -> new java.util.ArrayList<>()).add(o);
        }
        List<RestaurantPerformancePoint> restPerf = byRest.entrySet().stream()
            .map(e -> {
                List<OrderEntity> list = e.getValue();
                BigDecimal sales = list.stream()
                    .filter(o -> o.getPaymentStatus().isSettled())
                    .map(OrderEntity::getTotalAmount)
                    .reduce(BigDecimal.ZERO, BigDecimal::add)
                    .setScale(2, RoundingMode.HALF_UP);
                return new RestaurantPerformancePoint(
                    e.getKey(),
                    list.get(0).getRestaurantNameSnapshot(),
                    list.size(),
                    sales
                );
            })
            .sorted(Comparator.comparing(RestaurantPerformancePoint::grossSales).reversed())
            .toList();

        List<DeliveryPerformancePoint> deliveryPerf = listDeliveryPartners(null).stream()
            .filter(p -> p.completedDeliveriesCount() > 0 || p.cancelledDeliveriesCount() > 0)
            .map(p -> new DeliveryPerformancePoint(
                p.userId(),
                p.fullName(),
                p.completedDeliveriesCount(),
                p.cancelledDeliveriesCount(),
                p.totalEarnings()
            ))
            .toList();

        return new AdminAnalyticsResponse(
            totalOrders,
            completedOrders,
            cancelledOrders,
            refundCount,
            activeCustomers,
            grossSales,
            dailyTrends,
            restPerf,
            deliveryPerf
        );
    }

    private void validateCouponRequest(AdminCouponRequest req) {
        if (!req.expiresAt().isAfter(req.startsAt())) {
            throw new ApiException(
                Response.Status.BAD_REQUEST,
                ErrorCode.VALIDATION_ERROR,
                "Coupon expiry timestamp must be after start timestamp"
            );
        }
        if (req.discountType() == DiscountType.PERCENTAGE
            && req.discountValue().compareTo(new BigDecimal("100.00")) > 0) {
            throw new ApiException(
                Response.Status.BAD_REQUEST,
                ErrorCode.VALIDATION_ERROR,
                "Percentage discount cannot exceed 100%"
            );
        }
    }

    private void applyCouponFields(CouponEntity coupon, AdminCouponRequest req, String normalizedCode) {
        coupon.setCode(normalizedCode);
        coupon.setDescription(req.description().trim());
        coupon.setDiscountType(req.discountType());
        coupon.setDiscountValue(req.discountValue());
        coupon.setMinOrderAmount(req.minOrderAmount());
        coupon.setMaxDiscountAmount(req.maxDiscountAmount());
        coupon.setStartsAt(req.startsAt());
        coupon.setExpiresAt(req.expiresAt());
        coupon.setActive(req.active() == null || req.active());
        coupon.setUsageLimit(req.usageLimit());
        coupon.setPerCustomerLimit(req.perCustomerLimit() == null ? 1 : req.perCustomerLimit());
        if (req.restaurantId() != null) {
            RestaurantEntity rest = restaurantRepository.findByIdOptional(req.restaurantId())
                .orElseThrow(() -> new ApiException(
                    Response.Status.NOT_FOUND,
                    ErrorCode.RESOURCE_NOT_FOUND,
                    "Restaurant not found for coupon restriction"
                ));
            coupon.setRestaurant(rest);
        } else {
            coupon.setRestaurant(null);
        }
        coupon.setCategoryName(req.categoryName() == null || req.categoryName().isBlank()
            ? null
            : req.categoryName().trim());
    }

    private AdminOrderSummaryView toOrderSummary(OrderEntity o) {
        UserProfileEntity custProfile = userProfileRepository.findByUserId(o.getUser().getId()).orElse(null);
        DeliveryAssignmentEntity assign = assignmentRepository.find("order.id = ?1 ORDER BY id DESC", o.getId())
            .firstResultOptional()
            .orElse(null);
        UserAccountEntity partner = assign == null ? null : assign.getDeliveryPartner();
        UserProfileEntity partnerProfile = partner == null ? null
            : userProfileRepository.findByUserId(partner.getId()).orElse(null);
        RefundRequestEntity latestRefund = refundRequestRepository.find("order.id = ?1 ORDER BY id DESC", o.getId())
            .firstResultOptional()
            .orElse(null);

        return new AdminOrderSummaryView(
            o.getId(),
            o.getOrderNumber(),
            o.getOrderStatus(),
            o.getPaymentStatus(),
            latestRefund == null ? null : latestRefund.getStatus(),
            o.getUser().getId(),
            custProfile == null ? o.getDeliveryRecipientName() : custProfile.getFullName(),
            o.getUser().getEmail(),
            o.getRestaurant().getId(),
            o.getRestaurantNameSnapshot(),
            partner == null ? null : partner.getId(),
            partnerProfile == null ? (partner == null ? null : partner.getEmail()) : partnerProfile.getFullName(),
            assign == null ? null : assign.getStatus(),
            o.getTotalAmount(),
            o.getRejectionReason(),
            o.getCreatedAt()
        );
    }

    private AdminRefundView toRefundView(RefundRequestEntity r) {
        return new AdminRefundView(
            r.getId(),
            r.getOrder().getId(),
            r.getOrder().getOrderNumber(),
            r.getPayment().getId(),
            r.getPayment().getPaymentReference(),
            r.getRequestedByUser().getEmail(),
            r.getReviewedByAdmin() == null ? null : r.getReviewedByAdmin().getEmail(),
            r.getAmountPaise(),
            BigDecimal.valueOf(r.getAmountPaise()).divide(BigDecimal.valueOf(100), 2, RoundingMode.HALF_UP),
            r.getStatus(),
            r.getReason(),
            r.getAdminNotes(),
            r.getGatewayRefundId(),
            r.getReviewedAt(),
            r.getCompletedAt(),
            r.getCreatedAt()
        );
    }

    private AdminCouponView toCouponView(CouponEntity c) {
        return new AdminCouponView(
            c.getId(),
            c.getCode(),
            c.getDescription(),
            c.getDiscountType(),
            c.getDiscountValue(),
            c.getMinOrderAmount(),
            c.getMaxDiscountAmount(),
            c.getStartsAt(),
            c.getExpiresAt(),
            c.isActive(),
            c.getUsageLimit(),
            c.getPerCustomerLimit(),
            c.getUsedCount(),
            c.getRestaurant() == null ? null : c.getRestaurant().getId(),
            c.getRestaurant() == null ? null : c.getRestaurant().getName(),
            c.getCategoryName()
        );
    }

    private AdminSupportTicketView toSupportTicketView(SupportTicketEntity t) {
        return new AdminSupportTicketView(
            t.getId(),
            t.getTicketNumber(),
            t.getUser().getId(),
            t.getUser().getEmail(),
            t.getOrder() == null ? null : t.getOrder().getId(),
            t.getOrder() == null ? null : t.getOrder().getOrderNumber(),
            t.getSubject(),
            t.getDescription(),
            t.getCategory(),
            t.getPriority(),
            t.getStatus(),
            t.getAssignedAdmin() == null ? null : t.getAssignedAdmin().getId(),
            t.getAssignedAdmin() == null ? null : t.getAssignedAdmin().getEmail(),
            t.getAdminNotes(),
            t.getResolutionNotes(),
            t.getResolvedAt(),
            t.getCreatedAt()
        );
    }

    private static boolean withinRange(Instant ts, Instant from, Instant to) {
        if (ts == null) return false;
        if (from != null && ts.isBefore(from)) return false;
        if (to != null && !ts.isBefore(to)) return false;
        return true;
    }
}
