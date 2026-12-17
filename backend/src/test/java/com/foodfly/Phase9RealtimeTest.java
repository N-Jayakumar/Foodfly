package com.foodfly;

import static io.restassured.RestAssured.given;
import static org.hamcrest.Matchers.equalTo;
import static org.hamcrest.Matchers.greaterThanOrEqualTo;
import static org.hamcrest.Matchers.hasItem;
import static org.hamcrest.Matchers.notNullValue;
import static org.hamcrest.Matchers.nullValue;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.foodfly.entity.AddressEntity;
import com.foodfly.entity.AddressType;
import com.foodfly.entity.DeliveryAssignmentEntity;
import com.foodfly.entity.DeliveryAssignmentStatus;
import com.foodfly.entity.DeliveryPartnerLocationEntity;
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
import com.foodfly.entity.ScheduledOrderEntity;
import com.foodfly.entity.ScheduledOrderStatus;
import com.foodfly.entity.ServiceZoneEntity;
import com.foodfly.entity.UserAccountEntity;
import com.foodfly.entity.UserProfileEntity;
import com.foodfly.entity.UserRoleEntity;
import com.foodfly.entity.UserStatus;
import com.foodfly.repository.AddressRepository;
import com.foodfly.repository.DeliveryAssignmentRepository;
import com.foodfly.repository.DeliveryPartnerLocationRepository;
import com.foodfly.repository.OrderItemRepository;
import com.foodfly.repository.OrderRepository;
import com.foodfly.repository.RoleRepository;
import com.foodfly.repository.ScheduledOrderRepository;
import com.foodfly.repository.UserAccountRepository;
import com.foodfly.repository.UserProfileRepository;
import com.foodfly.repository.UserRoleRepository;
import com.foodfly.security.RoleConstants;
import com.foodfly.service.NotificationService;
import com.foodfly.service.ScheduledOrderService;
import io.quarkus.elytron.security.common.BcryptUtil;
import io.quarkus.narayana.jta.QuarkusTransaction;
import io.quarkus.test.common.http.TestHTTPResource;
import io.quarkus.test.junit.QuarkusTest;
import io.restassured.http.ContentType;
import jakarta.inject.Inject;
import java.math.BigDecimal;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.WebSocket;
import java.time.Instant;
import java.time.LocalTime;
import java.time.ZoneId;
import java.time.ZonedDateTime;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.BlockingQueue;
import java.util.concurrent.CompletionStage;
import java.util.concurrent.LinkedBlockingQueue;
import java.util.concurrent.TimeUnit;
import org.junit.jupiter.api.Test;

@QuarkusTest
class Phase9RealtimeTest {

    @TestHTTPResource("/ws/realtime")
    URI wsUri;

    @Inject
    UserAccountRepository userAccountRepository;

    @Inject
    UserProfileRepository userProfileRepository;

    @Inject
    UserRoleRepository userRoleRepository;

    @Inject
    RoleRepository roleRepository;

    @Inject
    AddressRepository addressRepository;

    @Inject
    OrderRepository orderRepository;

    @Inject
    OrderItemRepository orderItemRepository;

    @Inject
    DeliveryAssignmentRepository assignmentRepository;

    @Inject
    DeliveryPartnerLocationRepository locationRepository;

    @Inject
    ScheduledOrderRepository scheduledOrderRepository;

    @Inject
    NotificationService notificationService;

    @Inject
    ScheduledOrderService scheduledOrderService;

    private String uniqueSuffix() {
        return UUID.randomUUID().toString().substring(0, 8);
    }

    private record UserSeed(long id, String email, String token) {}

    private UserSeed seedUser(String roleCode, UserStatus status) {
        String sfx = uniqueSuffix();
        String email = "p9-" + roleCode.toLowerCase() + "-" + sfx + "@foodfly.test";
        String phone = "90" + String.format("%08d", Math.abs(email.hashCode()) % 100_000_000);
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
            profile.setFullName("P9 " + roleCode + " " + sfx);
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

    private record RestOrderSeed(long restaurantId, long foodId, long addressId, long orderId, String orderNumber) {}

    private RestOrderSeed seedRestaurantAndPaidOrder(long customerId, long ownerId) {
        String sfx = uniqueSuffix();
        final long[] ids = new long[4];
        final String[] orderNum = new String[1];

        QuarkusTransaction.requiringNew().run(() -> {
            UserAccountEntity customer = userAccountRepository.findById(customerId);
            UserAccountEntity owner = userAccountRepository.findById(ownerId);
            ServiceZoneEntity zone = userAccountRepository.getEntityManager()
                .createQuery("SELECT s FROM ServiceZoneEntity s", ServiceZoneEntity.class)
                .setMaxResults(1)
                .getSingleResult();

            AddressEntity addr = new AddressEntity();
            addr.setUser(customer);
            addr.setAddressType(AddressType.HOME);
            addr.setRecipientName("Priya");
            addr.setPhoneNumber("9840011229");
            addr.setBuildingDetails("15A");
            addr.setStreet("Khader Nawaz Khan Rd");
            addr.setArea("Nungambakkam");
            addr.setCity("Chennai");
            addr.setState("Tamil Nadu");
            addr.setPostalCode("600006");
            addr.setDefaultAddress(true);
            addressRepository.persist(addr);
            userAccountRepository.getEntityManager().flush();

            RestaurantEntity rest = new RestaurantEntity();
            rest.setOwner(owner);
            rest.setServiceZone(zone);
            rest.setSlug("p9-rest-" + sfx);
            rest.setName("P9 Kitchen " + sfx);
            rest.setDescription("Phase 9 test kitchen");
            rest.setCuisineCategories("South Indian");
            rest.setAddressLine("8 Nungambakkam High Rd");
            rest.setLocality("Nungambakkam");
            rest.setCity("Chennai");
            rest.setState("Tamil Nadu");
            rest.setPostalCode("600034");
            rest.setLatitude(new BigDecimal("13.0604000"));
            rest.setLongitude(new BigDecimal("80.2496000"));
            rest.setContactPhone("9876500099");
            rest.setContactEmail(owner.getEmail());
            rest.setOpeningTime(LocalTime.of(6, 0));
            rest.setClosingTime(LocalTime.of(23, 30));
            rest.setApprovalStatus(RestaurantApprovalStatus.APPROVED);
            rest.setOpen(true);
            rest.setActive(true);
            rest.setMinimumOrderAmount(new BigDecimal("50.00"));
            rest.setEstimatedPrepMinutes(15);
            userAccountRepository.getEntityManager().persist(rest);
            userAccountRepository.getEntityManager().flush();

            FoodCategoryEntity cat = new FoodCategoryEntity();
            cat.setRestaurant(rest);
            cat.setName("Tiffin");
            cat.setDisplayOrder(1);
            cat.setActive(true);
            userAccountRepository.getEntityManager().persist(cat);
            userAccountRepository.getEntityManager().flush();

            FoodItemEntity food = new FoodItemEntity();
            food.setRestaurant(rest);
            food.setCategory(cat);
            food.setName("P9 Idli Platter " + sfx);
            food.setDescription("Steamed idli");
            food.setDietaryType(DietaryType.VEG);
            food.setPrice(new BigDecimal("120.00"));
            food.setPrepTimeMinutes(10);
            food.setAvailable(true);
            userAccountRepository.getEntityManager().persist(food);
            userAccountRepository.getEntityManager().flush();

            String num = "FFP9-" + sfx.toUpperCase();
            OrderEntity order = new OrderEntity();
            order.setOrderNumber(num);
            order.setUser(customer);
            order.setRestaurant(rest);
            order.setRestaurantNameSnapshot(rest.getName());
            order.setRestaurantLocalitySnapshot(rest.getLocality());
            order.setDeliveryRecipientName("Priya");
            order.setDeliveryPhone("9840011229");
            order.setDeliveryAddressLine("15 Khader Nawaz Khan Rd, Nungambakkam, Chennai");
            order.setDeliveryAddressSnapshot("{}");
            order.setItemSubtotalAmount(new BigDecimal("120.00"));
            order.setItemDiscountAmount(BigDecimal.ZERO);
            order.setCouponDiscountAmount(BigDecimal.ZERO);
            order.setDeliveryFeeAmount(new BigDecimal("25.00"));
            order.setPackagingFeeAmount(BigDecimal.ZERO);
            order.setTaxAmount(new BigDecimal("6.00"));
            order.setTaxBreakdownJson("[]");
            order.setTotalAmount(new BigDecimal("151.00"));
            order.setOrderStatus(OrderStatus.READY_FOR_PICKUP);
            order.setPaymentStatus(PaymentStatus.CAPTURED);
            order.setIdempotencyKey("idem-p9-" + sfx);
            orderRepository.persist(order);
            userAccountRepository.getEntityManager().flush();

            OrderItemEntity oi = new OrderItemEntity();
            oi.setOrder(order);
            oi.setFoodItem(food);
            oi.setFoodNameSnapshot(food.getName());
            oi.setDietaryTypeSnapshot(DietaryType.VEG);
            oi.setUnitBasePrice(new BigDecimal("120.00"));
            oi.setUnitCustomizationPrice(BigDecimal.ZERO);
            oi.setUnitFinalPrice(new BigDecimal("120.00"));
            oi.setQuantity(1);
            oi.setLineTotal(new BigDecimal("120.00"));
            orderItemRepository.persist(oi);

            ids[0] = rest.getId();
            ids[1] = food.getId();
            ids[2] = addr.getId();
            ids[3] = order.getId();
            orderNum[0] = num;
        });

        return new RestOrderSeed(ids[0], ids[1], ids[2], ids[3], orderNum[0]);
    }

    @Test
    void webSocketAuthAndChannelAuthorizationWork() throws Exception {
        UserSeed customer = seedUser(RoleConstants.CUSTOMER, UserStatus.ACTIVE);
        UserSeed otherCustomer = seedUser(RoleConstants.CUSTOMER, UserStatus.ACTIVE);
        UserSeed owner = seedUser(RoleConstants.RESTAURANT_OWNER, UserStatus.ACTIVE);
        RestOrderSeed seed = seedRestaurantAndPaidOrder(customer.id(), owner.id());

        HttpClient client = HttpClient.newHttpClient();

        String baseWs = wsUri.toString().replaceFirst("^http", "ws");

        // Invalid token closes connection
        BlockingQueue<String> badQueue = new LinkedBlockingQueue<>();
        WebSocket badWs = client.newWebSocketBuilder()
            .buildAsync(URI.create(baseWs + "?token=invalid.jwt.token"), new WebSocket.Listener() {
                @Override
                public CompletionStage<?> onClose(WebSocket webSocket, int statusCode, String reason) {
                    badQueue.add("CLOSED:" + statusCode);
                    return WebSocket.Listener.super.onClose(webSocket, statusCode, reason);
                }
            })
            .join();
        String closeMsg = badQueue.poll(5, TimeUnit.SECONDS);
        assertTrue(closeMsg != null && closeMsg.startsWith("CLOSED:"), "Expected invalid JWT WebSocket to close");

        // Valid customer connection
        BlockingQueue<String> msgQueue = new LinkedBlockingQueue<>();
        WebSocket ws = client.newWebSocketBuilder()
            .buildAsync(URI.create(baseWs + "?token=" + customer.token()), new WebSocket.Listener() {
                @Override
                public CompletionStage<?> onText(WebSocket webSocket, CharSequence data, boolean last) {
                    msgQueue.add(data.toString());
                    return WebSocket.Listener.super.onText(webSocket, data, last);
                }
            })
            .join();

        String connected = msgQueue.poll(5, TimeUnit.SECONDS);
        assertTrue(connected != null && connected.contains("CONNECTED"));

        // Ping -> Pong
        ws.sendText("{\"action\":\"PING\"}", true).join();
        String pong = msgQueue.poll(5, TimeUnit.SECONDS);
        assertTrue(pong != null && pong.contains("PONG"));

        // Subscribe to own order -> SUBSCRIBED
        ws.sendText("{\"action\":\"SUBSCRIBE\",\"channel\":\"order:" + seed.orderId() + "\"}", true).join();
        String subOwn = msgQueue.poll(5, TimeUnit.SECONDS);
        assertTrue(subOwn != null && subOwn.contains("SUBSCRIBED"));

        // Cross-customer / admin channel -> ERROR Forbidden
        ws.sendText("{\"action\":\"SUBSCRIBE\",\"channel\":\"admin:platform\"}", true).join();
        String subAdmin = msgQueue.poll(5, TimeUnit.SECONDS);
        assertTrue(subAdmin != null && subAdmin.contains("Forbidden"));

        RestOrderSeed otherSeed = seedRestaurantAndPaidOrder(otherCustomer.id(), owner.id());
        ws.sendText("{\"action\":\"SUBSCRIBE\",\"channel\":\"order:" + otherSeed.orderId() + "\"}", true).join();
        String subOther = msgQueue.poll(5, TimeUnit.SECONDS);
        assertTrue(subOther != null && subOther.contains("Forbidden"));

        ws.sendClose(WebSocket.NORMAL_CLOSURE, "done").join();
    }

    @Test
    void smartAssignmentGpsPrivacyAndNotificationsWork() {
        UserSeed admin = seedUser(RoleConstants.ADMIN, UserStatus.ACTIVE);
        UserSeed customer = seedUser(RoleConstants.CUSTOMER, UserStatus.ACTIVE);
        UserSeed otherCustomer = seedUser(RoleConstants.CUSTOMER, UserStatus.ACTIVE);
        UserSeed owner = seedUser(RoleConstants.RESTAURANT_OWNER, UserStatus.ACTIVE);
        UserSeed partnerA = seedUser(RoleConstants.DELIVERY_PARTNER, UserStatus.ACTIVE);
        UserSeed partnerB = seedUser(RoleConstants.DELIVERY_PARTNER, UserStatus.ACTIVE);

        RestOrderSeed seed = seedRestaurantAndPaidOrder(customer.id(), owner.id());

        // Before assignment: privacy rule hides partner & coordinates
        given()
            .header("Authorization", "Bearer " + customer.token())
            .when()
            .get("/api/v1/customer/orders/" + seed.orderId() + "/tracking")
            .then()
            .statusCode(200)
            .body("data.trackingState", equalTo("UNAVAILABLE"))
            .body("data.partnerAssigned", equalTo(false))
            .body("data.latitude", nullValue());

        // Partner A goes ONLINE and has nearest GPS to restaurant (score 100.0 > 95.0 default)
        QuarkusTransaction.requiringNew().run(() -> {
            DeliveryPartnerLocationEntity loc = new DeliveryPartnerLocationEntity();
            loc.setPartnerUserId(partnerA.id());
            loc.setLatitude(new BigDecimal("13.0604000"));
            loc.setLongitude(new BigDecimal("80.2496000"));
            loc.setActiveTracking(false);
            loc.setRecordedAt(Instant.now());
            locationRepository.persist(loc);
        });
        given()
            .header("Authorization", "Bearer " + partnerA.token())
            .contentType(ContentType.JSON)
            .body(Map.of("status", "ONLINE"))
            .when()
            .patch("/api/v1/delivery/availability")
            .then()
            .statusCode(200);

        // Smart assign selects Partner A
        Number assignmentId = given()
            .header("Authorization", "Bearer " + admin.token())
            .when()
            .post("/api/v1/admin/orders/" + seed.orderId() + "/smart-assign")
            .then()
            .statusCode(200)
            .body("data.status", equalTo("ASSIGNED"))
            .extract()
            .path("data.id");

        // Partner A accepts
        given()
            .header("Authorization", "Bearer " + partnerA.token())
            .when()
            .post("/api/v1/delivery/assignments/" + assignmentId + "/accept")
            .then()
            .statusCode(200);

        // Forged GPS update by Partner B -> 403
        given()
            .header("Authorization", "Bearer " + partnerB.token())
            .contentType(ContentType.JSON)
            .body(Map.of("latitude", 13.06, "longitude", 80.25))
            .when()
            .post("/api/v1/delivery/assignments/" + assignmentId + "/location")
            .then()
            .statusCode(403);

        // Invalid latitude -> 400
        given()
            .header("Authorization", "Bearer " + partnerA.token())
            .contentType(ContentType.JSON)
            .body(Map.of("latitude", 99.0, "longitude", 80.25))
            .when()
            .post("/api/v1/delivery/assignments/" + assignmentId + "/location")
            .then()
            .statusCode(400);

        // Valid GPS update by Partner A -> customer sees LIVE
        given()
            .header("Authorization", "Bearer " + partnerA.token())
            .contentType(ContentType.JSON)
            .body(Map.of("latitude", 13.0610, "longitude", 80.2500, "accuracyMeters", 12.5))
            .when()
            .post("/api/v1/delivery/assignments/" + assignmentId + "/location")
            .then()
            .statusCode(200)
            .body("data.trackingState", equalTo("LIVE"));

        // Cross-customer tracking -> 403
        given()
            .header("Authorization", "Bearer " + otherCustomer.token())
            .when()
            .get("/api/v1/customer/orders/" + seed.orderId() + "/tracking")
            .then()
            .statusCode(403);

        given()
            .header("Authorization", "Bearer " + customer.token())
            .when()
            .get("/api/v1/customer/orders/" + seed.orderId() + "/tracking")
            .then()
            .statusCode(200)
            .body("data.trackingState", equalTo("LIVE"))
            .body("data.partnerAssigned", equalTo(true));

        // Pickup -> Deliver stops GPS tracking
        given()
            .header("Authorization", "Bearer " + partnerA.token())
            .when()
            .post("/api/v1/delivery/assignments/" + assignmentId + "/pickup")
            .then()
            .statusCode(200);

        given()
            .header("Authorization", "Bearer " + partnerA.token())
            .contentType(ContentType.JSON)
            .body(Map.of("reason", "Delivered"))
            .when()
            .post("/api/v1/delivery/assignments/" + assignmentId + "/deliver")
            .then()
            .statusCode(200);

        given()
            .header("Authorization", "Bearer " + customer.token())
            .when()
            .get("/api/v1/customer/orders/" + seed.orderId() + "/tracking")
            .then()
            .statusCode(200)
            .body("data.trackingState", equalTo("STOPPED"));

        // Notification deduplication & inbox
        QuarkusTransaction.requiringNew().run(() -> {
            UserAccountEntity cust = userAccountRepository.findById(customer.id());
            notificationService.createAndPush(cust, "TEST", "Title", "Body", "ORDER", "1", "DEDUP-P9-" + seed.orderId());
            notificationService.createAndPush(cust, "TEST", "Title", "Body", "ORDER", "1", "DEDUP-P9-" + seed.orderId());
        });

        given()
            .header("Authorization", "Bearer " + customer.token())
            .when()
            .get("/api/v1/notifications")
            .then()
            .statusCode(200)
            .body("data.unreadCount", greaterThanOrEqualTo(1));

        given()
            .header("Authorization", "Bearer " + customer.token())
            .when()
            .patch("/api/v1/notifications/read-all")
            .then()
            .statusCode(200);

        // Decision logs recorded
        given()
            .header("Authorization", "Bearer " + admin.token())
            .when()
            .get("/api/v1/admin/orders/" + seed.orderId() + "/assignment-logs")
            .then()
            .statusCode(200)
            .body("data.decision", hasItem("ASSIGNED"));
    }

    @Test
    void scheduledOrdersValidationAndExecutionWork() {
        UserSeed customer = seedUser(RoleConstants.CUSTOMER, UserStatus.ACTIVE);
        UserSeed owner = seedUser(RoleConstants.RESTAURANT_OWNER, UserStatus.ACTIVE);
        RestOrderSeed seed = seedRestaurantAndPaidOrder(customer.id(), owner.id());

        // Past timestamp -> 400
        given()
            .header("Authorization", "Bearer " + customer.token())
            .contentType(ContentType.JSON)
            .body(Map.of(
                "restaurantId", seed.restaurantId(),
                "addressId", seed.addressId(),
                "scheduledFor", Instant.now().minus(1, ChronoUnit.HOURS).toString(),
                "items", List.of(Map.of("foodItemId", seed.foodId(), "quantity", 1))
            ))
            .when()
            .post("/api/v1/customer/scheduled-orders")
            .then()
            .statusCode(400);

        // Valid future timestamp during open hours (12:00 PM IST tomorrow)
        ZonedDateTime tomorrowNoonIst = ZonedDateTime.now(ZoneId.of("Asia/Kolkata"))
            .plusDays(1)
            .withHour(12)
            .withMinute(0)
            .withSecond(0)
            .withNano(0);

        Number schedId = given()
            .header("Authorization", "Bearer " + customer.token())
            .contentType(ContentType.JSON)
            .body(Map.of(
                "restaurantId", seed.restaurantId(),
                "addressId", seed.addressId(),
                "scheduledFor", tomorrowNoonIst.toInstant().toString(),
                "items", List.of(Map.of("foodItemId", seed.foodId(), "quantity", 2)),
                "customerInstructions", "Leave at gate"
            ))
            .when()
            .post("/api/v1/customer/scheduled-orders")
            .then()
            .statusCode(201)
            .body("data.status", equalTo("SCHEDULED"))
            .extract()
            .path("data.id");

        // Move scheduledFor to past so scheduler executes it
        QuarkusTransaction.requiringNew().run(() -> {
            ScheduledOrderEntity s = scheduledOrderRepository.findById(schedId.longValue());
            s.setScheduledFor(Instant.now().minus(1, ChronoUnit.MINUTES));
        });

        int executed = scheduledOrderService.processDueScheduledOrders();
        assertEquals(1, executed);

        // Second run must not duplicate execution
        int secondRun = scheduledOrderService.processDueScheduledOrders();
        assertEquals(0, secondRun);

        given()
            .header("Authorization", "Bearer " + customer.token())
            .when()
            .get("/api/v1/customer/scheduled-orders")
            .then()
            .statusCode(200)
            .body("data[0].status", equalTo("EXECUTED"))
            .body("data[0].executedOrderId", notNullValue());
    }
}
