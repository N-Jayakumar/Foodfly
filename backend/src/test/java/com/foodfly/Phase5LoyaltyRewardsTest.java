package com.foodfly;

import static io.restassured.RestAssured.given;
import static org.hamcrest.Matchers.equalTo;
import static org.hamcrest.Matchers.greaterThan;
import static org.hamcrest.Matchers.greaterThanOrEqualTo;
import static org.junit.jupiter.api.Assertions.assertEquals;

import com.foodfly.entity.LoyaltyAccountEntity;
import com.foodfly.entity.LoyaltyTransactionEntity;
import com.foodfly.entity.OrderEntity;
import com.foodfly.entity.OrderStatus;
import com.foodfly.entity.PaymentStatus;
import com.foodfly.entity.RoleEntity;
import com.foodfly.entity.UserAccountEntity;
import com.foodfly.entity.UserRoleEntity;
import com.foodfly.entity.UserStatus;
import com.foodfly.repository.OrderRepository;
import com.foodfly.repository.RoleRepository;
import com.foodfly.repository.UserAccountRepository;
import com.foodfly.repository.UserRoleRepository;
import com.foodfly.service.LoyaltyService;
import io.quarkus.elytron.security.common.BcryptUtil;
import io.quarkus.narayana.jta.QuarkusTransaction;
import io.quarkus.test.junit.QuarkusTest;
import io.restassured.http.ContentType;
import jakarta.inject.Inject;
import jakarta.persistence.EntityManager;
import java.math.BigDecimal;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.Test;

@QuarkusTest
class Phase5LoyaltyRewardsTest {

    @Inject
    UserAccountRepository userAccountRepository;

    @Inject
    RoleRepository roleRepository;

    @Inject
    UserRoleRepository userRoleRepository;

    @Inject
    OrderRepository orderRepository;

    @Inject
    LoyaltyService loyaltyService;

    @Inject
    EntityManager em;

    private String loginToken(String email, String password) {
        return given()
            .contentType(ContentType.JSON)
            .body(Map.of("email", email, "password", password))
        .when()
            .post("/api/v1/auth/login")
        .then()
            .statusCode(200)
            .extract()
            .path("data.accessToken");
    }

    private String registerCustomer(String prefix, String emailOut[]) {
        String email = prefix + "." + UUID.randomUUID().toString().substring(0, 8) + "@foodfly.test";
        emailOut[0] = email;
        given()
            .contentType(ContentType.JSON)
            .body(Map.of(
                "fullName", "Loyalty Tester",
                "email", email,
                "phone", "98" + String.format("%08d", Math.abs(email.hashCode()) % 100000000),
                "password", "TestPass@123!"
            ))
        .when()
            .post("/api/v1/auth/register/customer")
        .then()
            .statusCode(201);
        return loginToken(email, "TestPass@123!");
    }

    private Long createAddress(String token) {
        Number id = given()
            .header("Authorization", "Bearer " + token)
            .contentType(ContentType.JSON)
            .body(Map.of(
                "recipientName", "Loyalty Tester",
                "phoneNumber", "9876543210",
                "buildingDetails", "Flat 12B",
                "street", "Besant Ave",
                "area", "Adyar",
                "city", "Chennai",
                "state", "Tamil Nadu",
                "postalCode", "600020",
                "addressType", "HOME",
                "defaultAddress", true
            ))
        .when()
            .post("/api/v1/customer/addresses")
        .then()
            .statusCode(201)
            .extract()
            .path("data.id");
        return id.longValue();
    }

    private Map<String, Object> findFirstOrderableFood() {
        var resp = given()
            .queryParam("availableOnly", true)
            .queryParam("size", 50)
        .when()
            .get("/api/v1/discovery/foods")
        .then()
            .statusCode(200)
            .extract()
            .jsonPath();
        Long foodId = resp.getLong("data.find { it.orderable == true && (!it.trackInventory || it.availableStock >= 4) }.id");
        List<Long> optionIds = resp.getList(
            "data.find { it.id == " + foodId + " }.customizationGroups.findAll { it.required }.collect { it.options[0].id }",
            Long.class
        );
        return Map.of("foodId", foodId, "optionIds", optionIds == null ? List.of() : optionIds);
    }

    private String createAndLoginAdmin() {
        String email = "p5.admin." + UUID.randomUUID().toString().substring(0, 8) + "@foodfly.test";
        QuarkusTransaction.requiringNew().run(() -> {
            UserAccountEntity admin = new UserAccountEntity();
            admin.setUuid(UUID.randomUUID().toString());
            admin.setEmail(email);
            admin.setPhone("+9199" + String.format("%08d", Math.abs(email.hashCode()) % 100000000));
            admin.setPasswordHash(BcryptUtil.bcryptHash("AdminPass@123!"));
            admin.setStatus(UserStatus.ACTIVE);
            userAccountRepository.persist(admin);
            RoleEntity role = roleRepository.find("code", "ADMIN").firstResult();
            UserRoleEntity ur = new UserRoleEntity();
            ur.setUser(admin);
            ur.setRole(role);
            userRoleRepository.persist(ur);
        });
        return loginToken(email, "AdminPass@123!");
    }

    @Test
    void earnIdempotencyRedemptionRestoreExpiryAndAuthorizationWorkEndToEnd() {
        String[] emailHolder = new String[1];
        String token = registerCustomer("p5.loyalty", emailHolder);
        String adminToken = createAndLoginAdmin();
        Long addrId = createAddress(token);
        Map<String, Object> food = findFirstOrderableFood();

        // Non-admin blocked from admin rewards endpoints
        given()
            .header("Authorization", "Bearer " + token)
        .when()
            .get("/api/v1/admin/rewards/accounts")
        .then()
            .statusCode(403);

        // Customer starts with 0 points, BRONZE tier
        given()
            .header("Authorization", "Bearer " + token)
        .when()
            .get("/api/v1/customer/rewards")
        .then()
            .statusCode(200)
            .body("data.pointsBalance", equalTo(0))
            .body("data.tier", equalTo("BRONZE"))
            .body("data.nextTier", equalTo("SILVER"));

        // Place COD order -> status CONFIRMED, payment PENDING -> earns 0 points
        given()
            .header("Authorization", "Bearer " + token)
            .contentType(ContentType.JSON)
            .body(Map.of("foodItemId", food.get("foodId"), "quantity", 2, "selectedOptionIds", food.get("optionIds")))
        .when()
            .post("/api/v1/customer/cart/items")
        .then()
            .statusCode(200);

        Number orderIdNum = given()
            .header("Authorization", "Bearer " + token)
            .contentType(ContentType.JSON)
            .body(Map.of("addressId", addrId, "idempotencyKey", "p5-loy-" + UUID.randomUUID()))
        .when()
            .post("/api/v1/customer/orders/cod")
        .then()
            .statusCode(201)
            .extract()
            .path("data.id");
        Long orderId = orderIdNum.longValue();

        // Before delivery & settlement: calling awardPointsForDeliveredOrder awards 0
        QuarkusTransaction.requiringNew().run(() -> {
            OrderEntity o = orderRepository.findById(orderId);
            loyaltyService.awardPointsForDeliveredOrder(o);
        });
        given()
            .header("Authorization", "Bearer " + token)
        .when()
            .get("/api/v1/customer/rewards")
        .then()
            .statusCode(200)
            .body("data.pointsBalance", equalTo(0));

        // After DELIVERED + PAID (verified COD collection): awards points once, duplicate call is idempotent
        QuarkusTransaction.requiringNew().run(() -> {
            OrderEntity o = orderRepository.findById(orderId);
            o.setOrderStatus(OrderStatus.DELIVERED);
            o.setPaymentStatus(PaymentStatus.PAID);
            orderRepository.persist(o);
            loyaltyService.awardPointsForDeliveredOrder(o);
            loyaltyService.awardPointsForDeliveredOrder(o);
        });

        Integer earnedBalance = given()
            .header("Authorization", "Bearer " + token)
        .when()
            .get("/api/v1/customer/rewards")
        .then()
            .statusCode(200)
            .body("data.pointsBalance", greaterThan(0))
            .body("data.totalEarned", greaterThan(0))
            .extract()
            .path("data.pointsBalance");

        // Admin grants bonus points so customer passes minRedeemPoints (50) and reaches SILVER
        Long userId = QuarkusTransaction.requiringNew().call(() ->
            userAccountRepository.find("email", emailHolder[0]).firstResult().getId()
        );
        given()
            .header("Authorization", "Bearer " + adminToken)
            .contentType(ContentType.JSON)
            .body(Map.of("userId", userId, "pointsDelta", 300, "reason", "Phase 5 E2E bonus"))
        .when()
            .post("/api/v1/admin/rewards/adjust")
        .then()
            .statusCode(200)
            .body("data.tier", equalTo("SILVER"))
            .body("data.pointsBalance", equalTo(earnedBalance + 300));

        // Redemption validation: exceeding balance rejected cleanly in quote
        given()
            .header("Authorization", "Bearer " + token)
            .contentType(ContentType.JSON)
            .body(Map.of("foodItemId", food.get("foodId"), "quantity", 2, "selectedOptionIds", food.get("optionIds")))
        .when()
            .post("/api/v1/customer/cart/items")
        .then()
            .statusCode(200);

        given()
            .header("Authorization", "Bearer " + token)
            .contentType(ContentType.JSON)
            .body(Map.of("addressId", addrId, "redeemPoints", 999999))
        .when()
            .post("/api/v1/customer/checkout/quote")
        .then()
            .statusCode(200)
            .body("data.validForCheckout", equalTo(false));

        // Valid redemption (50 pts) succeeds and reduces payable amount
        Number discount = given()
            .header("Authorization", "Bearer " + token)
            .contentType(ContentType.JSON)
            .body(Map.of("addressId", addrId, "redeemPoints", 50))
        .when()
            .post("/api/v1/customer/checkout/quote")
        .then()
            .statusCode(200)
            .body("data.validForCheckout", equalTo(true))
            .body("data.bill.loyaltyPointsRedeemed", equalTo(50))
            .body("data.bill.loyaltyDiscount", greaterThan(0.0f))
            .extract()
            .path("data.bill.loyaltyDiscount");

        Number redeemOrderIdNum = given()
            .header("Authorization", "Bearer " + token)
            .contentType(ContentType.JSON)
            .body(Map.of("addressId", addrId, "redeemPoints", 50, "idempotencyKey", "p5-red-" + UUID.randomUUID()))
        .when()
            .post("/api/v1/customer/orders/cod")
        .then()
            .statusCode(201)
            .extract()
            .path("data.id");
        Long redeemOrderId = redeemOrderIdNum.longValue();

        // Balance deducted by 50
        given()
            .header("Authorization", "Bearer " + token)
        .when()
            .get("/api/v1/customer/rewards")
        .then()
            .statusCode(200)
            .body("data.pointsBalance", equalTo(earnedBalance + 300 - 50))
            .body("data.totalRedeemed", greaterThanOrEqualTo(50));

        // Cancelling the COD order restores the 50 redeemed points
        given()
            .header("Authorization", "Bearer " + token)
            .contentType(ContentType.JSON)
            .body(Map.of("reason", "Changed my mind"))
        .when()
            .post("/api/v1/customer/orders/" + redeemOrderId + "/cancel")
        .then()
            .statusCode(200)
            .body("data.orderStatus", equalTo("CANCELLED"));

        given()
            .header("Authorization", "Bearer " + token)
        .when()
            .get("/api/v1/customer/rewards")
        .then()
            .statusCode(200)
            .body("data.pointsBalance", equalTo(earnedBalance + 300));

        // Delivered order detail exposes loyaltyPointsEarned
        given()
            .header("Authorization", "Bearer " + token)
        .when()
            .get("/api/v1/customer/orders/" + orderId)
        .then()
            .statusCode(200)
            .body("data.loyaltyPointsEarned", equalTo(earnedBalance));

        // Cancelled and PAYMENT_FAILED orders must never earn points
        QuarkusTransaction.requiringNew().run(() -> {
            OrderEntity cancelledOrder = orderRepository.findById(redeemOrderId);
            loyaltyService.awardPointsForDeliveredOrder(cancelledOrder);
            cancelledOrder.setOrderStatus(OrderStatus.PAYMENT_FAILED);
            cancelledOrder.setPaymentStatus(PaymentStatus.FAILED);
            loyaltyService.awardPointsForDeliveredOrder(cancelledOrder);
            cancelledOrder.setOrderStatus(OrderStatus.CANCELLED);
        });

        given()
            .header("Authorization", "Bearer " + token)
        .when()
            .get("/api/v1/customer/rewards")
        .then()
            .statusCode(200)
            .body("data.pointsBalance", equalTo(earnedBalance + 300));

        // Another customer never sees this customer's points or transactions
        String[] otherEmail = new String[1];
        String otherToken = registerCustomer("p5.other", otherEmail);
        given()
            .header("Authorization", "Bearer " + otherToken)
        .when()
            .get("/api/v1/customer/rewards")
        .then()
            .statusCode(200)
            .body("data.pointsBalance", equalTo(0))
            .body("data.transactions.size()", equalTo(0));

        // Partial reversal (50% refund on earned order) & expiry test
        QuarkusTransaction.requiringNew().run(() -> {
            OrderEntity o = orderRepository.findById(orderId);
            loyaltyService.reverseEarnedPointsForOrderIdempotent(o, new BigDecimal("0.50"), "partial1", "Partial refund");
            // Backdate EARN transaction expiry to trigger expireStalePoints
            List<LoyaltyTransactionEntity> earns = em.createQuery(
                "SELECT t FROM LoyaltyTransactionEntity t WHERE t.user.id = :uid AND t.transactionType = 'EARN'",
                LoyaltyTransactionEntity.class
            ).setParameter("uid", userId).getResultList();
            for (LoyaltyTransactionEntity t : earns) {
                t.setExpiresAt(Instant.now().minus(1, ChronoUnit.DAYS));
                em.persist(t);
            }
        });

        given()
            .header("Authorization", "Bearer " + adminToken)
        .when()
            .post("/api/v1/admin/rewards/expire-stale")
        .then()
            .statusCode(200)
            .body("data.expiredEntries", greaterThanOrEqualTo(1));

        // Balance remains non-negative
        QuarkusTransaction.requiringNew().run(() -> {
            LoyaltyAccountEntity acct = em.createQuery(
                "SELECT a FROM LoyaltyAccountEntity a WHERE a.user.id = :uid",
                LoyaltyAccountEntity.class
            ).setParameter("uid", userId).getSingleResult();
            assertEquals(true, acct.getPointsBalance() >= 0);
        });
    }
}
