package com.foodfly;

import static io.restassured.RestAssured.given;
import static org.hamcrest.Matchers.equalTo;
import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.notNullValue;

import com.foodfly.entity.DietaryType;
import com.foodfly.entity.FoodCategoryEntity;
import com.foodfly.entity.FoodItemEntity;
import com.foodfly.entity.InventoryItemEntity;
import com.foodfly.entity.OrderEntity;
import com.foodfly.entity.OrderItemEntity;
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
import com.foodfly.repository.InventoryItemRepository;
import com.foodfly.repository.OrderItemRepository;
import com.foodfly.repository.OrderRepository;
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
class Phase6OwnerPortalTest {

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
    OrderRepository orderRepository;

    @Inject
    OrderItemRepository orderItemRepository;

    private String uniqueSuffix() {
        return UUID.randomUUID().toString().substring(0, 8);
    }

    private record OwnerSetup(
        String token,
        long ownerId,
        long restaurantId,
        long foodId,
        long customerId
    ) {}

    private OwnerSetup seedOwnerWithRestaurantAndFood(int stock, int reserved) {
        String sfx = uniqueSuffix();
        String ownerEmail = "p6owner-" + sfx + "@foodfly.test";
        String ownerPhone = "96" + String.format("%08d", Math.abs(sfx.hashCode()) % 100_000_000);
        final long[] ids = new long[4];

        QuarkusTransaction.requiringNew().run(() -> {
            RoleEntity ownerRole = roleRepository.findByCode(RoleConstants.RESTAURANT_OWNER).orElseThrow();
            RoleEntity custRole = roleRepository.findByCode(RoleConstants.CUSTOMER).orElseThrow();
            ServiceZoneEntity zone = userAccountRepository.getEntityManager()
                .createQuery("SELECT s FROM ServiceZoneEntity s", ServiceZoneEntity.class)
                .setMaxResults(1)
                .getSingleResult();

            UserAccountEntity owner = new UserAccountEntity();
            owner.setUuid(UUID.randomUUID().toString());
            owner.setEmail(ownerEmail);
            owner.setPhone(ownerPhone);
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

            UserAccountEntity customer = new UserAccountEntity();
            customer.setUuid(UUID.randomUUID().toString());
            customer.setEmail("p6cust-" + sfx + "@foodfly.test");
            customer.setPhone("95" + String.format("%08d", Math.abs((sfx + "c").hashCode()) % 100_000_000));
            customer.setPasswordHash(BcryptUtil.bcryptHash("Password@123"));
            customer.setStatus(UserStatus.ACTIVE);
            userAccountRepository.persist(customer);

            UserRoleEntity cur = new UserRoleEntity();
            cur.setUser(customer);
            cur.setRole(custRole);
            cur.setAssignedAt(Instant.now());
            userRoleRepository.persist(cur);

            RestaurantEntity rest = new RestaurantEntity();
            rest.setOwner(owner);
            rest.setServiceZone(zone);
            rest.setSlug("p6-rest-" + sfx);
            rest.setName("P6 Kitchen " + sfx);
            rest.setDescription("Phase 6 test kitchen");
            rest.setCuisineCategories("South Indian");
            rest.setAddressLine("10 Lattice Bridge Rd");
            rest.setLocality("Adyar");
            rest.setCity("Chennai");
            rest.setState("Tamil Nadu");
            rest.setPostalCode("600020");
            rest.setLatitude(new BigDecimal("13.0012000"));
            rest.setLongitude(new BigDecimal("80.2565000"));
            rest.setContactPhone("9876500001");
            rest.setContactEmail(ownerEmail);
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
            cat.setName("Biryani");
            cat.setDisplayOrder(1);
            cat.setActive(true);
            userAccountRepository.getEntityManager().persist(cat);
            userAccountRepository.getEntityManager().flush();

            FoodItemEntity food = new FoodItemEntity();
            food.setRestaurant(rest);
            food.setCategory(cat);
            food.setName("P6 Dum Biryani " + sfx);
            food.setDescription("Authentic biryani");
            food.setDietaryType(DietaryType.NON_VEG);
            food.setPrice(new BigDecimal("250.00"));
            food.setPrepTimeMinutes(20);
            food.setAvailable(true);
            userAccountRepository.getEntityManager().persist(food);
            userAccountRepository.getEntityManager().flush();

            InventoryItemEntity inv = new InventoryItemEntity();
            inv.setFoodItem(food);
            inv.setStockQuantity(stock);
            inv.setReservedQuantity(reserved);
            inv.setTrackInventory(true);
            inv.setLowStockThreshold(3);
            inventoryItemRepository.persist(inv);

            ids[0] = owner.getId();
            ids[1] = rest.getId();
            ids[2] = food.getId();
            ids[3] = customer.getId();
        });

        String token = given()
            .contentType(ContentType.JSON)
            .body(Map.of("email", ownerEmail, "password", "Password@123"))
            .when()
            .post("/api/v1/auth/login")
            .then()
            .statusCode(200)
            .extract()
            .path("data.accessToken");

        return new OwnerSetup(token, ids[0], ids[1], ids[2], ids[3]);
    }

    private long seedOrder(
        long customerId,
        long restaurantId,
        long foodId,
        OrderStatus orderStatus,
        PaymentStatus paymentStatus,
        BigDecimal totalAmount,
        int quantity
    ) {
        final long[] id = new long[1];
        QuarkusTransaction.requiringNew().run(() -> {
            UserAccountEntity customer = userAccountRepository.findById(customerId);
            RestaurantEntity rest = userAccountRepository.getEntityManager().find(RestaurantEntity.class, restaurantId);
            FoodItemEntity food = userAccountRepository.getEntityManager().find(FoodItemEntity.class, foodId);

            OrderEntity order = new OrderEntity();
            order.setOrderNumber("FF-P6-" + uniqueSuffix().toUpperCase());
            order.setUser(customer);
            order.setRestaurant(rest);
            order.setRestaurantNameSnapshot(rest.getName());
            order.setRestaurantLocalitySnapshot(rest.getLocality());
            order.setDeliveryRecipientName("Karthik");
            order.setDeliveryPhone("9876543210");
            order.setDeliveryAddressLine("10 Adyar, Chennai");
            order.setDeliveryAddressSnapshot("{}");
            order.setItemSubtotalAmount(totalAmount);
            order.setItemDiscountAmount(BigDecimal.ZERO);
            order.setCouponDiscountAmount(BigDecimal.ZERO);
            order.setDeliveryFeeAmount(BigDecimal.ZERO);
            order.setPackagingFeeAmount(BigDecimal.ZERO);
            order.setTaxAmount(BigDecimal.ZERO);
            order.setTaxBreakdownJson("[]");
            order.setTotalAmount(totalAmount);
            order.setOrderStatus(orderStatus);
            order.setPaymentStatus(paymentStatus);
            order.setIdempotencyKey("idem-" + uniqueSuffix());
            if (paymentStatus == PaymentStatus.CAPTURED) {
                order.setConfirmedAt(Instant.now());
            }
            orderRepository.persist(order);
            orderRepository.getEntityManager().flush();

            OrderItemEntity item = new OrderItemEntity();
            item.setOrder(order);
            item.setFoodItem(food);
            item.setFoodNameSnapshot(food.getName());
            item.setDietaryTypeSnapshot(food.getDietaryType());
            item.setUnitBasePrice(food.getPrice());
            item.setUnitCustomizationPrice(BigDecimal.ZERO);
            item.setUnitFinalPrice(food.getPrice());
            item.setQuantity(quantity);
            item.setLineTotal(totalAmount);
            orderItemRepository.persist(item);

            id[0] = order.getId();
        });
        return id[0];
    }

    @Test
    void testOwnerOrderLifecycleValidInvalidAndCrossOwnerRejection() {
        OwnerSetup ownerA = seedOwnerWithRestaurantAndFood(10, 0);
        OwnerSetup ownerB = seedOwnerWithRestaurantAndFood(10, 0);

        long confirmedOrderId = seedOrder(
            ownerA.customerId(),
            ownerA.restaurantId(),
            ownerA.foodId(),
            OrderStatus.CONFIRMED,
            PaymentStatus.CAPTURED,
            new BigDecimal("500.00"),
            2
        );
        long unpaidOrderId = seedOrder(
            ownerA.customerId(),
            ownerA.restaurantId(),
            ownerA.foodId(),
            OrderStatus.PLACED,
            PaymentStatus.CREATED,
            new BigDecimal("250.00"),
            1
        );

        // Cross-owner access rejected with 403
        given()
            .header("Authorization", "Bearer " + ownerB.token())
            .when()
            .get("/api/v1/owner/restaurants/" + ownerA.restaurantId() + "/orders")
            .then()
            .statusCode(403);

        given()
            .header("Authorization", "Bearer " + ownerB.token())
            .contentType(ContentType.JSON)
            .body(Map.of("targetStatus", "ACCEPTED"))
            .when()
            .patch("/api/v1/owner/restaurants/" + ownerA.restaurantId() + "/orders/" + confirmedOrderId + "/status")
            .then()
            .statusCode(403);

        // Invalid transition: CONFIRMED -> READY_FOR_PICKUP directly -> 409
        given()
            .header("Authorization", "Bearer " + ownerA.token())
            .contentType(ContentType.JSON)
            .body(Map.of("targetStatus", "READY_FOR_PICKUP"))
            .when()
            .patch("/api/v1/owner/restaurants/" + ownerA.restaurantId() + "/orders/" + confirmedOrderId + "/status")
            .then()
            .statusCode(409);

        // Unpaid order cannot be accepted -> 409
        given()
            .header("Authorization", "Bearer " + ownerA.token())
            .contentType(ContentType.JSON)
            .body(Map.of("targetStatus", "ACCEPTED"))
            .when()
            .patch("/api/v1/owner/restaurants/" + ownerA.restaurantId() + "/orders/" + unpaidOrderId + "/status")
            .then()
            .statusCode(409);

        // Valid transition chain: CONFIRMED -> ACCEPTED -> PREPARING -> READY_FOR_PICKUP
        given()
            .header("Authorization", "Bearer " + ownerA.token())
            .contentType(ContentType.JSON)
            .body(Map.of("targetStatus", "ACCEPTED", "notes", "Kitchen accepted"))
            .when()
            .patch("/api/v1/owner/restaurants/" + ownerA.restaurantId() + "/orders/" + confirmedOrderId + "/status")
            .then()
            .statusCode(200)
            .body("data.orderStatus", equalTo("ACCEPTED"))
            .body("data.acceptedAt", notNullValue())
            .body("data.statusHistory", hasSize(1));

        // Duplicate ACCEPTED -> 409
        given()
            .header("Authorization", "Bearer " + ownerA.token())
            .contentType(ContentType.JSON)
            .body(Map.of("targetStatus", "ACCEPTED"))
            .when()
            .patch("/api/v1/owner/restaurants/" + ownerA.restaurantId() + "/orders/" + confirmedOrderId + "/status")
            .then()
            .statusCode(409);

        // Owner cannot mark DELIVERED -> 403
        given()
            .header("Authorization", "Bearer " + ownerA.token())
            .contentType(ContentType.JSON)
            .body(Map.of("targetStatus", "DELIVERED"))
            .when()
            .patch("/api/v1/owner/restaurants/" + ownerA.restaurantId() + "/orders/" + confirmedOrderId + "/status")
            .then()
            .statusCode(403);

        given()
            .header("Authorization", "Bearer " + ownerA.token())
            .contentType(ContentType.JSON)
            .body(Map.of("targetStatus", "PREPARING"))
            .when()
            .patch("/api/v1/owner/restaurants/" + ownerA.restaurantId() + "/orders/" + confirmedOrderId + "/status")
            .then()
            .statusCode(200)
            .body("data.orderStatus", equalTo("PREPARING"));

        given()
            .header("Authorization", "Bearer " + ownerA.token())
            .contentType(ContentType.JSON)
            .body(Map.of("targetStatus", "READY_FOR_PICKUP"))
            .when()
            .patch("/api/v1/owner/restaurants/" + ownerA.restaurantId() + "/orders/" + confirmedOrderId + "/status")
            .then()
            .statusCode(200)
            .body("data.orderStatus", equalTo("READY_FOR_PICKUP"))
            .body("data.statusHistory", hasSize(3));
    }

    @Test
    void testOwnerInventoryReservedGuardAndAnalyticsCalculations() {
        OwnerSetup owner = seedOwnerWithRestaurantAndFood(5, 3);

        // Cannot reduce stock below reservedQuantity (3): 5 - 3 = 2 < 3 -> 400
        given()
            .header("Authorization", "Bearer " + owner.token())
            .contentType(ContentType.JSON)
            .body(Map.of("quantityDelta", -3, "notes", "Unsafe reduction"))
            .when()
            .post("/api/v1/owner/restaurants/" + owner.restaurantId() + "/foods/" + owner.foodId() + "/inventory/adjust")
            .then()
            .statusCode(400);

        // Updating threshold only (delta 0) succeeds
        given()
            .header("Authorization", "Bearer " + owner.token())
            .contentType(ContentType.JSON)
            .body(Map.of("quantityDelta", 0, "lowStockThreshold", 4))
            .when()
            .post("/api/v1/owner/restaurants/" + owner.restaurantId() + "/foods/" + owner.foodId() + "/inventory/adjust")
            .then()
            .statusCode(200)
            .body("data.lowStockThreshold", equalTo(4));

        // Seed 1 paid order (500.00), 1 unpaid order (250.00), 1 cancelled paid order (200.00)
        seedOrder(owner.customerId(), owner.restaurantId(), owner.foodId(), OrderStatus.ACCEPTED, PaymentStatus.CAPTURED, new BigDecimal("500.00"), 2);
        seedOrder(owner.customerId(), owner.restaurantId(), owner.foodId(), OrderStatus.PAYMENT_PENDING, PaymentStatus.CREATED, new BigDecimal("250.00"), 1);
        seedOrder(owner.customerId(), owner.restaurantId(), owner.foodId(), OrderStatus.CANCELLED, PaymentStatus.CAPTURED, new BigDecimal("200.00"), 1);

        // Analytics excludes unpaid & cancelled orders from revenue (only 500.00 counted)
        given()
            .header("Authorization", "Bearer " + owner.token())
            .when()
            .get("/api/v1/owner/restaurants/" + owner.restaurantId() + "/analytics")
            .then()
            .statusCode(200)
            .body("data.orderCount", equalTo(1))
            .body("data.cancelledOrders", equalTo(1))
            .body("data.dailySales", equalTo(500.00f))
            .body("data.averageOrderValue", equalTo(500.00f))
            .body("data.bestSellingFoods", hasSize(1));

        given()
            .header("Authorization", "Bearer " + owner.token())
            .when()
            .get("/api/v1/owner/restaurants/" + owner.restaurantId() + "/overview")
            .then()
            .statusCode(200)
            .body("data.acceptedOrders", equalTo(1))
            .body("data.cancelledOrders", equalTo(1))
            .body("data.todaysSales", equalTo(500.00f));
    }
}
