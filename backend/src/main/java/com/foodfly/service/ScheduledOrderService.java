package com.foodfly.service;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.foodfly.dto.Phase9Dtos.CreateScheduledOrderRequest;
import com.foodfly.dto.Phase9Dtos.ScheduledOrderItemRequest;
import com.foodfly.dto.Phase9Dtos.ScheduledOrderView;
import com.foodfly.entity.AddressEntity;
import com.foodfly.entity.FoodItemEntity;
import com.foodfly.entity.OrderEntity;
import com.foodfly.entity.OrderItemEntity;
import com.foodfly.entity.OrderStatus;
import com.foodfly.entity.PaymentStatus;
import com.foodfly.entity.RestaurantApprovalStatus;
import com.foodfly.entity.RestaurantEntity;
import com.foodfly.entity.ScheduledOrderEntity;
import com.foodfly.entity.ScheduledOrderStatus;
import com.foodfly.entity.UserAccountEntity;
import com.foodfly.exception.ApiException;
import com.foodfly.exception.ErrorCode;
import com.foodfly.repository.AddressRepository;
import com.foodfly.repository.FoodItemRepository;
import com.foodfly.repository.OrderItemRepository;
import com.foodfly.repository.OrderRepository;
import com.foodfly.repository.RestaurantRepository;
import com.foodfly.repository.ScheduledOrderRepository;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;
import jakarta.transaction.Transactional;
import jakarta.ws.rs.core.Response;
import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalTime;
import java.time.ZoneId;
import java.time.ZonedDateTime;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.UUID;

@ApplicationScoped
public class ScheduledOrderService {

    private static final ZoneId CHENNAI_ZONE = ZoneId.of("Asia/Kolkata");
    private static final long MIN_LEAD_MINUTES = 15L;
    private static final long MAX_ADVANCE_DAYS = 7L;

    @Inject
    ScheduledOrderRepository scheduledOrderRepository;

    @Inject
    RestaurantRepository restaurantRepository;

    @Inject
    AddressRepository addressRepository;

    @Inject
    FoodItemRepository foodItemRepository;

    @Inject
    OrderRepository orderRepository;

    @Inject
    OrderItemRepository orderItemRepository;

    @Inject
    NotificationService notificationService;

    @Inject
    ObjectMapper objectMapper;

    @Transactional
    public ScheduledOrderView scheduleOrder(UserAccountEntity customer, CreateScheduledOrderRequest req) {
        Instant now = Instant.now();
        if (req.scheduledFor().isBefore(now.plus(MIN_LEAD_MINUTES, ChronoUnit.MINUTES))) {
            throw new ApiException(
                Response.Status.BAD_REQUEST,
                ErrorCode.VALIDATION_ERROR,
                "Scheduled time must be at least 15 minutes in the future"
            );
        }
        if (req.scheduledFor().isAfter(now.plus(MAX_ADVANCE_DAYS, ChronoUnit.DAYS))) {
            throw new ApiException(
                Response.Status.BAD_REQUEST,
                ErrorCode.VALIDATION_ERROR,
                "Orders can only be scheduled up to 7 days in advance"
            );
        }

        RestaurantEntity rest = restaurantRepository.findByIdOptional(req.restaurantId())
            .orElseThrow(() -> new ApiException(
                Response.Status.NOT_FOUND,
                ErrorCode.RESOURCE_NOT_FOUND,
                "Restaurant not found"
            ));
        if (!rest.isActive() || rest.getApprovalStatus() != RestaurantApprovalStatus.APPROVED) {
            throw new ApiException(
                Response.Status.CONFLICT,
                ErrorCode.CONFLICT,
                "Restaurant is not active for scheduled orders"
            );
        }

        validateOperatingHours(rest, req.scheduledFor());

        AddressEntity address = addressRepository.findByIdOptional(req.addressId())
            .orElseThrow(() -> new ApiException(
                Response.Status.NOT_FOUND,
                ErrorCode.RESOURCE_NOT_FOUND,
                "Delivery address not found"
            ));
        if (!address.getUser().getId().equals(customer.getId())) {
            throw new ApiException(
                Response.Status.FORBIDDEN,
                ErrorCode.FORBIDDEN,
                "You can only schedule orders to your own saved address"
            );
        }

        for (ScheduledOrderItemRequest itemReq : req.items()) {
            if (itemReq.quantity() == null || itemReq.quantity() <= 0) {
                throw new ApiException(
                    Response.Status.BAD_REQUEST,
                    ErrorCode.VALIDATION_ERROR,
                    "Item quantity must be positive"
                );
            }
            FoodItemEntity food = foodItemRepository.findByIdOptional(itemReq.foodItemId())
                .orElseThrow(() -> new ApiException(
                    Response.Status.NOT_FOUND,
                    ErrorCode.RESOURCE_NOT_FOUND,
                    "Food item not found: " + itemReq.foodItemId()
                ));
            if (!food.getRestaurant().getId().equals(rest.getId()) || !food.isAvailable()) {
                throw new ApiException(
                    Response.Status.CONFLICT,
                    ErrorCode.CONFLICT,
                    "Food item is unavailable or belongs to another restaurant"
                );
            }
        }

        String itemsJson;
        try {
            itemsJson = objectMapper.writeValueAsString(req.items());
        } catch (Exception e) {
            throw new ApiException(Response.Status.BAD_REQUEST, ErrorCode.VALIDATION_ERROR, "Invalid items payload");
        }

        ScheduledOrderEntity entity = new ScheduledOrderEntity();
        entity.setCustomer(customer);
        entity.setRestaurant(rest);
        entity.setAddress(address);
        entity.setScheduledFor(req.scheduledFor());
        entity.setStatus(ScheduledOrderStatus.SCHEDULED);
        entity.setItemsJson(itemsJson);
        entity.setCouponCode(req.couponCode());
        entity.setCustomerInstructions(req.customerInstructions());
        scheduledOrderRepository.persist(entity);
        scheduledOrderRepository.getEntityManager().flush();

        notificationService.createAndPush(
            customer,
            "SCHEDULED_ORDER_CREATED",
            "Order Scheduled",
            "Your order from " + rest.getName() + " is scheduled for " + req.scheduledFor(),
            "SCHEDULED_ORDER",
            String.valueOf(entity.getId()),
            "SCHED_CREATED_" + entity.getId()
        );

        return toView(entity);
    }

    public List<ScheduledOrderView> listForCustomer(UserAccountEntity customer) {
        return scheduledOrderRepository.findForCustomer(customer.getId()).stream()
            .map(this::toView)
            .toList();
    }

    @Transactional
    public ScheduledOrderView cancelScheduledOrder(UserAccountEntity customer, Long scheduledId) {
        ScheduledOrderEntity entity = scheduledOrderRepository.findByIdForUpdate(scheduledId)
            .orElseThrow(() -> new ApiException(
                Response.Status.NOT_FOUND,
                ErrorCode.RESOURCE_NOT_FOUND,
                "Scheduled order not found"
            ));
        if (!entity.getCustomer().getId().equals(customer.getId())) {
            throw new ApiException(
                Response.Status.FORBIDDEN,
                ErrorCode.FORBIDDEN,
                "You cannot cancel another customer's scheduled order"
            );
        }
        if (entity.getStatus() != ScheduledOrderStatus.SCHEDULED) {
            throw new ApiException(
                Response.Status.CONFLICT,
                ErrorCode.CONFLICT,
                "Scheduled order cannot be cancelled in status " + entity.getStatus()
            );
        }
        entity.setStatus(ScheduledOrderStatus.CANCELLED);
        entity.setProcessedAt(Instant.now());
        return toView(entity);
    }

    @Transactional
    public int processDueScheduledOrders() {
        List<Long> dueIds = scheduledOrderRepository.findDueIds(Instant.now());
        int count = 0;
        for (Long id : dueIds) {
            if (processSingle(id)) {
                count++;
            }
        }
        return count;
    }

    @Transactional
    public boolean processSingle(Long scheduledId) {
        ScheduledOrderEntity sched = scheduledOrderRepository.findByIdForUpdate(scheduledId).orElse(null);
        if (sched == null || sched.getStatus() != ScheduledOrderStatus.SCHEDULED) {
            return false;
        }
        sched.setStatus(ScheduledOrderStatus.PROCESSING);

        RestaurantEntity rest = sched.getRestaurant();
        if (!rest.isActive() || !rest.isOpen() || rest.getApprovalStatus() != RestaurantApprovalStatus.APPROVED) {
            sched.setStatus(ScheduledOrderStatus.FAILED);
            sched.setFailureReason("Restaurant was closed or inactive at scheduled execution time");
            sched.setProcessedAt(Instant.now());
            notificationService.createAndPush(
                sched.getCustomer(),
                "SCHEDULED_ORDER_FAILED",
                "Scheduled Order Could Not Be Placed",
                rest.getName() + " is currently closed.",
                "SCHEDULED_ORDER",
                String.valueOf(sched.getId()),
                "SCHED_FAILED_" + sched.getId()
            );
            return true;
        }

        try {
            List<ScheduledOrderItemRequest> items = objectMapper.readValue(
                sched.getItemsJson(),
                new TypeReference<List<ScheduledOrderItemRequest>>() {}
            );
            BigDecimal subtotal = BigDecimal.ZERO;
            OrderEntity order = new OrderEntity();
            order.setOrderNumber("FF-SCH-" + UUID.randomUUID().toString().substring(0, 8).toUpperCase());
            order.setUser(sched.getCustomer());
            order.setRestaurant(rest);
            order.setRestaurantNameSnapshot(rest.getName());
            order.setRestaurantLocalitySnapshot(rest.getLocality());
            order.setDeliveryRecipientName(sched.getAddress().getRecipientName());
            order.setDeliveryPhone(sched.getAddress().getPhoneNumber());
            order.setDeliveryAddressLine(
                sched.getAddress().getBuildingDetails() + ", " + sched.getAddress().getStreet() + ", "
                    + sched.getAddress().getArea() + ", " + sched.getAddress().getCity()
            );
            order.setDeliveryAddressSnapshot("{}");
            order.setCustomerInstructions(sched.getCustomerInstructions());
            order.setCouponCode(sched.getCouponCode());
            order.setOrderStatus(OrderStatus.PAYMENT_PENDING);
            order.setPaymentStatus(PaymentStatus.CREATED);
            order.setIdempotencyKey("sched-" + sched.getId());
            order.setTaxBreakdownJson("[]");

            for (ScheduledOrderItemRequest itemReq : items) {
                FoodItemEntity food = foodItemRepository.findByIdOptional(itemReq.foodItemId()).orElseThrow();
                BigDecimal unitPrice = food.getEffectivePrice();
                subtotal = subtotal.add(unitPrice.multiply(BigDecimal.valueOf(itemReq.quantity())));
            }
            order.setItemSubtotalAmount(subtotal);
            order.setTotalAmount(subtotal);
            orderRepository.persist(order);
            orderRepository.getEntityManager().flush();

            for (ScheduledOrderItemRequest itemReq : items) {
                FoodItemEntity food = foodItemRepository.findByIdOptional(itemReq.foodItemId()).orElseThrow();
                BigDecimal unitPrice = food.getEffectivePrice();
                OrderItemEntity oi = new OrderItemEntity();
                oi.setOrder(order);
                oi.setFoodItem(food);
                oi.setFoodNameSnapshot(food.getName());
                oi.setDietaryTypeSnapshot(food.getDietaryType());
                oi.setUnitBasePrice(food.getPrice());
                oi.setUnitCustomizationPrice(BigDecimal.ZERO);
                oi.setUnitFinalPrice(unitPrice);
                oi.setQuantity(itemReq.quantity());
                oi.setLineTotal(unitPrice.multiply(BigDecimal.valueOf(itemReq.quantity())));
                orderItemRepository.persist(oi);
            }

            sched.setExecutedOrder(order);
            sched.setStatus(ScheduledOrderStatus.EXECUTED);
            sched.setProcessedAt(Instant.now());

            notificationService.createAndPush(
                sched.getCustomer(),
                "SCHEDULED_ORDER_READY_FOR_PAYMENT",
                "Scheduled Order Ready",
                "Order " + order.getOrderNumber() + " from " + rest.getName() + " is ready for payment.",
                "ORDER",
                String.valueOf(order.getId()),
                "SCHED_EXEC_" + sched.getId()
            );
            return true;
        } catch (Exception e) {
            sched.setStatus(ScheduledOrderStatus.FAILED);
            sched.setFailureReason("Failed to materialize scheduled order: " + e.getMessage());
            sched.setProcessedAt(Instant.now());
            return true;
        }
    }

    private static void validateOperatingHours(RestaurantEntity rest, Instant scheduledFor) {
        ZonedDateTime local = scheduledFor.atZone(CHENNAI_ZONE);
        LocalTime targetTime = local.toLocalTime();
        LocalTime open = rest.getOpeningTime();
        LocalTime close = rest.getClosingTime();
        if (open != null && close != null) {
            boolean within = !close.isBefore(open)
                ? (!targetTime.isBefore(open) && !targetTime.isAfter(close))
                : (!targetTime.isBefore(open) || !targetTime.isAfter(close));
            if (!within) {
                throw new ApiException(
                    Response.Status.CONFLICT,
                    ErrorCode.CONFLICT,
                    "Selected time (" + targetTime + " IST) is outside restaurant operating hours (" + open + " - " + close + ")"
                );
            }
        }
    }

    private ScheduledOrderView toView(ScheduledOrderEntity s) {
        return new ScheduledOrderView(
            s.getId(),
            s.getRestaurant().getId(),
            s.getRestaurant().getName(),
            s.getAddress().getId(),
            s.getAddress().getBuildingDetails() + ", " + s.getAddress().getStreet() + ", " + s.getAddress().getArea(),
            s.getScheduledFor(),
            s.getStatus(),
            s.getCouponCode(),
            s.getCustomerInstructions(),
            s.getExecutedOrder() == null ? null : s.getExecutedOrder().getId(),
            s.getFailureReason(),
            s.getProcessedAt(),
            s.getCreatedAt()
        );
    }
}
