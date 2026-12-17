package com.foodfly;

import static io.restassured.RestAssured.given;
import static org.hamcrest.Matchers.equalTo;
import static org.hamcrest.Matchers.hasItem;
import static org.hamcrest.Matchers.notNullValue;

import com.foodfly.entity.DietaryType;
import com.foodfly.entity.FoodCategoryEntity;
import com.foodfly.entity.FoodItemEntity;
import com.foodfly.entity.OrderEntity;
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
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.Test;

@QuarkusTest
class Phase10AcceptanceTest {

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
    PaymentRepository paymentRepository;

    private String uniqueSuffix() {
        return UUID.randomUUID().toString().substring(0, 8);
    }

    private record UserSeed(long id, String email, String token) {}

    private UserSeed seedUser(String roleCode) {
        String sfx = uniqueSuffix();
        String email = "p10-" + roleCode.toLowerCase() + "-" + sfx + "@foodfly.test";
        String phone = "98" + String.format("%08d", Math.abs(email.hashCode()) % 100_000_000);
        final long[] idHolder = new long[1];

        QuarkusTransaction.requiringNew().run(() -> {
            RoleEntity role = roleRepository.findByCode(roleCode).orElseThrow();
            UserAccountEntity user = new UserAccountEntity();
            user.setUuid(UUID.randomUUID().toString());
            user.setEmail(email);
            user.setPhone(phone);
            user.setPasswordHash(BcryptUtil.bcryptHash("Password@123"));
            user.setStatus(UserStatus.ACTIVE);
            userAccountRepository.persist(user);

            UserProfileEntity profile = new UserProfileEntity();
            profile.setUser(user);
            profile.setFullName("P10 " + roleCode + " " + sfx);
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

    private record OrderSeed(long orderId, long restaurantId) {}

    private OrderSeed seedOrder(long customerId, long ownerId, OrderStatus status, PaymentStatus paymentStatus) {
        String sfx = uniqueSuffix();
        final long[] ids = new long[2];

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
            rest.setSlug("p10-rest-" + sfx);
            rest.setName("P10 Kitchen " + sfx);
            rest.setDescription("Phase 10 test kitchen");
            rest.setCuisineCategories("South Indian");
            rest.setAddressLine("1 Marina Beach Rd");
            rest.setLocality("Mylapore");
            rest.setCity("Chennai");
            rest.setState("Tamil Nadu");
            rest.setPostalCode("600004");
            rest.setLatitude(new BigDecimal("13.0338000"));
            rest.setLongitude(new BigDecimal("80.2687000"));
            rest.setContactPhone("9876500110");
            rest.setContactEmail(owner.getEmail());
            rest.setOpeningTime(LocalTime.of(8, 0));
            rest.setClosingTime(LocalTime.of(23, 0));
            rest.setApprovalStatus(RestaurantApprovalStatus.APPROVED);
            rest.setOpen(true);
            rest.setActive(true);
            rest.setMinimumOrderAmount(new BigDecimal("50.00"));
            rest.setEstimatedPrepMinutes(15);
            userAccountRepository.getEntityManager().persist(rest);
            userAccountRepository.getEntityManager().flush();

            FoodCategoryEntity cat = new FoodCategoryEntity();
            cat.setRestaurant(rest);
            cat.setName("Specials");
            cat.setDisplayOrder(1);
            cat.setActive(true);
            userAccountRepository.getEntityManager().persist(cat);
            userAccountRepository.getEntityManager().flush();

            FoodItemEntity food = new FoodItemEntity();
            food.setRestaurant(rest);
            food.setCategory(cat);
            food.setName("P10 Pongal " + sfx);
            food.setDescription("Hot pongal");
            food.setDietaryType(DietaryType.VEG);
            food.setPrice(new BigDecimal("140.00"));
            food.setPrepTimeMinutes(10);
            food.setAvailable(true);
            userAccountRepository.getEntityManager().persist(food);
            userAccountRepository.getEntityManager().flush();

            OrderEntity order = new OrderEntity();
            order.setOrderNumber("FFP10-" + sfx.toUpperCase());
            order.setUser(customer);
            order.setRestaurant(rest);
            order.setRestaurantNameSnapshot(rest.getName());
            order.setRestaurantLocalitySnapshot(rest.getLocality());
            order.setDeliveryRecipientName("Divya");
            order.setDeliveryPhone("9840011220");
            order.setDeliveryAddressLine("5 Santhome High Rd, Chennai");
            order.setDeliveryAddressSnapshot("{}");
            order.setItemSubtotalAmount(new BigDecimal("140.00"));
            order.setTotalAmount(new BigDecimal("140.00"));
            order.setOrderStatus(status);
            order.setPaymentStatus(paymentStatus);
            order.setIdempotencyKey("idem-p10-" + sfx);
            order.setTaxBreakdownJson("[]");
            orderRepository.persist(order);
            userAccountRepository.getEntityManager().flush();

            PaymentEntity pay = new PaymentEntity();
            pay.setPaymentReference("PAY-P10-" + sfx.toUpperCase());
            pay.setOrder(order);
            pay.setUser(customer);
            pay.setRazorpayOrderId("order_p10_" + sfx);
            if (paymentStatus == PaymentStatus.CAPTURED) {
                pay.setRazorpayPaymentId("pay_p10_" + sfx);
                pay.setSignatureVerified(true);
                pay.setVerifiedAt(Instant.now());
            }
            pay.setAmountPaise(14000L);
            pay.setStatus(paymentStatus);
            pay.setIdempotencyKey("pay-idem-p10-" + sfx);
            paymentRepository.persist(pay);
            userAccountRepository.getEntityManager().flush();

            ids[0] = order.getId();
            ids[1] = rest.getId();
        });

        return new OrderSeed(ids[0], ids[1]);
    }

    @Test
    void customerOrderReviewsAndSupportRefundVisibilityWorkSecurely() {
        UserSeed custA = seedUser(RoleConstants.CUSTOMER);
        UserSeed custB = seedUser(RoleConstants.CUSTOMER);
        UserSeed owner = seedUser(RoleConstants.RESTAURANT_OWNER);

        OrderSeed pendingOrder = seedOrder(custA.id(), owner.id(), OrderStatus.PREPARING, PaymentStatus.CAPTURED);
        OrderSeed deliveredOrder = seedOrder(custA.id(), owner.id(), OrderStatus.DELIVERED, PaymentStatus.CAPTURED);

        // Cannot review non-delivered order -> 409
        given()
            .header("Authorization", "Bearer " + custA.token())
            .contentType(ContentType.JSON)
            .body(Map.of("rating", 5, "comment", "Too early"))
            .when()
            .post("/api/v1/customer/orders/" + pendingOrder.orderId() + "/review")
            .then()
            .statusCode(409);

        // Cross-customer review -> 403
        given()
            .header("Authorization", "Bearer " + custB.token())
            .contentType(ContentType.JSON)
            .body(Map.of("rating", 1, "comment", "Not my order"))
            .when()
            .post("/api/v1/customer/orders/" + deliveredOrder.orderId() + "/review")
            .then()
            .statusCode(403);

        // Valid review -> 201
        given()
            .header("Authorization", "Bearer " + custA.token())
            .contentType(ContentType.JSON)
            .body(Map.of("rating", 5, "comment", "Excellent Chennai pongal!"))
            .when()
            .post("/api/v1/customer/orders/" + deliveredOrder.orderId() + "/review")
            .then()
            .statusCode(201)
            .body("data.rating", equalTo(5));

        // Duplicate review -> 409
        given()
            .header("Authorization", "Bearer " + custA.token())
            .contentType(ContentType.JSON)
            .body(Map.of("rating", 4, "comment", "Duplicate"))
            .when()
            .post("/api/v1/customer/orders/" + deliveredOrder.orderId() + "/review")
            .then()
            .statusCode(409);

        // Public restaurant reviews listing
        given()
            .when()
            .get("/api/v1/restaurants/" + deliveredOrder.restaurantId() + "/reviews")
            .then()
            .statusCode(200)
            .body("data.comment", hasItem("Excellent Chennai pongal!"));

        // Customer support ticket create & list
        given()
            .header("Authorization", "Bearer " + custA.token())
            .contentType(ContentType.JSON)
            .body(Map.of(
                "orderId", deliveredOrder.orderId(),
                "subject", "Need invoice copy",
                "description", "Please share GST invoice",
                "category", "BILLING",
                "priority", "LOW"
            ))
            .when()
            .post("/api/v1/customer/support-tickets")
            .then()
            .statusCode(201)
            .body("data.ticketNumber", notNullValue());

        given()
            .header("Authorization", "Bearer " + custA.token())
            .when()
            .get("/api/v1/customer/support-tickets")
            .then()
            .statusCode(200)
            .body("data.subject", hasItem("Need invoice copy"));

        // Cross-customer support ticket isolation: Customer B must not see Customer A's ticket
        given()
            .header("Authorization", "Bearer " + custB.token())
            .when()
            .get("/api/v1/customer/support-tickets")
            .then()
            .statusCode(200)
            .body("data.subject", org.hamcrest.Matchers.not(hasItem("Need invoice copy")));

        // Customer refund request on own CAPTURED order -> 201; cross-customer -> 403
        given()
            .header("Authorization", "Bearer " + custB.token())
            .contentType(ContentType.JSON)
            .body(Map.of("orderId", deliveredOrder.orderId(), "reason", "Forged refund"))
            .when()
            .post("/api/v1/customer/refunds")
            .then()
            .statusCode(403);

        given()
            .header("Authorization", "Bearer " + custA.token())
            .contentType(ContentType.JSON)
            .body(Map.of("orderId", deliveredOrder.orderId(), "reason", "Spilled packaging"))
            .when()
            .post("/api/v1/customer/refunds")
            .then()
            .statusCode(201)
            .body("data.status", equalTo("REQUESTED"));

        given()
            .header("Authorization", "Bearer " + custA.token())
            .when()
            .get("/api/v1/customer/refunds")
            .then()
            .statusCode(200)
            .body("data.reason", hasItem("Spilled packaging"));
    }
}
