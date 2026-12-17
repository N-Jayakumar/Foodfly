package com.foodfly;

import static io.restassured.RestAssured.given;
import static org.hamcrest.Matchers.equalTo;
import static org.hamcrest.Matchers.greaterThanOrEqualTo;
import static org.hamcrest.Matchers.hasItem;
import static org.hamcrest.Matchers.notNullValue;

import com.foodfly.entity.DietaryType;
import com.foodfly.entity.FoodCategoryEntity;
import com.foodfly.entity.FoodItemEntity;
import com.foodfly.entity.OrderEntity;
import com.foodfly.entity.OrderItemEntity;
import com.foodfly.entity.OrderStatus;
import com.foodfly.entity.PaymentEntity;
import com.foodfly.entity.PaymentStatus;
import com.foodfly.entity.RestaurantApprovalStatus;
import com.foodfly.entity.RestaurantEntity;
import com.foodfly.entity.RoleEntity;
import com.foodfly.entity.ServiceZoneEntity;
import com.foodfly.entity.UserAccountEntity;
import com.foodfly.entity.UserProfileEntity;
import com.foodfly.entity.UserRoleEntity;
import com.foodfly.entity.UserStatus;
import com.foodfly.repository.OrderItemRepository;
import com.foodfly.repository.OrderRepository;
import com.foodfly.repository.PaymentRepository;
import com.foodfly.repository.RoleRepository;
import com.foodfly.repository.UserAccountRepository;
import com.foodfly.repository.UserProfileRepository;
import com.foodfly.repository.UserRoleRepository;
import com.foodfly.security.RoleConstants;
import io.quarkus.elytron.security.common.BcryptUtil;
import io.quarkus.narayana.jta.QuarkusTransaction;
import io.quarkus.test.junit.QuarkusTest;
import io.restassured.http.ContentType;
import jakarta.inject.Inject;
import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalTime;
import java.time.temporal.ChronoUnit;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.Test;

@QuarkusTest
class Phase8AdminPortalTest {

    @Inject
    UserAccountRepository userAccountRepository;

    @Inject
    UserProfileRepository userProfileRepository;

    @Inject
    UserRoleRepository userRoleRepository;

    @Inject
    RoleRepository roleRepository;

    @Inject
    OrderRepository orderRepository;

    @Inject
    OrderItemRepository orderItemRepository;

    @Inject
    PaymentRepository paymentRepository;

    private String uniqueSuffix() {
        return UUID.randomUUID().toString().substring(0, 8);
    }

    private record UserSeed(long id, String email, String token) {}

    private UserSeed seedUser(String roleCode, UserStatus status) {
        String sfx = uniqueSuffix();
        String email = "p8-" + roleCode.toLowerCase() + "-" + sfx + "@foodfly.test";
        String phone = "91" + String.format("%08d", Math.abs(email.hashCode()) % 100_000_000);
        final long[] idHolder = new long[1];

        QuarkusTransaction.requiringNew().run(() -> {
            RoleEntity role = roleRepository.findByCode(roleCode).orElseThrow();
            UserAccountEntity user = new UserAccountEntity();
            user.setUuid(UUID.randomUUID().toString());
            user.setEmail(email);
            user.setPhone(phone);
            user.setPasswordHash(BcryptUtil.bcryptHash("Password@123"));
            user.setStatus(status);
            userAccountRepository.persist(user);

            UserProfileEntity profile = new UserProfileEntity();
            profile.setUser(user);
            profile.setFullName("P8 " + roleCode + " " + sfx);
            if (RoleConstants.DELIVERY_PARTNER.equals(roleCode)) {
                profile.setVehicleType("Scooter");
                profile.setVehicleNumber("TN09P8" + sfx.substring(0, 4).toUpperCase());
                profile.setDrivingLicenseNumber("TN09DL" + sfx.toUpperCase());
            }
            userProfileRepository.persist(profile);

            UserRoleEntity ur = new UserRoleEntity();
            ur.setUser(user);
            ur.setRole(role);
            ur.setAssignedAt(Instant.now());
            userRoleRepository.persist(ur);

            userAccountRepository.getEntityManager().flush();
            idHolder[0] = user.getId();
        });

        String token = given()
            .contentType(ContentType.JSON)
            .body(Map.of("email", email, "password", "Password@123"))
            .when()
            .post("/api/v1/auth/login")
            .then()
            .statusCode(200)
            .extract()
            .path("data.accessToken");

        return new UserSeed(idHolder[0], email, token);
    }

    private record OrderPaymentSeed(long orderId, String orderNumber, long paymentId) {}

    private OrderPaymentSeed seedOrderWithPayment(
        long customerId,
        long ownerId,
        PaymentStatus paymentStatus,
        OrderStatus orderStatus
    ) {
        String sfx = uniqueSuffix();
        final long[] ids = new long[2];
        final String[] orderNum = new String[1];

        QuarkusTransaction.requiringNew().run(() -> {
            UserAccountEntity customer = userAccountRepository.findById(customerId);
            UserAccountEntity owner = userAccountRepository.findById(ownerId);
            ServiceZoneEntity zone = userAccountRepository.getEntityManager()
                .createQuery("SELECT s FROM ServiceZoneEntity s", ServiceZoneEntity.class)
                .setMaxResults(1)
                .getSingleResult();

            RestaurantEntity rest = new RestaurantEntity();
            rest.setOwner(owner);
            rest.setServiceZone(zone);
            rest.setSlug("p8-rest-" + sfx);
            rest.setName("P8 Kitchen " + sfx);
            rest.setDescription("Phase 8 test kitchen");
            rest.setCuisineCategories("South Indian");
            rest.setAddressLine("20 Anna Salai");
            rest.setLocality("Teynampet");
            rest.setCity("Chennai");
            rest.setState("Tamil Nadu");
            rest.setPostalCode("600018");
            rest.setLatitude(new BigDecimal("13.0418000"));
            rest.setLongitude(new BigDecimal("80.2512000"));
            rest.setContactPhone("9876500088");
            rest.setContactEmail(owner.getEmail());
            rest.setOpeningTime(LocalTime.of(9, 0));
            rest.setClosingTime(LocalTime.of(23, 0));
            rest.setApprovalStatus(RestaurantApprovalStatus.APPROVED);
            rest.setOpen(true);
            rest.setActive(true);
            rest.setMinimumOrderAmount(new BigDecimal("100.00"));
            rest.setEstimatedPrepMinutes(20);
            userAccountRepository.getEntityManager().persist(rest);
            userAccountRepository.getEntityManager().flush();

            FoodCategoryEntity cat = new FoodCategoryEntity();
            cat.setRestaurant(rest);
            cat.setName("Meals");
            cat.setDisplayOrder(1);
            cat.setActive(true);
            userAccountRepository.getEntityManager().persist(cat);
            userAccountRepository.getEntityManager().flush();

            FoodItemEntity food = new FoodItemEntity();
            food.setRestaurant(rest);
            food.setCategory(cat);
            food.setName("P8 Mini Tiffin " + sfx);
            food.setDescription("South Indian tiffin");
            food.setDietaryType(DietaryType.VEG);
            food.setPrice(new BigDecimal("200.00"));
            food.setPrepTimeMinutes(15);
            food.setAvailable(true);
            userAccountRepository.getEntityManager().persist(food);
            userAccountRepository.getEntityManager().flush();

            String number = "FFP8-" + sfx.toUpperCase();
            OrderEntity order = new OrderEntity();
            order.setOrderNumber(number);
            order.setUser(customer);
            order.setRestaurant(rest);
            order.setRestaurantNameSnapshot(rest.getName());
            order.setRestaurantLocalitySnapshot(rest.getLocality());
            order.setDeliveryRecipientName("Ananya");
            order.setDeliveryPhone("9840099112");
            order.setDeliveryAddressLine("12 Luz Church Rd, Mylapore, Chennai");
            order.setDeliveryAddressSnapshot("{}");
            order.setItemSubtotalAmount(new BigDecimal("200.00"));
            order.setItemDiscountAmount(BigDecimal.ZERO);
            order.setCouponDiscountAmount(BigDecimal.ZERO);
            order.setDeliveryFeeAmount(new BigDecimal("25.00"));
            order.setPackagingFeeAmount(BigDecimal.ZERO);
            order.setTaxAmount(new BigDecimal("10.00"));
            order.setTaxBreakdownJson("[]");
            order.setTotalAmount(new BigDecimal("235.00"));
            order.setOrderStatus(orderStatus);
            order.setPaymentStatus(paymentStatus);
            order.setIdempotencyKey("idem-p8-" + sfx);
            orderRepository.persist(order);
            userAccountRepository.getEntityManager().flush();

            OrderItemEntity oi = new OrderItemEntity();
            oi.setOrder(order);
            oi.setFoodItem(food);
            oi.setFoodNameSnapshot(food.getName());
            oi.setDietaryTypeSnapshot(DietaryType.VEG);
            oi.setUnitBasePrice(new BigDecimal("200.00"));
            oi.setUnitCustomizationPrice(BigDecimal.ZERO);
            oi.setUnitFinalPrice(new BigDecimal("200.00"));
            oi.setQuantity(1);
            oi.setLineTotal(new BigDecimal("200.00"));
            orderItemRepository.persist(oi);

            PaymentEntity pay = new PaymentEntity();
            pay.setPaymentReference("PAY-P8-" + sfx.toUpperCase());
            pay.setOrder(order);
            pay.setUser(customer);
            pay.setRazorpayOrderId("order_p8_" + sfx);
            if (paymentStatus == PaymentStatus.CAPTURED) {
                pay.setRazorpayPaymentId("pay_p8_" + sfx);
                pay.setSignatureVerified(true);
                pay.setVerifiedAt(Instant.now());
            }
            pay.setAmountPaise(23500L);
            pay.setStatus(paymentStatus);
            pay.setIdempotencyKey("pay-idem-p8-" + sfx);
            paymentRepository.persist(pay);
            userAccountRepository.getEntityManager().flush();

            ids[0] = order.getId();
            ids[1] = pay.getId();
            orderNum[0] = number;
        });

        return new OrderPaymentSeed(ids[0], orderNum[0], ids[1]);
    }

    @Test
    void nonAdminRolesAndUnauthenticatedAreBlockedFromPhase8AdminApis() {
        UserSeed customer = seedUser(RoleConstants.CUSTOMER, UserStatus.ACTIVE);
        UserSeed owner = seedUser(RoleConstants.RESTAURANT_OWNER, UserStatus.ACTIVE);
        UserSeed partner = seedUser(RoleConstants.DELIVERY_PARTNER, UserStatus.ACTIVE);

        given().when().get("/api/v1/admin/overview").then().statusCode(401);

        for (String token : new String[] { customer.token(), owner.token(), partner.token() }) {
            given().header("Authorization", "Bearer " + token).when().get("/api/v1/admin/overview").then().statusCode(403);
            given().header("Authorization", "Bearer " + token).when().get("/api/v1/admin/orders").then().statusCode(403);
            given().header("Authorization", "Bearer " + token).when().get("/api/v1/admin/payments").then().statusCode(403);
            given().header("Authorization", "Bearer " + token).when().get("/api/v1/admin/refunds").then().statusCode(403);
            given().header("Authorization", "Bearer " + token).when().get("/api/v1/admin/coupons").then().statusCode(403);
            given().header("Authorization", "Bearer " + token).when().get("/api/v1/admin/support-tickets").then().statusCode(403);
            given().header("Authorization", "Bearer " + token).when().get("/api/v1/admin/analytics").then().statusCode(403);
            given().header("Authorization", "Bearer " + token).when().get("/api/v1/admin/delivery-partners").then().statusCode(403);
        }
    }

    @Test
    void adminOverviewOrdersPaymentsRefundsCouponsSupportAndAnalyticsWork() {
        UserSeed admin = seedUser(RoleConstants.ADMIN, UserStatus.ACTIVE);
        UserSeed customer = seedUser(RoleConstants.CUSTOMER, UserStatus.ACTIVE);
        UserSeed owner = seedUser(RoleConstants.RESTAURANT_OWNER, UserStatus.ACTIVE);
        UserSeed partner = seedUser(RoleConstants.DELIVERY_PARTNER, UserStatus.ACTIVE);

        OrderPaymentSeed captured = seedOrderWithPayment(
            customer.id(),
            owner.id(),
            PaymentStatus.CAPTURED,
            OrderStatus.DELIVERED
        );
        OrderPaymentSeed unpaid = seedOrderWithPayment(
            customer.id(),
            owner.id(),
            PaymentStatus.FAILED,
            OrderStatus.CANCELLED
        );

        // Overview & Analytics
        given()
            .header("Authorization", "Bearer " + admin.token())
            .when()
            .get("/api/v1/admin/overview")
            .then()
            .statusCode(200)
            .body("data.totalCustomers", greaterThanOrEqualTo(1))
            .body("data.activeRestaurants", greaterThanOrEqualTo(2))
            .body("data.activeDeliveryPartners", greaterThanOrEqualTo(1))
            .body("data.totalOrders", greaterThanOrEqualTo(2));

        given()
            .header("Authorization", "Bearer " + admin.token())
            .when()
            .get("/api/v1/admin/analytics")
            .then()
            .statusCode(200)
            .body("data.totalOrdersInRange", greaterThanOrEqualTo(2))
            .body("data.restaurantPerformance", notNullValue());

        // Delivery partners list
        given()
            .header("Authorization", "Bearer " + admin.token())
            .when()
            .get("/api/v1/admin/delivery-partners")
            .then()
            .statusCode(200)
            .body("data.email", hasItem(partner.email()));

        // Orders search & detail
        given()
            .header("Authorization", "Bearer " + admin.token())
            .queryParam("search", captured.orderNumber())
            .when()
            .get("/api/v1/admin/orders")
            .then()
            .statusCode(200)
            .body("data.items[0].orderNumber", equalTo(captured.orderNumber()));

        given()
            .header("Authorization", "Bearer " + admin.token())
            .when()
            .get("/api/v1/admin/orders/" + captured.orderId())
            .then()
            .statusCode(200)
            .body("data.summary.orderNumber", equalTo(captured.orderNumber()))
            .body("data.items[0].quantity", equalTo(1));

        // Payments & Refund workflow
        given()
            .header("Authorization", "Bearer " + admin.token())
            .when()
            .get("/api/v1/admin/payments")
            .then()
            .statusCode(200)
            .body("data.orderNumber", hasItem(captured.orderNumber()));

        // Refund blocked for non-CAPTURED payment
        given()
            .header("Authorization", "Bearer " + admin.token())
            .contentType(ContentType.JSON)
            .body(Map.of("orderId", unpaid.orderId(), "reason", "Should fail"))
            .when()
            .post("/api/v1/admin/refunds")
            .then()
            .statusCode(409);

        // Refund created for CAPTURED payment
        Number refundId = given()
            .header("Authorization", "Bearer " + admin.token())
            .contentType(ContentType.JSON)
            .body(Map.of("orderId", captured.orderId(), "reason", "Customer requested refund"))
            .when()
            .post("/api/v1/admin/refunds")
            .then()
            .statusCode(201)
            .body("data.status", equalTo("REQUESTED"))
            .extract()
            .path("data.id");

        // Duplicate refund blocked
        given()
            .header("Authorization", "Bearer " + admin.token())
            .contentType(ContentType.JSON)
            .body(Map.of("orderId", captured.orderId(), "reason", "Duplicate refund"))
            .when()
            .post("/api/v1/admin/refunds")
            .then()
            .statusCode(409);

        // Approve without gateway confirmation -> APPROVED_PENDING_GATEWAY (never COMPLETED)
        given()
            .header("Authorization", "Bearer " + admin.token())
            .contentType(ContentType.JSON)
            .body(Map.of("approve", true, "adminNotes", "Queued for Razorpay"))
            .when()
            .patch("/api/v1/admin/refunds/" + refundId + "/decision")
            .then()
            .statusCode(200)
            .body("data.status", equalTo("APPROVED_PENDING_GATEWAY"));

        // Coupon CRUD & validation
        String couponCode = "P8SAVE" + uniqueSuffix().toUpperCase();
        Instant now = Instant.now();
        Number couponId = given()
            .header("Authorization", "Bearer " + admin.token())
            .contentType(ContentType.JSON)
            .body(Map.ofEntries(
                Map.entry("code", couponCode),
                Map.entry("description", "Phase 8 Admin Coupon"),
                Map.entry("discountType", "PERCENTAGE"),
                Map.entry("discountValue", 15),
                Map.entry("minOrderAmount", 150),
                Map.entry("maxDiscountAmount", 75),
                Map.entry("startsAt", now.minus(1, ChronoUnit.HOURS).toString()),
                Map.entry("expiresAt", now.plus(7, ChronoUnit.DAYS).toString()),
                Map.entry("usageLimit", 50),
                Map.entry("perCustomerLimit", 2),
                Map.entry("categoryName", "Meals")
            ))
            .when()
            .post("/api/v1/admin/coupons")
            .then()
            .statusCode(201)
            .body("data.code", equalTo(couponCode))
            .extract()
            .path("data.id");

        // Duplicate coupon code rejected
        given()
            .header("Authorization", "Bearer " + admin.token())
            .contentType(ContentType.JSON)
            .body(Map.ofEntries(
                Map.entry("code", couponCode),
                Map.entry("description", "Duplicate"),
                Map.entry("discountType", "FIXED"),
                Map.entry("discountValue", 50),
                Map.entry("minOrderAmount", 100),
                Map.entry("startsAt", now.minus(1, ChronoUnit.HOURS).toString()),
                Map.entry("expiresAt", now.plus(7, ChronoUnit.DAYS).toString())
            ))
            .when()
            .post("/api/v1/admin/coupons")
            .then()
            .log().ifValidationFails()
            .statusCode(409);

        // Disable coupon
        given()
            .header("Authorization", "Bearer " + admin.token())
            .contentType(ContentType.JSON)
            .body(Map.of("active", false))
            .when()
            .patch("/api/v1/admin/coupons/" + couponId + "/status")
            .then()
            .statusCode(200)
            .body("data.active", equalTo(false));

        // Support ticket creation, resolution, and audit logs
        Number ticketId = given()
            .header("Authorization", "Bearer " + admin.token())
            .contentType(ContentType.JSON)
            .body(Map.of(
                "userId", customer.id(),
                "orderId", captured.orderId(),
                "subject", "Missing cutlery",
                "description", "Customer reported missing cutlery",
                "category", "ORDER_ISSUE",
                "priority", "HIGH"
            ))
            .when()
            .post("/api/v1/admin/support-tickets")
            .then()
            .statusCode(201)
            .body("data.status", equalTo("OPEN"))
            .extract()
            .path("data.id");

        given()
            .header("Authorization", "Bearer " + admin.token())
            .contentType(ContentType.JSON)
            .body(Map.of(
                "status", "RESOLVED",
                "adminNotes", "Reviewed with restaurant",
                "resolutionNotes", "Issued apology note"
            ))
            .when()
            .patch("/api/v1/admin/support-tickets/" + ticketId)
            .then()
            .statusCode(200)
            .body("data.status", equalTo("RESOLVED"))
            .body("data.resolvedAt", notNullValue());

        given()
            .header("Authorization", "Bearer " + admin.token())
            .when()
            .get("/api/v1/admin/audit-logs")
            .then()
            .statusCode(200)
            .body("data.action", hasItem("COUPON_CREATED"));
    }
}
