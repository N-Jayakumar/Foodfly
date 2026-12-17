package com.foodfly;

import static io.restassured.RestAssured.given;
import static org.hamcrest.Matchers.equalTo;
import static org.hamcrest.Matchers.hasItem;
import static org.hamcrest.Matchers.not;

import com.foodfly.entity.RoleEntity;
import com.foodfly.entity.UserAccountEntity;
import com.foodfly.entity.UserRoleEntity;
import com.foodfly.entity.UserStatus;
import com.foodfly.repository.RoleRepository;
import com.foodfly.repository.UserAccountRepository;
import com.foodfly.repository.UserRoleRepository;
import com.foodfly.service.NotificationService;
import io.quarkus.elytron.security.common.BcryptUtil;
import io.quarkus.narayana.jta.QuarkusTransaction;
import io.quarkus.test.junit.QuarkusTest;
import io.restassured.http.ContentType;
import jakarta.inject.Inject;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.Test;

@QuarkusTest
class Phase6SecurityIsolationTest {

    @Inject
    UserAccountRepository userAccountRepository;

    @Inject
    RoleRepository roleRepository;

    @Inject
    UserRoleRepository userRoleRepository;

    @Inject
    NotificationService notificationService;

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

    private Long createUserWithRole(String prefix, String roleCode, String[] outEmail) {
        String email = prefix + "." + UUID.randomUUID().toString().substring(0, 8) + "@foodfly.test";
        outEmail[0] = email;
        return QuarkusTransaction.requiringNew().call(() -> {
            UserAccountEntity u = new UserAccountEntity();
            u.setUuid(UUID.randomUUID().toString());
            u.setEmail(email);
            u.setPhone("+9197" + String.format("%08d", Math.abs(email.hashCode()) % 100000000));
            u.setPasswordHash(BcryptUtil.bcryptHash("SecPass@123!"));
            u.setStatus(UserStatus.ACTIVE);
            userAccountRepository.persist(u);
            RoleEntity role = roleRepository.find("code", roleCode).firstResult();
            UserRoleEntity ur = new UserRoleEntity();
            ur.setUser(u);
            ur.setRole(role);
            userRoleRepository.persist(ur);
            return u.getId();
        });
    }

    @Test
    void notificationsAndPortalsAreStrictlyIsolatedAcrossAllFourRoles() {
        String[] emailA = new String[1];
        String[] emailB = new String[1];
        String[] emailOwner = new String[1];
        String[] emailPartner = new String[1];
        String[] emailAdmin = new String[1];

        Long custAId = createUserWithRole("p6.custa", "CUSTOMER", emailA);
        Long custBId = createUserWithRole("p6.custb", "CUSTOMER", emailB);
        Long ownerId = createUserWithRole("p6.owner", "RESTAURANT_OWNER", emailOwner);
        Long partnerId = createUserWithRole("p6.partner", "DELIVERY_PARTNER", emailPartner);
        Long adminId = createUserWithRole("p6.admin", "ADMIN", emailAdmin);

        String custAToken = loginToken(emailA[0], "SecPass@123!");
        String custBToken = loginToken(emailB[0], "SecPass@123!");
        String ownerToken = loginToken(emailOwner[0], "SecPass@123!");
        String partnerToken = loginToken(emailPartner[0], "SecPass@123!");
        String adminToken = loginToken(emailAdmin[0], "SecPass@123!");

        // Create distinct role-specific notifications
        Long notifAId = QuarkusTransaction.requiringNew().call(() -> {
            var vA = notificationService.createAndPush(
                userAccountRepository.findById(custAId),
                "ORDER_CONFIRMED",
                "Secret Order For Customer A",
                "Customer A private order #1001",
                "ORDER",
                "1001",
                "p6-notif-a-" + UUID.randomUUID()
            );
            notificationService.createAndPush(
                userAccountRepository.findById(custBId),
                "ORDER_CONFIRMED",
                "Notification For Customer B",
                "Customer B private order #1002",
                "ORDER",
                "1002",
                "p6-notif-b-" + UUID.randomUUID()
            );
            notificationService.createAndPush(
                userAccountRepository.findById(ownerId),
                "NEW_ORDER",
                "Owner New Order",
                "Kitchen ticket for Owner",
                "ORDER",
                "1003",
                "p6-notif-o-" + UUID.randomUUID()
            );
            notificationService.createAndPush(
                userAccountRepository.findById(partnerId),
                "ASSIGNMENT",
                "Partner Pickup Assignment",
                "Delivery partner assignment",
                "ASSIGNMENT",
                "2001",
                "p6-notif-d-" + UUID.randomUUID()
            );
            notificationService.createAndPush(
                userAccountRepository.findById(adminId),
                "ADMIN_ALERT",
                "Admin Security Alert",
                "Platform admin notification",
                "SYSTEM",
                "1",
                "p6-notif-adm-" + UUID.randomUUID()
            );
            return vA.id();
        });

        // Unauthenticated / invalid JWT rejected (401)
        given().when().get("/api/v1/notifications").then().statusCode(401);
        given().header("Authorization", "Bearer invalid.jwt.token").when().get("/api/v1/notifications").then().statusCode(401);

        // Customer A sees only Customer A notification
        given()
            .header("Authorization", "Bearer " + custAToken)
        .when()
            .get("/api/v1/notifications")
        .then()
            .statusCode(200)
            .body("data.unreadCount", equalTo(1))
            .body("data.items.title", hasItem("Secret Order For Customer A"))
            .body("data.items.title", not(hasItem("Notification For Customer B")))
            .body("data.items.title", not(hasItem("Owner New Order")))
            .body("data.items.title", not(hasItem("Admin Security Alert")));

        // Customer B, Owner, Delivery Partner, and Admin must NEVER see Customer A's notification
        for (String otherTok : new String[]{custBToken, ownerToken, partnerToken, adminToken}) {
            given()
                .header("Authorization", "Bearer " + otherTok)
            .when()
                .get("/api/v1/notifications")
            .then()
                .statusCode(200)
                .body("data.items.title", not(hasItem("Secret Order For Customer A")));

            // Cross-user mark-read and delete rejected (404)
            given()
                .header("Authorization", "Bearer " + otherTok)
            .when()
                .patch("/api/v1/notifications/" + notifAId + "/read")
            .then()
                .statusCode(404);

            given()
                .header("Authorization", "Bearer " + otherTok)
            .when()
                .delete("/api/v1/notifications/" + notifAId)
            .then()
                .statusCode(404);
        }

        // Non-admin blocked from admin endpoints (403)
        for (String nonAdminTok : new String[]{custAToken, ownerToken, partnerToken}) {
            given()
                .header("Authorization", "Bearer " + nonAdminTok)
            .when()
                .get("/api/v1/admin/overview")
            .then()
                .statusCode(403);
        }
    }

    @Test
    void fourRoleMatrixJwtTamperingAndSensitiveFieldProtectionWork() {
        String[] emailCust = new String[1];
        String[] emailOwner = new String[1];
        String[] emailPartner = new String[1];
        String[] emailAdmin = new String[1];

        createUserWithRole("p6.m.cust", "CUSTOMER", emailCust);
        createUserWithRole("p6.m.owner", "RESTAURANT_OWNER", emailOwner);
        createUserWithRole("p6.m.partner", "DELIVERY_PARTNER", emailPartner);
        createUserWithRole("p6.m.admin", "ADMIN", emailAdmin);

        String custTok = loginToken(emailCust[0], "SecPass@123!");
        String ownerTok = loginToken(emailOwner[0], "SecPass@123!");
        String partnerTok = loginToken(emailPartner[0], "SecPass@123!");
        String adminTok = loginToken(emailAdmin[0], "SecPass@123!");

        // Tampered JWT signature and malformed token rejected with 401
        String tamperedJwt = custTok.substring(0, custTok.lastIndexOf('.') + 1) + "tamperedSig";
        for (String badTok : new String[]{tamperedJwt, "not-a-jwt", ""}) {
            given()
                .header("Authorization", "Bearer " + badTok)
            .when()
                .get("/api/v1/users/me")
            .then()
                .statusCode(401);
        }

        // Customer blocked from Owner, Delivery, Admin, and Media Upload APIs
        for (String path : new String[]{
            "/api/v1/owner/restaurants",
            "/api/v1/delivery/dashboard",
            "/api/v1/admin/overview"
        }) {
            given().header("Authorization", "Bearer " + custTok).when().get(path).then().statusCode(403);
        }

        // Owner blocked from Customer, Delivery, and Admin APIs
        for (String path : new String[]{
            "/api/v1/customer/orders",
            "/api/v1/customer/rewards",
            "/api/v1/delivery/dashboard",
            "/api/v1/admin/overview"
        }) {
            given().header("Authorization", "Bearer " + ownerTok).when().get(path).then().statusCode(403);
        }

        // Delivery Partner blocked from Customer, Owner, and Admin APIs
        for (String path : new String[]{
            "/api/v1/customer/orders",
            "/api/v1/owner/restaurants",
            "/api/v1/admin/overview"
        }) {
            given().header("Authorization", "Bearer " + partnerTok).when().get(path).then().statusCode(403);
        }

        // Admin blocked from Customer-only & Delivery-only APIs
        for (String path : new String[]{
            "/api/v1/customer/orders",
            "/api/v1/delivery/dashboard"
        }) {
            given().header("Authorization", "Bearer " + adminTok).when().get(path).then().statusCode(403);
        }

        // Admin user listing must never expose passwordHash
        String usersBody = given()
            .header("Authorization", "Bearer " + adminTok)
        .when()
            .get("/api/v1/admin/users")
        .then()
            .statusCode(200)
            .extract()
            .asString();
        org.junit.jupiter.api.Assertions.assertFalse(usersBody.contains("passwordHash"));
    }
}
