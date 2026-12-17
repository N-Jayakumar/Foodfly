package com.foodfly;

import static io.restassured.RestAssured.given;
import static org.hamcrest.Matchers.equalTo;
import static org.hamcrest.Matchers.notNullValue;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;

import com.foodfly.entity.DeliveryAvailabilityStatus;
import com.foodfly.entity.DeliveryPartnerAvailabilityEntity;
import com.foodfly.entity.DietaryType;
import com.foodfly.entity.FoodCategoryEntity;
import com.foodfly.entity.FoodItemEntity;
import com.foodfly.entity.InventoryItemEntity;
import com.foodfly.entity.OrderEntity;
import com.foodfly.entity.OrderStatus;
import com.foodfly.entity.PaymentEntity;
import com.foodfly.entity.PaymentMethod;
import com.foodfly.entity.PaymentStatus;
import com.foodfly.entity.RestaurantApprovalStatus;
import com.foodfly.entity.RestaurantEntity;
import com.foodfly.entity.RoleEntity;
import com.foodfly.entity.ServiceZoneEntity;
import com.foodfly.entity.UserAccountEntity;
import com.foodfly.entity.UserProfileEntity;
import com.foodfly.entity.UserRoleEntity;
import com.foodfly.entity.UserStatus;
import com.foodfly.repository.DeliveryPartnerAvailabilityRepository;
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
import java.time.Instant;
import java.time.LocalTime;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.Test;

@QuarkusTest
class CodOrderLifecycleTest {

    @Inject
    UserAccountRepository userAccountRepository;

    @Inject
    UserProfileRepository userProfileRepository;

    @Inject
    RoleRepository roleRepository;

    @Inject
    UserRoleRepository userRoleRepository;

    @Inject
    InventoryItemRepository inventoryItemRepository;

    @Inject
    OrderRepository orderRepository;

    @Inject
    PaymentRepository paymentRepository;

    @Inject
    DeliveryPartnerAvailabilityRepository availabilityRepository;

    @Inject
    com.foodfly.repository.DeliveryAssignmentRepository assignmentRepository;

    private UserAccountEntity createUser(String email, String roleName, String fullName) {
        UserAccountEntity user = new UserAccountEntity();
        user.setUuid(UUID.randomUUID().toString());
        user.setEmail(email);
        user.setPhone("+919" + String.format("%09d", Math.abs(email.hashCode()) % 1_000_000_000));
        user.setPasswordHash(BcryptUtil.bcryptHash("StrongPass@123!"));
        user.setStatus(UserStatus.ACTIVE);
        userAccountRepository.persist(user);

        UserProfileEntity profile = new UserProfileEntity();
        profile.setUser(user);
        profile.setFullName(fullName);
        userProfileRepository.persist(profile);

        RoleEntity role = roleRepository.findByCode(roleName).orElseThrow();
        UserRoleEntity userRole = new UserRoleEntity();
        userRole.setUser(user);
        userRole.setRole(role);
        userRole.setAssignedAt(Instant.now());
        userRoleRepository.persist(userRole);
        return user;
    }

    private String login(String email) {
        return given()
            .contentType(ContentType.JSON)
            .body(Map.of("email", email, "password", "StrongPass@123!"))
            .when()
            .post("/api/v1/auth/login")
            .then()
            .statusCode(200)
            .extract()
            .path("data.accessToken");
    }

    @Test
    void testCompleteCodLifecycleAndCashCollectionConfirmation() {
        String tag = UUID.randomUUID().toString().substring(0, 8);
        String customerEmail = "cod.cust." + tag + "@foodfly.test";
        String ownerEmail = "cod.owner." + tag + "@foodfly.test";
        String riderEmail = "cod.rider." + tag + "@foodfly.test";

        Long[] ids = QuarkusTransaction.requiringNew().call(() -> {
            UserAccountEntity owner = createUser(ownerEmail, RoleConstants.RESTAURANT_OWNER, "COD Owner");
            createUser(customerEmail, RoleConstants.CUSTOMER, "COD Customer");
            UserAccountEntity rider = createUser(riderEmail, RoleConstants.DELIVERY_PARTNER, "COD Rider");

            DeliveryPartnerAvailabilityEntity avail = new DeliveryPartnerAvailabilityEntity();
            avail.setUserId(rider.getId());
            avail.setAvailabilityStatus(DeliveryAvailabilityStatus.ONLINE);
            availabilityRepository.persist(avail);

            ServiceZoneEntity zone = userAccountRepository.getEntityManager()
                .createQuery("SELECT s FROM ServiceZoneEntity s", ServiceZoneEntity.class)
                .setMaxResults(1)
                .getSingleResult();
            RestaurantEntity rest = new RestaurantEntity();
            rest.setOwner(owner);
            rest.setServiceZone(zone);
            rest.setName("COD Kitchen " + tag);
            rest.setSlug("cod-kitchen-" + tag);
            rest.setDescription("Authentic Chennai tiffin");
            rest.setCuisineCategories("South Indian");
            rest.setContactPhone("+919876500111");
            rest.setContactEmail(ownerEmail);
            rest.setAddressLine("10 Luz Church Rd");
            rest.setLocality("Mylapore");
            rest.setCity("Chennai");
            rest.setState("Tamil Nadu");
            rest.setPostalCode("600004");
            rest.setLatitude(new BigDecimal("13.0012000"));
            rest.setLongitude(new BigDecimal("80.2565000"));
            rest.setOpeningTime(LocalTime.of(0, 0));
            rest.setClosingTime(LocalTime.of(23, 59));
            rest.setEstimatedPrepMinutes(20);
            rest.setMinimumOrderAmount(BigDecimal.valueOf(50));
            rest.setApprovalStatus(RestaurantApprovalStatus.APPROVED);
            rest.setActive(true);
            rest.setOpen(true);
            userAccountRepository.getEntityManager().persist(rest);

            FoodCategoryEntity cat = new FoodCategoryEntity();
            cat.setRestaurant(rest);
            cat.setName("Tiffin " + tag);
            cat.setDisplayOrder(1);
            cat.setActive(true);
            userAccountRepository.getEntityManager().persist(cat);

            FoodItemEntity food = new FoodItemEntity();
            food.setRestaurant(rest);
            food.setCategory(cat);
            food.setName("Masala Dosa " + tag);
            food.setDescription("Crispy ghee roast");
            food.setDietaryType(DietaryType.VEG);
            food.setPrice(BigDecimal.valueOf(120));
            food.setPrepTimeMinutes(15);
            food.setAvailable(true);
            userAccountRepository.getEntityManager().persist(food);

            InventoryItemEntity inv = new InventoryItemEntity();
            inv.setFoodItem(food);
            inv.setStockQuantity(20);
            inv.setReservedQuantity(0);
            inv.setLowStockThreshold(3);
            inventoryItemRepository.persist(inv);

            return new Long[]{rest.getId(), food.getId()};
        });
        Long restaurantId = ids[0];
        Long foodId = ids[1];

        String customerToken = login(customerEmail);
        String ownerToken = login(ownerEmail);
        String riderToken = login(riderEmail);

        Number addressIdNum = given()
            .header("Authorization", "Bearer " + customerToken)
            .contentType(ContentType.JSON)
            .body(Map.of(
                "recipientName", "COD Customer",
                "phoneNumber", "9876543210",
                "buildingDetails", "Flat 1A",
                "street", "Kutchery Rd",
                "area", "Mylapore",
                "city", "Chennai",
                "state", "Tamil Nadu",
                "postalCode", "600004",
                "addressType", "HOME",
                "defaultAddress", true
            ))
            .when()
            .post("/api/v1/customer/addresses")
            .then()
            .statusCode(201)
            .extract()
            .path("data.id");
        Long addressId = addressIdNum.longValue();

        // Add item to cart
        given()
            .header("Authorization", "Bearer " + customerToken)
            .contentType(ContentType.JSON)
            .body(Map.of(
                "foodItemId", foodId,
                "quantity", 2,
                "selectedOptionIds", java.util.List.of(),
                "replaceExistingCart", true
            ))
            .when()
            .post("/api/v1/customer/cart/items")
            .then()
            .statusCode(200);

        String idempKey = "cod-key-" + tag;
        // Place COD order
        Number orderIdNum = given()
            .header("Authorization", "Bearer " + customerToken)
            .contentType(ContentType.JSON)
            .body(Map.of(
                "addressId", addressId,
                "customerInstructions", "Ring bell twice",
                "idempotencyKey", idempKey
            ))
            .when()
            .post("/api/v1/customer/orders/cod")
            .then()
            .statusCode(201)
            .body("data.paymentMethod", equalTo("COD"))
            .body("data.paymentStatus", equalTo("PENDING"))
            .body("data.orderStatus", equalTo("CONFIRMED"))
            .body("data.orderNumber", notNullValue())
            .extract()
            .path("data.id");
        Long orderId = orderIdNum.longValue();

        // Duplicate submission with same idempotencyKey returns existing order cleanly
        given()
            .header("Authorization", "Bearer " + customerToken)
            .contentType(ContentType.JSON)
            .body(Map.of(
                "addressId", addressId,
                "idempotencyKey", idempKey
            ))
            .when()
            .post("/api/v1/customer/orders/cod")
            .then()
            .statusCode(201)
            .body("data.id", equalTo(orderId.intValue()));

        // Owner transitions: CONFIRMED -> ACCEPTED -> PREPARING -> READY_FOR_PICKUP
        for (String status : java.util.List.of("ACCEPTED", "PREPARING", "READY_FOR_PICKUP")) {
            given()
                .header("Authorization", "Bearer " + ownerToken)
                .contentType(ContentType.JSON)
                .body(Map.of("targetStatus", status, "notes", "Progressing"))
                .when()
                .patch("/api/v1/owner/restaurants/" + restaurantId + "/orders/" + orderId + "/status")
                .then()
                .statusCode(200)
                .body("data.orderStatus", equalTo(status));
        }

        // Create open-pool delivery assignment for the READY_FOR_PICKUP COD order
        QuarkusTransaction.requiringNew().run(() -> {
            OrderEntity order = orderRepository.findByIdOptional(orderId).orElseThrow();
            com.foodfly.entity.DeliveryAssignmentEntity assignment = new com.foodfly.entity.DeliveryAssignmentEntity();
            assignment.setOrder(order);
            assignment.setStatus(com.foodfly.entity.DeliveryAssignmentStatus.ASSIGNED);
            assignment.setEstimatedPayoutAmount(BigDecimal.valueOf(45));
            assignment.setEstimatedMinutes(25);
            assignment.setExpiresAt(Instant.now().plusSeconds(1800));
            assignmentRepository.persist(assignment);
        });

        // Delivery partner finds offer, accepts, picks up, and confirms COD collection
        java.util.List<Integer> offerOrderIds = given()
            .header("Authorization", "Bearer " + riderToken)
            .when()
            .get("/api/v1/delivery/assignments")
            .then()
            .statusCode(200)
            .extract()
            .path("data.orderId");
        int idx = offerOrderIds.indexOf(orderId.intValue());
        assertNotNull(idx >= 0 ? idx : null, "COD order should appear in available delivery offers");

        Number assignmentIdNum = given()
            .header("Authorization", "Bearer " + riderToken)
            .when()
            .get("/api/v1/delivery/assignments")
            .then()
            .statusCode(200)
            .extract()
            .path("data[" + idx + "].id");
        Long assignmentId = assignmentIdNum.longValue();

        given()
            .header("Authorization", "Bearer " + riderToken)
            .contentType(ContentType.JSON)
            .when()
            .post("/api/v1/delivery/assignments/" + assignmentId + "/accept")
            .then()
            .statusCode(200)
            .body("data.paymentMethod", equalTo("COD"))
            .body("data.paymentStatus", equalTo("PENDING"));

        given()
            .header("Authorization", "Bearer " + riderToken)
            .contentType(ContentType.JSON)
            .when()
            .post("/api/v1/delivery/assignments/" + assignmentId + "/pickup")
            .then()
            .statusCode(200);

        // Delivery completion WITHOUT COD cash collection confirmation must fail (409)
        given()
            .header("Authorization", "Bearer " + riderToken)
            .contentType(ContentType.JSON)
            .body(Map.of("reason", "Delivered without cash check"))
            .when()
            .post("/api/v1/delivery/assignments/" + assignmentId + "/deliver")
            .then()
            .statusCode(409);

        // Delivery completion WITH COD cash collection confirmation transitions payment to PAID
        given()
            .header("Authorization", "Bearer " + riderToken)
            .contentType(ContentType.JSON)
            .body(Map.of("reason", "Cash collected from customer", "codCashCollected", true))
            .when()
            .post("/api/v1/delivery/assignments/" + assignmentId + "/deliver")
            .then()
            .statusCode(200)
            .body("data.status", equalTo("DELIVERED"))
            .body("data.orderStatus", equalTo("DELIVERED"))
            .body("data.paymentStatus", equalTo("PAID"));

        // Verify customer My Orders summary (item previews) and Order Detail (lifecycle timestamps)
        given()
            .header("Authorization", "Bearer " + customerToken)
            .when()
            .get("/api/v1/customer/orders")
            .then()
            .statusCode(200)
            .body("data[0].id", equalTo(orderId.intValue()))
            .body("data[0].itemCount", equalTo(2))
            .body("data[0].items[0].foodName", notNullValue())
            .body("data[0].items[0].quantity", equalTo(2));

        given()
            .header("Authorization", "Bearer " + customerToken)
            .when()
            .get("/api/v1/customer/orders/" + orderId)
            .then()
            .statusCode(200)
            .body("data.orderStatus", equalTo("DELIVERED"))
            .body("data.confirmedAt", notNullValue())
            .body("data.acceptedAt", notNullValue())
            .body("data.preparingAt", notNullValue())
            .body("data.readyAt", notNullValue())
            .body("data.pickedUpAt", notNullValue())
            .body("data.deliveredAt", notNullValue());

        // Verify persisted DB state
        QuarkusTransaction.joiningExisting().run(() -> {
            OrderEntity order = orderRepository.findByIdOptional(orderId).orElseThrow();
            assertEquals(PaymentMethod.COD, order.getPaymentMethod());
            assertEquals(PaymentStatus.PAID, order.getPaymentStatus());
            assertEquals(OrderStatus.DELIVERED, order.getOrderStatus());

            PaymentEntity payment = paymentRepository.findByOrderId(orderId).orElseThrow();
            assertEquals(PaymentMethod.COD, payment.getPaymentMethod());
            assertEquals(PaymentStatus.PAID, payment.getStatus());
            assertNotNull(payment.getCodCollectedAt());
        });
    }
}
