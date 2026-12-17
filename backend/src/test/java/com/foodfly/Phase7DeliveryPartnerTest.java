package com.foodfly;

import static io.restassured.RestAssured.given;
import static org.hamcrest.Matchers.equalTo;
import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.notNullValue;
import static org.hamcrest.Matchers.nullValue;

import com.foodfly.entity.DeliveryAssignmentEntity;
import com.foodfly.entity.DeliveryAssignmentStatus;
import com.foodfly.entity.DeliveryAvailabilityStatus;
import com.foodfly.entity.DietaryType;
import com.foodfly.entity.FoodCategoryEntity;
import com.foodfly.entity.FoodItemEntity;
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
import com.foodfly.repository.DeliveryAssignmentRepository;
import com.foodfly.repository.DeliveryEarningRepository;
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
import java.time.temporal.ChronoUnit;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.Test;

@QuarkusTest
class Phase7DeliveryPartnerTest {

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
    DeliveryAssignmentRepository assignmentRepository;

    @Inject
    DeliveryEarningRepository earningRepository;

    private String uniqueSuffix() {
        return UUID.randomUUID().toString().substring(0, 8);
    }

    private record PartnerSetup(String token, long partnerId, String email) {}

    private PartnerSetup seedDeliveryPartner(UserStatus status) {
        String sfx = uniqueSuffix();
        String email = "p7partner-" + sfx + "@foodfly.test";
        String phone = "97" + String.format("%08d", Math.abs(sfx.hashCode()) % 100_000_000);
        final long[] idHolder = new long[1];

        QuarkusTransaction.requiringNew().run(() -> {
            RoleEntity dpRole = roleRepository.findByCode(RoleConstants.DELIVERY_PARTNER).orElseThrow();
            UserAccountEntity partner = new UserAccountEntity();
            partner.setUuid(UUID.randomUUID().toString());
            partner.setEmail(email);
            partner.setPhone(phone);
            partner.setPasswordHash(BcryptUtil.bcryptHash("Password@123"));
            partner.setStatus(status);
            userAccountRepository.persist(partner);

            UserProfileEntity profile = new UserProfileEntity();
            profile.setUser(partner);
            profile.setFullName("Partner " + sfx);
            profile.setVehicleType("Scooter");
            profile.setVehicleNumber("TN09XY" + sfx.substring(0, 4).toUpperCase());
            profile.setDrivingLicenseNumber("TN09DL" + sfx.toUpperCase());
            userProfileRepository.persist(profile);

            UserRoleEntity ur = new UserRoleEntity();
            ur.setUser(partner);
            ur.setRole(dpRole);
            ur.setAssignedAt(Instant.now());
            userRoleRepository.persist(ur);

            userAccountRepository.getEntityManager().flush();
            idHolder[0] = partner.getId();
        });

        String token = loginForToken(email, "Password@123");
        return new PartnerSetup(token, idHolder[0], email);
    }

    private String seedCustomerToken() {
        String sfx = uniqueSuffix();
        String email = "p7cust-" + sfx + "@foodfly.test";
        String phone = "94" + String.format("%08d", Math.abs(sfx.hashCode()) % 100_000_000);
        QuarkusTransaction.requiringNew().run(() -> {
            RoleEntity custRole = roleRepository.findByCode(RoleConstants.CUSTOMER).orElseThrow();
            UserAccountEntity customer = new UserAccountEntity();
            customer.setUuid(UUID.randomUUID().toString());
            customer.setEmail(email);
            customer.setPhone(phone);
            customer.setPasswordHash(BcryptUtil.bcryptHash("Password@123"));
            customer.setStatus(UserStatus.ACTIVE);
            userAccountRepository.persist(customer);

            UserRoleEntity ur = new UserRoleEntity();
            ur.setUser(customer);
            ur.setRole(custRole);
            ur.setAssignedAt(Instant.now());
            userRoleRepository.persist(ur);
        });
        return loginForToken(email, "Password@123");
    }

    private record SeededAssignment(long orderId, String orderNumber, long assignmentId) {}

    private SeededAssignment seedPaidOrderAndAssignment(
        OrderStatus orderStatus,
        Long assignedPartnerId,
        Instant expiresAt,
        BigDecimal payout
    ) {
        String sfx = uniqueSuffix();
        final long[] ids = new long[2];
        final String[] orderNumHolder = new String[1];

        QuarkusTransaction.requiringNew().run(() -> {
            RoleEntity ownerRole = roleRepository.findByCode(RoleConstants.RESTAURANT_OWNER).orElseThrow();
            RoleEntity custRole = roleRepository.findByCode(RoleConstants.CUSTOMER).orElseThrow();
            ServiceZoneEntity zone = userAccountRepository.getEntityManager()
                .createQuery("SELECT s FROM ServiceZoneEntity s", ServiceZoneEntity.class)
                .setMaxResults(1)
                .getSingleResult();

            UserAccountEntity owner = new UserAccountEntity();
            owner.setUuid(UUID.randomUUID().toString());
            owner.setEmail("p7own-" + sfx + "@foodfly.test");
            owner.setPhone("93" + String.format("%08d", Math.abs((sfx + "o").hashCode()) % 100_000_000));
            owner.setPasswordHash(BcryptUtil.bcryptHash("Password@123"));
            owner.setStatus(UserStatus.ACTIVE);
            userAccountRepository.persist(owner);

            UserRoleEntity our = new UserRoleEntity();
            our.setUser(owner);
            our.setRole(ownerRole);
            our.setAssignedAt(Instant.now());
            userRoleRepository.persist(our);

            UserAccountEntity customer = new UserAccountEntity();
            customer.setUuid(UUID.randomUUID().toString());
            customer.setEmail("p7ocust-" + sfx + "@foodfly.test");
            customer.setPhone("92" + String.format("%08d", Math.abs((sfx + "c").hashCode()) % 100_000_000));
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
            rest.setSlug("p7-rest-" + sfx);
            rest.setName("P7 Kitchen " + sfx);
            rest.setDescription("Phase 7 test kitchen");
            rest.setCuisineCategories("South Indian");
            rest.setAddressLine("42 Cathedral Rd");
            rest.setLocality("Gopalapuram");
            rest.setCity("Chennai");
            rest.setState("Tamil Nadu");
            rest.setPostalCode("600086");
            rest.setLatitude(new BigDecimal("13.0489000"));
            rest.setLongitude(new BigDecimal("80.2586000"));
            rest.setContactPhone("9876500009");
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
            cat.setName("Mains");
            cat.setDisplayOrder(1);
            cat.setActive(true);
            userAccountRepository.getEntityManager().persist(cat);
            userAccountRepository.getEntityManager().flush();

            FoodItemEntity food = new FoodItemEntity();
            food.setRestaurant(rest);
            food.setCategory(cat);
            food.setName("P7 Masala Dosa " + sfx);
            food.setDescription("Crispy dosa");
            food.setDietaryType(DietaryType.VEG);
            food.setPrice(new BigDecimal("150.00"));
            food.setPrepTimeMinutes(15);
            food.setAvailable(true);
            userAccountRepository.getEntityManager().persist(food);
            userAccountRepository.getEntityManager().flush();

            String orderNumber = "FFP7-" + sfx.toUpperCase();
            OrderEntity order = new OrderEntity();
            order.setOrderNumber(orderNumber);
            order.setUser(customer);
            order.setRestaurant(rest);
            order.setRestaurantNameSnapshot(rest.getName());
            order.setRestaurantLocalitySnapshot(rest.getLocality());
            order.setOrderStatus(orderStatus);
            order.setPaymentStatus(PaymentStatus.CAPTURED);
            order.setItemSubtotalAmount(new BigDecimal("300.00"));
            order.setItemDiscountAmount(BigDecimal.ZERO);
            order.setCouponDiscountAmount(BigDecimal.ZERO);
            order.setDeliveryFeeAmount(new BigDecimal("30.00"));
            order.setPackagingFeeAmount(BigDecimal.ZERO);
            order.setTaxAmount(new BigDecimal("15.00"));
            order.setTaxBreakdownJson("[]");
            order.setTotalAmount(new BigDecimal("345.00"));
            order.setDeliveryRecipientName("Karthik Subramanian");
            order.setDeliveryPhone("9840011223");
            order.setDeliveryAddressLine("18 Boat Club Rd, RA Puram, Chennai 600028");
            order.setDeliveryAddressSnapshot("{}");
            order.setCustomerInstructions("Ring bell twice");
            order.setIdempotencyKey("idem-p7-" + sfx);
            order.setConfirmedAt(Instant.now());
            orderRepository.persist(order);
            userAccountRepository.getEntityManager().flush();

            OrderItemEntity oi = new OrderItemEntity();
            oi.setOrder(order);
            oi.setFoodItem(food);
            oi.setFoodNameSnapshot(food.getName());
            oi.setDietaryTypeSnapshot(DietaryType.VEG);
            oi.setUnitBasePrice(new BigDecimal("150.00"));
            oi.setUnitCustomizationPrice(BigDecimal.ZERO);
            oi.setUnitFinalPrice(new BigDecimal("150.00"));
            oi.setQuantity(2);
            oi.setLineTotal(new BigDecimal("300.00"));
            orderItemRepository.persist(oi);

            DeliveryAssignmentEntity assignment = new DeliveryAssignmentEntity();
            assignment.setOrder(order);
            if (assignedPartnerId != null) {
                assignment.setDeliveryPartner(userAccountRepository.findById(assignedPartnerId));
            }
            assignment.setStatus(DeliveryAssignmentStatus.ASSIGNED);
            assignment.setEstimatedPayoutAmount(payout);
            assignment.setEstimatedMinutes(22);
            assignment.setExpiresAt(expiresAt);
            assignmentRepository.persist(assignment);
            userAccountRepository.getEntityManager().flush();

            ids[0] = order.getId();
            ids[1] = assignment.getId();
            orderNumHolder[0] = orderNumber;
        });

        return new SeededAssignment(ids[0], orderNumHolder[0], ids[1]);
    }

    private String loginForToken(String email, String password) {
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

    @Test
    void pendingPartnerAndNonPartnerAreBlockedFromDeliveryOperations() {
        PartnerSetup pendingPartner = seedDeliveryPartner(UserStatus.PENDING_APPROVAL);
        String customerToken = seedCustomerToken();

        given()
            .header("Authorization", "Bearer " + pendingPartner.token())
            .when()
            .get("/api/v1/delivery/dashboard")
            .then()
            .statusCode(403);

        given()
            .header("Authorization", "Bearer " + pendingPartner.token())
            .contentType(ContentType.JSON)
            .body(Map.of("status", "ONLINE"))
            .when()
            .patch("/api/v1/delivery/availability")
            .then()
            .statusCode(403);

        given()
            .header("Authorization", "Bearer " + customerToken)
            .when()
            .get("/api/v1/delivery/dashboard")
            .then()
            .statusCode(403);
    }

    @Test
    void customerDetailsMaskedBeforeAcceptAndVisibleAfterAcceptPlusConcurrentAcceptBlocked() {
        PartnerSetup partnerA = seedDeliveryPartner(UserStatus.ACTIVE);
        PartnerSetup partnerB = seedDeliveryPartner(UserStatus.ACTIVE);
        SeededAssignment seeded = seedPaidOrderAndAssignment(
            OrderStatus.READY_FOR_PICKUP,
            null,
            Instant.now().plus(15, ChronoUnit.MINUTES),
            new BigDecimal("45.00")
        );

        // Partner A goes ONLINE
        given()
            .header("Authorization", "Bearer " + partnerA.token())
            .contentType(ContentType.JSON)
            .body(Map.of("status", "ONLINE"))
            .when()
            .patch("/api/v1/delivery/availability")
            .then()
            .statusCode(200)
            .body("data.availabilityStatus", equalTo("ONLINE"));

        // Before acceptance: customer PII is masked
        given()
            .header("Authorization", "Bearer " + partnerA.token())
            .when()
            .get("/api/v1/delivery/assignments")
            .then()
            .statusCode(200)
            .body("data.find { it.id == " + seeded.assignmentId() + " }.customerRecipientName", equalTo("Hidden until accepted"))
            .body("data.find { it.id == " + seeded.assignmentId() + " }.customerPhone", equalTo("Hidden"))
            .body("data.find { it.id == " + seeded.assignmentId() + " }.customerDeliveryAddress", equalTo("Hidden until accepted"));

        // Partner A accepts -> customer details revealed & status ACCEPTED
        given()
            .header("Authorization", "Bearer " + partnerA.token())
            .when()
            .post("/api/v1/delivery/assignments/" + seeded.assignmentId() + "/accept")
            .then()
            .statusCode(200)
            .body("data.status", equalTo("ACCEPTED"))
            .body("data.customerRecipientName", equalTo("Karthik Subramanian"))
            .body("data.customerPhone", equalTo("9840011223"))
            .body("data.customerDeliveryAddress", equalTo("18 Boat Club Rd, RA Puram, Chennai 600028"))
            .body("data.items", hasSize(1));

        // Partner B attempts concurrent/second accept -> 409 CONFLICT
        given()
            .header("Authorization", "Bearer " + partnerB.token())
            .contentType(ContentType.JSON)
            .body(Map.of("status", "ONLINE"))
            .when()
            .patch("/api/v1/delivery/availability")
            .then()
            .statusCode(200);

        given()
            .header("Authorization", "Bearer " + partnerB.token())
            .when()
            .post("/api/v1/delivery/assignments/" + seeded.assignmentId() + "/accept")
            .then()
            .statusCode(409);

        // Partner B cannot pickup Partner A's accepted assignment -> 403 FORBIDDEN
        given()
            .header("Authorization", "Bearer " + partnerB.token())
            .when()
            .post("/api/v1/delivery/assignments/" + seeded.assignmentId() + "/pickup")
            .then()
            .statusCode(403);

        // Partner A cannot go OFFLINE while having an active delivery -> 409 CONFLICT
        given()
            .header("Authorization", "Bearer " + partnerA.token())
            .contentType(ContentType.JSON)
            .body(Map.of("status", "OFFLINE"))
            .when()
            .patch("/api/v1/delivery/availability")
            .then()
            .statusCode(409);
    }

    @Test
    void fullDeliveryLifecycleGuardsAndEarningsLedger() {
        PartnerSetup partner = seedDeliveryPartner(UserStatus.ACTIVE);
        SeededAssignment seeded = seedPaidOrderAndAssignment(
            OrderStatus.PREPARING,
            partner.partnerId(),
            Instant.now().plus(20, ChronoUnit.MINUTES),
            new BigDecimal("52.50")
        );

        // Partner goes ONLINE and accepts
        given()
            .header("Authorization", "Bearer " + partner.token())
            .contentType(ContentType.JSON)
            .body(Map.of("status", "ONLINE"))
            .when()
            .patch("/api/v1/delivery/availability")
            .then()
            .statusCode(200);

        given()
            .header("Authorization", "Bearer " + partner.token())
            .when()
            .post("/api/v1/delivery/assignments/" + seeded.assignmentId() + "/accept")
            .then()
            .statusCode(200)
            .body("data.status", equalTo("ACCEPTED"));

        // Pickup blocked while order is still PREPARING -> 409
        given()
            .header("Authorization", "Bearer " + partner.token())
            .when()
            .post("/api/v1/delivery/assignments/" + seeded.assignmentId() + "/pickup")
            .then()
            .statusCode(409);

        // Deliver blocked before PICKED_UP -> 409
        given()
            .header("Authorization", "Bearer " + partner.token())
            .contentType(ContentType.JSON)
            .body(Map.of("reason", "Attempted early"))
            .when()
            .post("/api/v1/delivery/assignments/" + seeded.assignmentId() + "/deliver")
            .then()
            .statusCode(409);

        // Restaurant marks order READY_FOR_PICKUP
        QuarkusTransaction.requiringNew().run(() -> {
            OrderEntity order = orderRepository.findById(seeded.orderId());
            order.setOrderStatus(OrderStatus.READY_FOR_PICKUP);
        });

        // Now pickup succeeds -> assignment PICKED_UP, order OUT_FOR_DELIVERY
        given()
            .header("Authorization", "Bearer " + partner.token())
            .when()
            .post("/api/v1/delivery/assignments/" + seeded.assignmentId() + "/pickup")
            .then()
            .statusCode(200)
            .body("data.status", equalTo("PICKED_UP"))
            .body("data.orderStatus", equalTo("OUT_FOR_DELIVERY"))
            .body("data.pickedUpAt", notNullValue());

        // Deliver succeeds -> assignment DELIVERED, order DELIVERED, earning credited
        given()
            .header("Authorization", "Bearer " + partner.token())
            .contentType(ContentType.JSON)
            .body(Map.of("reason", "Handed to customer"))
            .when()
            .post("/api/v1/delivery/assignments/" + seeded.assignmentId() + "/deliver")
            .then()
            .statusCode(200)
            .body("data.status", equalTo("DELIVERED"))
            .body("data.orderStatus", equalTo("DELIVERED"))
            .body("data.deliveredAt", notNullValue());

        // Duplicate deliver blocked -> 409
        given()
            .header("Authorization", "Bearer " + partner.token())
            .contentType(ContentType.JSON)
            .body(Map.of("reason", "Duplicate"))
            .when()
            .post("/api/v1/delivery/assignments/" + seeded.assignmentId() + "/deliver")
            .then()
            .statusCode(409);

        // Dashboard shows 1 completed, 0 active, todaysEarnings = 52.50, availability restored to ONLINE
        given()
            .header("Authorization", "Bearer " + partner.token())
            .when()
            .get("/api/v1/delivery/dashboard")
            .then()
            .statusCode(200)
            .body("data.availabilityStatus", equalTo("ONLINE"))
            .body("data.completedDeliveriesCount", equalTo(1))
            .body("data.activeDeliveriesCount", equalTo(0))
            .body("data.activeAssignment", nullValue())
            .body("data.todaysEarnings", equalTo(52.5F))
            .body("data.totalEarnings", equalTo(52.5F));

        // History contains the delivered order
        given()
            .header("Authorization", "Bearer " + partner.token())
            .when()
            .get("/api/v1/delivery/history")
            .then()
            .statusCode(200)
            .body("data", hasSize(1))
            .body("data[0].orderNumber", equalTo(seeded.orderNumber()))
            .body("data[0].status", equalTo("DELIVERED"));

        // Earnings ledger shows 52.50 across daily/weekly/monthly/total and 1 transaction
        given()
            .header("Authorization", "Bearer " + partner.token())
            .when()
            .get("/api/v1/delivery/earnings")
            .then()
            .statusCode(200)
            .body("data.dailyEarnings", equalTo(52.5F))
            .body("data.weeklyEarnings", equalTo(52.5F))
            .body("data.monthlyEarnings", equalTo(52.5F))
            .body("data.totalEarnings", equalTo(52.5F))
            .body("data.completedDeliveriesCount", equalTo(1))
            .body("data.transactions", hasSize(1));
    }

    @Test
    void expiredAssignmentCannotBeAccepted() {
        PartnerSetup partner = seedDeliveryPartner(UserStatus.ACTIVE);
        SeededAssignment expired = seedPaidOrderAndAssignment(
            OrderStatus.READY_FOR_PICKUP,
            partner.partnerId(),
            Instant.now().minus(5, ChronoUnit.MINUTES),
            new BigDecimal("40.00")
        );

        given()
            .header("Authorization", "Bearer " + partner.token())
            .contentType(ContentType.JSON)
            .body(Map.of("status", "ONLINE"))
            .when()
            .patch("/api/v1/delivery/availability")
            .then()
            .statusCode(200);

        given()
            .header("Authorization", "Bearer " + partner.token())
            .when()
            .post("/api/v1/delivery/assignments/" + expired.assignmentId() + "/accept")
            .then()
            .statusCode(409);
    }
}
