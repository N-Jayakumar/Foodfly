package com.foodfly;

import static io.restassured.RestAssured.given;
import static org.hamcrest.Matchers.equalTo;
import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.notNullValue;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;

import com.foodfly.entity.OrderEntity;
import com.foodfly.entity.OrderStatus;
import com.foodfly.entity.PaymentEntity;
import com.foodfly.entity.PaymentMethod;
import com.foodfly.entity.PaymentStatus;
import com.foodfly.entity.RefundRequestEntity;
import com.foodfly.entity.RefundStatus;
import com.foodfly.repository.OrderRepository;
import com.foodfly.repository.PaymentRepository;
import com.foodfly.repository.RefundRequestRepository;
import io.quarkus.narayana.jta.QuarkusTransaction;
import io.quarkus.test.junit.QuarkusTest;
import io.restassured.http.ContentType;
import jakarta.inject.Inject;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.Test;

@QuarkusTest
class Phase4ReorderCancelTest {

    @Inject
    OrderRepository orderRepository;

    @Inject
    PaymentRepository paymentRepository;

    @Inject
    RefundRequestRepository refundRequestRepository;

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

    private String registerAndLoginCustomer(String prefix) {
        String email = prefix + "." + UUID.randomUUID().toString().substring(0, 8) + "@foodfly.test";
        given()
            .contentType(ContentType.JSON)
            .body(Map.of(
                "fullName", "Phase4 Tester",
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
                "recipientName", "Phase4 Tester",
                "phoneNumber", "9876543210",
                "buildingDetails", "Flat 10A",
                "street", "Adyar Main Rd",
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

    @Test
    void codOrderCancellationPreventsDuplicatesAndPreservesPendingPayment() {
        String token = registerAndLoginCustomer("p4.cod.cancel");
        String otherToken = registerAndLoginCustomer("p4.other");
        Long addrId = createAddress(token);
        Map<String, Object> food = findFirstOrderableFood();

        given()
            .header("Authorization", "Bearer " + token)
            .contentType(ContentType.JSON)
            .body(Map.of("foodItemId", food.get("foodId"), "quantity", 1, "selectedOptionIds", food.get("optionIds")))
        .when()
            .post("/api/v1/customer/cart/items")
        .then()
            .statusCode(200);

        Number orderIdNum = given()
            .header("Authorization", "Bearer " + token)
            .contentType(ContentType.JSON)
            .body(Map.of(
                "addressId", addrId,
                "idempotencyKey", "p4-cod-" + UUID.randomUUID()
            ))
        .when()
            .post("/api/v1/customer/orders/cod")
        .then()
            .statusCode(201)
            .body("data.paymentMethod", equalTo("COD"))
            .body("data.paymentStatus", equalTo("PENDING"))
            .extract()
            .path("data.id");
        Long orderId = orderIdNum.longValue();

        // Cross-customer cancellation denied (403)
        given()
            .header("Authorization", "Bearer " + otherToken)
            .contentType(ContentType.JSON)
            .body(Map.of("reason", "Not my order"))
        .when()
            .post("/api/v1/customer/orders/" + orderId + "/cancel")
        .then()
            .statusCode(403);

        // Eligible customer COD cancellation succeeds with reason + explanation, payment remains PENDING, no fake refund
        given()
            .header("Authorization", "Bearer " + token)
            .contentType(ContentType.JSON)
            .body(Map.of("reason", "Changed my mind", "explanation", "Ordered wrong dish"))
        .when()
            .post("/api/v1/customer/orders/" + orderId + "/cancel")
        .then()
            .statusCode(200)
            .body("data.orderStatus", equalTo("CANCELLED"))
            .body("data.paymentStatus", equalTo("PENDING"))
            .body("data.cancellable", equalTo(false))
            .body("data.rejectionReason", equalTo("Changed my mind — Ordered wrong dish"))
            .body("data.cancelledAt", notNullValue());

        // No fake refund created for COD
        QuarkusTransaction.requiringNew().run(() -> {
            PaymentEntity payment = paymentRepository.findByOrderId(orderId).orElseThrow();
            assertFalse(refundRequestRepository.existsActiveOrCompletedForPayment(payment.getId()));
        });

        // Duplicate cancellation blocked (409)
        given()
            .header("Authorization", "Bearer " + token)
            .contentType(ContentType.JSON)
            .body(Map.of("reason", "Retry cancel"))
        .when()
            .post("/api/v1/customer/orders/" + orderId + "/cancel")
        .then()
            .statusCode(409);

        // Reorder from cancelled order adds item to cart & returns structured summary
        given()
            .header("Authorization", "Bearer " + token)
        .when()
            .post("/api/v1/customer/orders/" + orderId + "/reorder")
        .then()
            .statusCode(200)
            .body("data.addedItems", hasSize(1))
            .body("data.unavailableItems", hasSize(0))
            .body("data.cart.items", hasSize(1));
    }

    @Test
    void prepaidCapturedOrderCancellationCreatesRequestedRefundNotCompleted() {
        String token = registerAndLoginCustomer("p4.prepaid");
        Long addrId = createAddress(token);
        Map<String, Object> food = findFirstOrderableFood();

        given()
            .header("Authorization", "Bearer " + token)
            .contentType(ContentType.JSON)
            .body(Map.of("foodItemId", food.get("foodId"), "quantity", 1, "selectedOptionIds", food.get("optionIds")))
        .when()
            .post("/api/v1/customer/cart/items")
        .then()
            .statusCode(200);

        Number orderIdNum = given()
            .header("Authorization", "Bearer " + token)
            .contentType(ContentType.JSON)
            .body(Map.of(
                "addressId", addrId,
                "idempotencyKey", "p4-prepaid-" + UUID.randomUUID()
            ))
        .when()
            .post("/api/v1/customer/orders/cod")
        .then()
            .statusCode(201)
            .extract()
            .path("data.id");
        Long orderId = orderIdNum.longValue();

        // Simulate a captured Razorpay payment record for refund-initiation verification
        QuarkusTransaction.requiringNew().run(() -> {
            OrderEntity order = orderRepository.findById(orderId);
            order.setPaymentMethod(PaymentMethod.RAZORPAY);
            order.setPaymentStatus(PaymentStatus.CAPTURED);
            order.setOrderStatus(OrderStatus.CONFIRMED);
            orderRepository.persist(order);

            PaymentEntity pay = paymentRepository.findByOrderId(orderId).orElseThrow();
            pay.setPaymentMethod(PaymentMethod.RAZORPAY);
            pay.setStatus(PaymentStatus.CAPTURED);
            pay.setAmountPaise(order.getTotalAmount().multiply(BigDecimal.valueOf(100)).longValue());
            paymentRepository.persist(pay);
        });

        given()
            .header("Authorization", "Bearer " + token)
            .contentType(ContentType.JSON)
            .body(Map.of("reason", "Delivery time too long"))
        .when()
            .post("/api/v1/customer/orders/" + orderId + "/cancel")
        .then()
            .statusCode(200)
            .body("data.orderStatus", equalTo("CANCELLED"))
            .body("data.refundStatus", equalTo("REQUESTED"));

        QuarkusTransaction.requiringNew().run(() -> {
            RefundRequestEntity refund = refundRequestRepository.findLatestByOrderId(orderId).orElseThrow();
            assertEquals(RefundStatus.REQUESTED, refund.getStatus());
        });
    }
}
