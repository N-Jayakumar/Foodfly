package com.foodfly;

import static io.restassured.RestAssured.given;
import static org.hamcrest.Matchers.equalTo;
import static org.hamcrest.Matchers.greaterThan;
import static org.hamcrest.Matchers.hasItem;
import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.notNullValue;
import static org.hamcrest.Matchers.nullValue;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.foodfly.entity.CouponEntity;
import com.foodfly.entity.DietaryType;
import com.foodfly.entity.DiscountType;
import com.foodfly.entity.FoodCategoryEntity;
import com.foodfly.entity.FoodCustomizationGroupEntity;
import com.foodfly.entity.FoodCustomizationOptionEntity;
import com.foodfly.entity.FoodItemEntity;
import com.foodfly.entity.InventoryItemEntity;
import com.foodfly.entity.OrderStatus;
import com.foodfly.entity.PaymentStatus;
import com.foodfly.entity.RestaurantApprovalStatus;
import com.foodfly.entity.RestaurantEntity;
import com.foodfly.entity.RoleEntity;
import com.foodfly.entity.ServiceZoneEntity;
import com.foodfly.entity.UserAccountEntity;
import com.foodfly.entity.UserProfileEntity;
import com.foodfly.entity.UserRoleEntity;
import com.foodfly.entity.UserStatus;
import com.foodfly.repository.CouponRepository;
import com.foodfly.repository.InventoryItemRepository;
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
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.time.LocalTime;
import java.time.temporal.ChronoUnit;
import java.util.HexFormat;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import org.junit.jupiter.api.Test;

@QuarkusTest
class Phase5OrderAndPaymentTest {

    private static final String TEST_KEY_SECRET = "rzp_test_unit_secret_456";
    private static final String TEST_WEBHOOK_SECRET = "rzp_test_webhook_secret_789";

    @Inject
    UserAccountRepository userAccountRepository;

    @Inject
    UserProfileRepository userProfileRepository;

    @Inject
    UserRoleRepository userRoleRepository;

    @Inject
    RoleRepository roleRepository;

    @Inject
    InventoryItemRepository inventoryItemRepository;

    @Inject
    CouponRepository couponRepository;

    @Inject
    OrderRepository orderRepository;

    @Inject
    PaymentRepository paymentRepository;

    private String uniqueSuffix() {
        return UUID.randomUUID().toString().substring(0, 8);
    }

    private String signHmacSha256(String payload, String secret) throws Exception {
        Mac mac = Mac.getInstance("HmacSHA256");
        mac.init(new SecretKeySpec(secret.getBytes(StandardCharsets.UTF_8), "HmacSHA256"));
        return HexFormat.of().formatHex(mac.doFinal(payload.getBytes(StandardCharsets.UTF_8)));
    }

    private String createAndLoginCustomer(String tag) {
        String sfx = uniqueSuffix();
        String email = "p5-" + tag + "-" + sfx + "@foodfly.test";
        String phone = "98" + String.format("%08d", Math.abs((tag + sfx).hashCode()) % 100_000_000);
        String password = "Password@123";

        QuarkusTransaction.requiringNew().run(() -> {
            RoleEntity role = roleRepository.findByCode(RoleConstants.CUSTOMER).orElseThrow();
            UserAccountEntity user = new UserAccountEntity();
            user.setUuid(UUID.randomUUID().toString());
            user.setEmail(email);
            user.setPhone(phone);
            user.setPasswordHash(BcryptUtil.bcryptHash(password));
            user.setStatus(UserStatus.ACTIVE);
            userAccountRepository.persist(user);

            UserProfileEntity profile = new UserProfileEntity();
            profile.setUser(user);
            profile.setFullName("Phase5 " + tag + " " + sfx);
            userProfileRepository.persist(profile);

            UserRoleEntity userRole = new UserRoleEntity();
            userRole.setUser(user);
            userRole.setRole(role);
            userRole.setAssignedAt(Instant.now());
            userRoleRepository.persist(userRole);
        });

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

    private long createAddress(String token) {
        Number id = given()
            .header("Authorization", "Bearer " + token)
            .contentType(ContentType.JSON)
            .body(Map.ofEntries(
                Map.entry("recipientName", "Karthik S"),
                Map.entry("phoneNumber", "9876543210"),
                Map.entry("buildingDetails", "Flat 4B, Lotus Residency"),
                Map.entry("street", "2nd Main Road"),
                Map.entry("area", "Adyar"),
                Map.entry("city", "Chennai"),
                Map.entry("state", "Tamil Nadu"),
                Map.entry("postalCode", "600020"),
                Map.entry("landmark", "Near Gandhi Nagar"),
                Map.entry("addressType", "HOME"),
                Map.entry("defaultAddress", true)
            ))
            .when()
            .post("/api/v1/customer/addresses")
            .then()
            .statusCode(201)
            .extract()
            .path("data.id");
        return id.longValue();
    }

    private record SeededKitchen(long restaurantId, long foodId, long optionId) {}

    private SeededKitchen seedKitchenWithFood(String namePrefix, BigDecimal basePrice, int stockQty) {
        String sfx = uniqueSuffix();
        final long[] ids = new long[3];
        QuarkusTransaction.requiringNew().run(() -> {
            RoleEntity ownerRole = roleRepository.findByCode(RoleConstants.RESTAURANT_OWNER).orElseThrow();
            UserAccountEntity owner = new UserAccountEntity();
            owner.setUuid(UUID.randomUUID().toString());
            owner.setEmail("owner-" + sfx + "@foodfly.test");
            owner.setPhone("97" + String.format("%08d", Math.abs(sfx.hashCode()) % 100_000_000));
            owner.setPasswordHash(BcryptUtil.bcryptHash("Password@123"));
            owner.setStatus(UserStatus.ACTIVE);
            userAccountRepository.persist(owner);

            UserProfileEntity ownerProfile = new UserProfileEntity();
            ownerProfile.setUser(owner);
            ownerProfile.setFullName("Owner " + sfx);
            userProfileRepository.persist(ownerProfile);

            UserRoleEntity ur = new UserRoleEntity();
            ur.setUser(owner);
            ur.setRole(ownerRole);
            ur.setAssignedAt(Instant.now());
            userRoleRepository.persist(ur);

            ServiceZoneEntity zone = userAccountRepository.getEntityManager()
                .createQuery("SELECT s FROM ServiceZoneEntity s", ServiceZoneEntity.class)
                .setMaxResults(1)
                .getSingleResult();

            RestaurantEntity rest = new RestaurantEntity();
            rest.setOwner(owner);
            rest.setServiceZone(zone);
            rest.setSlug("kitchen-" + sfx);
            rest.setName(namePrefix + " " + sfx);
            rest.setDescription("Phase 5 test kitchen");
            rest.setCuisineCategories("South Indian, Biryani");
            rest.setAddressLine("10 Besant Avenue");
            rest.setLocality("Adyar");
            rest.setCity("Chennai");
            rest.setState("Tamil Nadu");
            rest.setPostalCode("600020");
            rest.setLatitude(new BigDecimal("13.0012000"));
            rest.setLongitude(new BigDecimal("80.2565000"));
            rest.setContactPhone("9876500001");
            rest.setContactEmail("kitchen-" + sfx + "@foodfly.test");
            rest.setOpeningTime(LocalTime.of(9, 0));
            rest.setClosingTime(LocalTime.of(23, 0));
            rest.setApprovalStatus(RestaurantApprovalStatus.APPROVED);
            rest.setOpen(true);
            rest.setActive(true);
            rest.setMinimumOrderAmount(new BigDecimal("100.00"));
            rest.setEstimatedPrepMinutes(25);
            userAccountRepository.getEntityManager().persist(rest);
            userAccountRepository.getEntityManager().flush();

            FoodCategoryEntity cat = new FoodCategoryEntity();
            cat.setRestaurant(rest);
            cat.setName("Main Course");
            cat.setDisplayOrder(1);
            cat.setActive(true);
            userAccountRepository.getEntityManager().persist(cat);
            userAccountRepository.getEntityManager().flush();

            FoodItemEntity food = new FoodItemEntity();
            food.setRestaurant(rest);
            food.setCategory(cat);
            food.setName("Signature Biryani " + sfx);
            food.setDescription("Aromatic Chennai biryani");
            food.setDietaryType(DietaryType.NON_VEG);
            food.setPrice(basePrice);
            food.setPrepTimeMinutes(25);
            food.setAvailable(true);
            userAccountRepository.getEntityManager().persist(food);
            userAccountRepository.getEntityManager().flush();

            InventoryItemEntity inv = new InventoryItemEntity();
            inv.setFoodItem(food);
            inv.setStockQuantity(stockQty);
            inv.setReservedQuantity(0);
            inv.setTrackInventory(true);
            inv.setLowStockThreshold(2);
            inventoryItemRepository.persist(inv);

            FoodCustomizationGroupEntity group = new FoodCustomizationGroupEntity();
            group.setFoodItem(food);
            group.setName("Add-ons");
            group.setRequired(false);
            group.setMinSelections(0);
            group.setMaxSelections(2);
            group.setDisplayOrder(1);
            userAccountRepository.getEntityManager().persist(group);
            userAccountRepository.getEntityManager().flush();

            FoodCustomizationOptionEntity opt = new FoodCustomizationOptionEntity();
            opt.setGroup(group);
            opt.setName("Extra Raita");
            opt.setAdditionalPrice(new BigDecimal("30.00"));
            opt.setAvailable(true);
            opt.setDisplayOrder(1);
            userAccountRepository.getEntityManager().persist(opt);
            userAccountRepository.getEntityManager().flush();

            ids[0] = rest.getId();
            ids[1] = food.getId();
            ids[2] = opt.getId();
        });
        return new SeededKitchen(ids[0], ids[1], ids[2]);
    }

    private String seedCoupon(String codePrefix, DiscountType type, BigDecimal value, BigDecimal minOrder) {
        String code = (codePrefix + uniqueSuffix()).toUpperCase();
        QuarkusTransaction.requiringNew().run(() -> {
            CouponEntity coupon = new CouponEntity();
            coupon.setCode(code);
            coupon.setDescription("Test promo " + code);
            coupon.setDiscountType(type);
            coupon.setDiscountValue(value);
            coupon.setMinOrderAmount(minOrder);
            coupon.setMaxDiscountAmount(new BigDecimal("100.00"));
            coupon.setStartsAt(Instant.now().minus(1, ChronoUnit.DAYS));
            coupon.setExpiresAt(Instant.now().plus(30, ChronoUnit.DAYS));
            coupon.setActive(true);
            coupon.setPerCustomerLimit(2);
            couponRepository.persist(coupon);
        });
        return code;
    }

    @Test
    void testCartSingleRestaurantConflictReplaceCouponAndQuantityUpdate() {
        String token = createAndLoginCustomer("cart");
        SeededKitchen kitchenA = seedKitchenWithFood("Kitchen A", new BigDecimal("220.00"), 10);
        SeededKitchen kitchenB = seedKitchenWithFood("Kitchen B", new BigDecimal("180.00"), 10);
        String couponCode = seedCoupon("FLAT50_", DiscountType.FIXED, new BigDecimal("50.00"), new BigDecimal("200.00"));

        // Add item from Kitchen A with customization (220 + 30 = 250)
        Number cartItemIdNum = given()
            .header("Authorization", "Bearer " + token)
            .contentType(ContentType.JSON)
            .body(Map.of(
                "foodItemId", kitchenA.foodId(),
                "selectedOptionIds", List.of(kitchenA.optionId()),
                "quantity", 1
            ))
            .when()
            .post("/api/v1/customer/cart/items")
            .then()
            .statusCode(200)
            .body("data.totalItemsCount", equalTo(1))
            .body("data.subtotalAmount", equalTo(250.00f))
            .extract()
            .path("data.items[0].id");
        long cartItemId = cartItemIdNum.longValue();

        // Adding from Kitchen B without replaceExistingCart returns 409 CONFLICT
        given()
            .header("Authorization", "Bearer " + token)
            .contentType(ContentType.JSON)
            .body(Map.of(
                "foodItemId", kitchenB.foodId(),
                "selectedOptionIds", List.of(),
                "quantity", 1,
                "replaceExistingCart", false
            ))
            .when()
            .post("/api/v1/customer/cart/items")
            .then()
            .statusCode(409);

        // Update quantity on Kitchen A item to 2 -> subtotal 500.00
        given()
            .header("Authorization", "Bearer " + token)
            .contentType(ContentType.JSON)
            .body(Map.of("quantity", 2, "selectedOptionIds", List.of(kitchenA.optionId())))
            .when()
            .put("/api/v1/customer/cart/items/" + cartItemId)
            .then()
            .statusCode(200)
            .body("data.totalItemsCount", equalTo(2))
            .body("data.subtotalAmount", equalTo(500.00f));

        // Apply coupon & verify checkout quote (free delivery >= 499!)
        long addressId = createAddress(token);
        given()
            .header("Authorization", "Bearer " + token)
            .contentType(ContentType.JSON)
            .body(Map.of("couponCode", couponCode))
            .when()
            .post("/api/v1/customer/cart/coupon")
            .then()
            .statusCode(200)
            .body("data.appliedCouponCode", equalTo(couponCode));

        given()
            .header("Authorization", "Bearer " + token)
            .contentType(ContentType.JSON)
            .body(Map.of("addressId", addressId, "couponCode", couponCode))
            .when()
            .post("/api/v1/customer/checkout/quote")
            .then()
            .statusCode(200)
            .body("data.validForCheckout", equalTo(true))
            .body("data.bill.netItemSubtotal", equalTo(500.00f))
            .body("data.bill.couponDiscount", equalTo(50.00f))
            .body("data.bill.freeDeliveryApplied", equalTo(true))
            .body("data.bill.deliveryFee", equalTo(0.00f))
            .body("data.bill.finalPayableAmount", greaterThan(450.00f));

        // Replace cart with Kitchen B item
        given()
            .header("Authorization", "Bearer " + token)
            .contentType(ContentType.JSON)
            .body(Map.of(
                "foodItemId", kitchenB.foodId(),
                "selectedOptionIds", List.of(),
                "quantity", 1,
                "replaceExistingCart", true
            ))
            .when()
            .post("/api/v1/customer/cart/items")
            .then()
            .statusCode(200)
            .body("data.restaurant.id", equalTo((int) kitchenB.restaurantId()))
            .body("data.totalItemsCount", equalTo(1))
            .body("data.appliedCouponCode", nullValue());
    }

    @Test
    void testSuccessfulRazorpayCheckoutVerificationStockCommitAndOrderHistory() throws Exception {
        String token = createAndLoginCustomer("success");
        String otherToken = createAndLoginCustomer("intruder");
        SeededKitchen kitchen = seedKitchenWithFood("Success Kitchen", new BigDecimal("250.00"), 8);
        String couponCode = seedCoupon("SAVE50_", DiscountType.FIXED, new BigDecimal("50.00"), new BigDecimal("200.00"));
        long addressId = createAddress(token);

        given()
            .header("Authorization", "Bearer " + token)
            .contentType(ContentType.JSON)
            .body(Map.of(
                "foodItemId", kitchen.foodId(),
                "selectedOptionIds", List.of(kitchen.optionId()),
                "quantity", 2
            ))
            .when()
            .post("/api/v1/customer/cart/items")
            .then()
            .statusCode(200);

        String idempotencyKey = "idem-success-" + uniqueSuffix();

        // Create Razorpay order
        Map<?, ?> createdData = given()
            .header("Authorization", "Bearer " + token)
            .contentType(ContentType.JSON)
            .body(Map.of(
                "addressId", addressId,
                "couponCode", couponCode,
                "idempotencyKey", idempotencyKey
            ))
            .when()
            .post("/api/v1/customer/payments/razorpay/order")
            .then()
            .statusCode(201)
            .body("data.razorpayOrderId", notNullValue())
            .body("data.keyId", equalTo("rzp_test_unit_key123"))
            .extract()
            .path("data");

        String rzpOrderId = (String) createdData.get("razorpayOrderId");
        long orderId = ((Number) createdData.get("orderId")).longValue();
        long paymentId = ((Number) createdData.get("paymentId")).longValue();

        // Idempotent retry returns the same order & payment
        given()
            .header("Authorization", "Bearer " + token)
            .contentType(ContentType.JSON)
            .body(Map.of(
                "addressId", addressId,
                "couponCode", couponCode,
                "idempotencyKey", idempotencyKey
            ))
            .when()
            .post("/api/v1/customer/payments/razorpay/order")
            .then()
            .statusCode(201)
            .body("data.razorpayOrderId", equalTo(rzpOrderId))
            .body("data.orderId", equalTo((int) orderId));

        // Verify reserved stock = 2, stock = 8
        QuarkusTransaction.requiringNew().run(() -> {
            InventoryItemEntity inv = inventoryItemRepository.findByFoodItemId(kitchen.foodId()).orElseThrow();
            assertEquals(8, inv.getStockQuantity());
            assertEquals(2, inv.getReservedQuantity());
        });

        // Sign with real HMAC-SHA256
        String rzpPaymentId = "pay_test_" + uniqueSuffix();
        String signature = signHmacSha256(rzpOrderId + "|" + rzpPaymentId, TEST_KEY_SECRET);

        given()
            .header("Authorization", "Bearer " + token)
            .contentType(ContentType.JSON)
            .body(Map.of(
                "razorpayOrderId", rzpOrderId,
                "razorpayPaymentId", rzpPaymentId,
                "razorpaySignature", signature
            ))
            .when()
            .post("/api/v1/customer/payments/razorpay/verify")
            .then()
            .statusCode(200)
            .body("data.signatureVerified", equalTo(true))
            .body("data.paymentStatus", equalTo(PaymentStatus.CAPTURED.name()))
            .body("data.orderStatus", equalTo(OrderStatus.CONFIRMED.name()))
            .body("data.order.couponCode", equalTo(couponCode))
            .body("data.order.items", hasSize(1));

        // Stock committed once: stock=6, reserved=0
        QuarkusTransaction.requiringNew().run(() -> {
            InventoryItemEntity inv = inventoryItemRepository.findByFoodItemId(kitchen.foodId()).orElseThrow();
            assertEquals(6, inv.getStockQuantity());
            assertEquals(0, inv.getReservedQuantity());
        });

        // Cart cleared after verified order
        given()
            .header("Authorization", "Bearer " + token)
            .when()
            .get("/api/v1/customer/cart")
            .then()
            .statusCode(200)
            .body("data.totalItemsCount", equalTo(0));

        // Customer order history & detail
        given()
            .header("Authorization", "Bearer " + token)
            .when()
            .get("/api/v1/customer/orders")
            .then()
            .statusCode(200)
            .body("data.id", hasItem((int) orderId));

        given()
            .header("Authorization", "Bearer " + token)
            .when()
            .get("/api/v1/customer/orders/" + orderId)
            .then()
            .statusCode(200)
            .body("data.orderStatus", equalTo("CONFIRMED"))
            .body("data.paymentStatus", equalTo("CAPTURED"))
            .body("data.razorpayPaymentId", equalTo(rzpPaymentId));

        // Cross-customer ownership check returns 403
        given()
            .header("Authorization", "Bearer " + otherToken)
            .when()
            .get("/api/v1/customer/orders/" + orderId)
            .then()
            .statusCode(403);

        given()
            .header("Authorization", "Bearer " + otherToken)
            .when()
            .get("/api/v1/customer/payments/" + paymentId)
            .then()
            .statusCode(403);
    }

    @Test
    void testInvalidSignatureAndCancelledPaymentPreserveCartAndReleaseStock() throws Exception {
        String token = createAndLoginCustomer("failcancel");
        SeededKitchen kitchen = seedKitchenWithFood("Cancel Kitchen", new BigDecimal("200.00"), 5);
        long addressId = createAddress(token);

        given()
            .header("Authorization", "Bearer " + token)
            .contentType(ContentType.JSON)
            .body(Map.of(
                "foodItemId", kitchen.foodId(),
                "selectedOptionIds", List.of(),
                "quantity", 2
            ))
            .when()
            .post("/api/v1/customer/cart/items")
            .then()
            .statusCode(200);

        Map<?, ?> firstOrder = given()
            .header("Authorization", "Bearer " + token)
            .contentType(ContentType.JSON)
            .body(Map.of(
                "addressId", addressId,
                "idempotencyKey", "idem-invalidsig-" + uniqueSuffix()
            ))
            .when()
            .post("/api/v1/customer/payments/razorpay/order")
            .then()
            .statusCode(201)
            .extract()
            .path("data");

        String rzpOrderId1 = (String) firstOrder.get("razorpayOrderId");

        // Tampered signature must be rejected (400), release stock, and preserve cart
        given()
            .header("Authorization", "Bearer " + token)
            .contentType(ContentType.JSON)
            .body(Map.of(
                "razorpayOrderId", rzpOrderId1,
                "razorpayPaymentId", "pay_tampered_123",
                "razorpaySignature", "tampered_signature_hex"
            ))
            .when()
            .post("/api/v1/customer/payments/razorpay/verify")
            .then()
            .statusCode(400);

        QuarkusTransaction.requiringNew().run(() -> {
            InventoryItemEntity inv = inventoryItemRepository.findByFoodItemId(kitchen.foodId()).orElseThrow();
            assertEquals(5, inv.getStockQuantity());
            assertEquals(0, inv.getReservedQuantity());
        });

        // Cart still has 2 items so customer can retry
        given()
            .header("Authorization", "Bearer " + token)
            .when()
            .get("/api/v1/customer/cart")
            .then()
            .statusCode(200)
            .body("data.totalItemsCount", equalTo(2));

        // Retry & cancel via webhook / cancel endpoint
        Map<?, ?> secondOrder = given()
            .header("Authorization", "Bearer " + token)
            .contentType(ContentType.JSON)
            .body(Map.of(
                "addressId", addressId,
                "idempotencyKey", "idem-cancel-" + uniqueSuffix()
            ))
            .when()
            .post("/api/v1/customer/payments/razorpay/order")
            .then()
            .statusCode(201)
            .extract()
            .path("data");

        long paymentId2 = ((Number) secondOrder.get("paymentId")).longValue();

        given()
            .header("Authorization", "Bearer " + token)
            .contentType(ContentType.JSON)
            .body(Map.of("reason", "User closed Razorpay modal"))
            .when()
            .post("/api/v1/customer/payments/" + paymentId2 + "/cancel")
            .then()
            .statusCode(200)
            .body("data.status", equalTo("CANCELLED"))
            .body("data.orderStatus", equalTo("CANCELLED"));

        QuarkusTransaction.requiringNew().run(() -> {
            InventoryItemEntity inv = inventoryItemRepository.findByFoodItemId(kitchen.foodId()).orElseThrow();
            assertEquals(5, inv.getStockQuantity());
            assertEquals(0, inv.getReservedQuantity());
        });
    }

    @Test
    void testRazorpayWebhookSignatureVerificationAndIdempotency() throws Exception {
        String token = createAndLoginCustomer("webhook");
        SeededKitchen kitchen = seedKitchenWithFood("Webhook Kitchen", new BigDecimal("300.00"), 6);
        long addressId = createAddress(token);

        given()
            .header("Authorization", "Bearer " + token)
            .contentType(ContentType.JSON)
            .body(Map.of("foodItemId", kitchen.foodId(), "selectedOptionIds", List.of(), "quantity", 1))
            .when()
            .post("/api/v1/customer/cart/items")
            .then()
            .statusCode(200);

        Map<?, ?> created = given()
            .header("Authorization", "Bearer " + token)
            .contentType(ContentType.JSON)
            .body(Map.of("addressId", addressId, "idempotencyKey", "idem-wh-" + uniqueSuffix()))
            .when()
            .post("/api/v1/customer/payments/razorpay/order")
            .then()
            .statusCode(201)
            .extract()
            .path("data");

        String rzpOrderId = (String) created.get("razorpayOrderId");
        long orderId = ((Number) created.get("orderId")).longValue();
        String rzpPaymentId = "pay_wh_" + uniqueSuffix();
        String payload = "{\"event\":\"payment.captured\",\"payload\":{\"payment\":{\"entity\":{\"id\":\""
            + rzpPaymentId + "\",\"order_id\":\"" + rzpOrderId + "\"}}}}";
        String eventId = "evt_" + uniqueSuffix();
        String validSig = signHmacSha256(payload, TEST_WEBHOOK_SECRET);

        // Invalid webhook signature -> 401
        given()
            .contentType(ContentType.JSON)
            .header("X-Razorpay-Signature", "bad_sig")
            .header("X-Razorpay-Event-Id", eventId)
            .body(payload)
            .when()
            .post("/api/v1/webhooks/razorpay")
            .then()
            .statusCode(401);

        // Valid webhook signature -> 200 and confirms order
        given()
            .contentType(ContentType.JSON)
            .header("X-Razorpay-Signature", validSig)
            .header("X-Razorpay-Event-Id", eventId)
            .body(payload)
            .when()
            .post("/api/v1/webhooks/razorpay")
            .then()
            .statusCode(200);

        // Duplicate webhook event -> 200 idempotent, stock committed only once (6 - 1 = 5)
        given()
            .contentType(ContentType.JSON)
            .header("X-Razorpay-Signature", validSig)
            .header("X-Razorpay-Event-Id", eventId)
            .body(payload)
            .when()
            .post("/api/v1/webhooks/razorpay")
            .then()
            .statusCode(200);

        QuarkusTransaction.requiringNew().run(() -> {
            InventoryItemEntity inv = inventoryItemRepository.findByFoodItemId(kitchen.foodId()).orElseThrow();
            assertEquals(5, inv.getStockQuantity());
            assertEquals(0, inv.getReservedQuantity());
            var order = orderRepository.findByIdOptional(orderId).orElseThrow();
            assertEquals(OrderStatus.CONFIRMED, order.getOrderStatus());
            assertEquals(PaymentStatus.CAPTURED, order.getPaymentStatus());
        });
    }
}
