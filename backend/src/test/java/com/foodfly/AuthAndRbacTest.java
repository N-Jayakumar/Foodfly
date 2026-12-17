package com.foodfly;

import static io.restassured.RestAssured.given;
import static org.hamcrest.Matchers.equalTo;
import static org.hamcrest.Matchers.hasItem;
import static org.hamcrest.Matchers.not;
import static org.hamcrest.Matchers.notNullValue;

import io.quarkus.test.junit.QuarkusTest;
import io.restassured.http.ContentType;
import io.smallrye.jwt.build.Jwt;
import java.time.Instant;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import org.junit.jupiter.api.Test;

@QuarkusTest
class AuthAndRbacTest {

    private String uniqueSuffix() {
        return UUID.randomUUID().toString().substring(0, 8);
    }

    private String uniquePhone() {
        long num = 9000000000L + Math.abs(UUID.randomUUID().getMostSignificantBits() % 900000000L);
        return String.valueOf(num);
    }

    @Test
    void customerRegistrationRejectsDuplicateEmailAndPhone() {
        String sfx = uniqueSuffix();
        String email = "cust." + sfx + "@foodfly.test";
        String phone = uniquePhone();

        given()
            .contentType(ContentType.JSON)
            .body(Map.of(
                "fullName", "Priya Raman",
                "email", email,
                "phone", phone,
                "password", "StrongPass@123"
            ))
            .when()
            .post("/api/v1/auth/register/customer")
            .then()
            .statusCode(201)
            .body("success", equalTo(true))
            .body("data.status", equalTo("ACTIVE"))
            .body("data.roles", hasItem("CUSTOMER"))
            .body("data.passwordHash", equalTo(null));

        // Duplicate email
        given()
            .contentType(ContentType.JSON)
            .body(Map.of(
                "fullName", "Another User",
                "email", email.toUpperCase(),
                "phone", uniquePhone(),
                "password", "StrongPass@123"
            ))
            .when()
            .post("/api/v1/auth/register/customer")
            .then()
            .statusCode(409)
            .body("errorCode", equalTo("DUPLICATE_EMAIL"));

        // Duplicate phone (+91 normalized)
        given()
            .contentType(ContentType.JSON)
            .body(Map.of(
                "fullName", "Another User",
                "email", "other." + sfx + "@foodfly.test",
                "phone", "+91" + phone,
                "password", "StrongPass@123"
            ))
            .when()
            .post("/api/v1/auth/register/customer")
            .then()
            .statusCode(409)
            .body("errorCode", equalTo("DUPLICATE_PHONE"));
    }

    @Test
    void restaurantOwnerAndDeliveryPartnerStartAsPendingApprovalAndAreGated() {
        String sfx = uniqueSuffix();
        String ownerEmail = "owner." + sfx + "@foodfly.test";
        String dpEmail = "dp." + sfx + "@foodfly.test";

        given()
            .contentType(ContentType.JSON)
            .body(Map.of(
                "fullName", "Suresh Iyer",
                "email", ownerEmail,
                "phone", uniquePhone(),
                "password", "OwnerPass@123",
                "businessName", "Adyar Bhavan",
                "fssaiLicenseNumber", "12423008000999"
            ))
            .when()
            .post("/api/v1/auth/register/restaurant-owner")
            .then()
            .statusCode(201)
            .body("data.status", equalTo("PENDING_APPROVAL"))
            .body("data.roles", hasItem("RESTAURANT_OWNER"));

        String ownerToken = given()
            .contentType(ContentType.JSON)
            .body(Map.of("email", ownerEmail, "password", "OwnerPass@123"))
            .when()
            .post("/api/v1/auth/login")
            .then()
            .statusCode(200)
            .extract()
            .path("data.accessToken");

        // Owner can see onboarding status, but cannot unlock operations or access admin APIs
        given()
            .header("Authorization", "Bearer " + ownerToken)
            .when()
            .get("/api/v1/restaurant/onboarding/status")
            .then()
            .statusCode(200)
            .body("data.status", equalTo("PENDING_APPROVAL"));

        given()
            .header("Authorization", "Bearer " + ownerToken)
            .when()
            .get("/api/v1/restaurant/operations/status")
            .then()
            .statusCode(403)
            .body("errorCode", equalTo("ACCOUNT_PENDING_APPROVAL"));

        given()
            .header("Authorization", "Bearer " + ownerToken)
            .when()
            .get("/api/v1/admin/users")
            .then()
            .statusCode(403);

        // Delivery partner registration & gating
        given()
            .contentType(ContentType.JSON)
            .body(Map.of(
                "fullName", "Vignesh Kumar",
                "email", dpEmail,
                "phone", uniquePhone(),
                "password", "PartnerPass@123",
                "vehicleType", "BIKE",
                "vehicleNumber", "TN09XY4567",
                "drivingLicenseNumber", "TN092021009988"
            ))
            .when()
            .post("/api/v1/auth/register/delivery-partner")
            .then()
            .statusCode(201)
            .body("data.status", equalTo("PENDING_APPROVAL"))
            .body("data.roles", hasItem("DELIVERY_PARTNER"));

        String dpToken = given()
            .contentType(ContentType.JSON)
            .body(Map.of("email", dpEmail, "password", "PartnerPass@123"))
            .when()
            .post("/api/v1/auth/login")
            .then()
            .statusCode(200)
            .extract()
            .path("data.accessToken");

        given()
            .header("Authorization", "Bearer " + dpToken)
            .when()
            .get("/api/v1/delivery/assignments/eligibility")
            .then()
            .statusCode(403)
            .body("errorCode", equalTo("ACCOUNT_PENDING_APPROVAL"));

        given()
            .header("Authorization", "Bearer " + dpToken)
            .when()
            .get("/api/v1/customer/addresses")
            .then()
            .statusCode(403);
    }

    @Test
    void loginFailuresRefreshRotationLogoutRevocationAndPasswordResetWork() {
        String sfx = uniqueSuffix();
        String email = "auth." + sfx + "@foodfly.test";

        given()
            .contentType(ContentType.JSON)
            .body(Map.of(
                "fullName", "Ananya Natarajan",
                "email", email,
                "phone", uniquePhone(),
                "password", "Initial@123"
            ))
            .when()
            .post("/api/v1/auth/register/customer")
            .then()
            .statusCode(201);

        // Wrong password
        given()
            .contentType(ContentType.JSON)
            .body(Map.of("email", email, "password", "WrongPassword!1"))
            .when()
            .post("/api/v1/auth/login")
            .then()
            .statusCode(401)
            .body("errorCode", equalTo("INVALID_CREDENTIALS"));

        // Unknown account
        given()
            .contentType(ContentType.JSON)
            .body(Map.of("email", "nobody." + sfx + "@foodfly.test", "password", "Initial@123"))
            .when()
            .post("/api/v1/auth/login")
            .then()
            .statusCode(401)
            .body("errorCode", equalTo("INVALID_CREDENTIALS"));

        // Valid login
        var loginRes = given()
            .contentType(ContentType.JSON)
            .body(Map.of("email", email, "password", "Initial@123"))
            .when()
            .post("/api/v1/auth/login")
            .then()
            .statusCode(200)
            .body("data.accessToken", notNullValue())
            .body("data.refreshToken", notNullValue())
            .extract();

        String accessToken1 = loginRes.path("data.accessToken");
        String refreshToken1 = loginRes.path("data.refreshToken");

        // Refresh rotation
        var refreshRes = given()
            .contentType(ContentType.JSON)
            .body(Map.of("refreshToken", refreshToken1))
            .when()
            .post("/api/v1/auth/refresh")
            .then()
            .statusCode(200)
            .body("data.accessToken", notNullValue())
            .body("data.refreshToken", not(equalTo(refreshToken1)))
            .extract();

        String accessToken2 = refreshRes.path("data.accessToken");
        String refreshToken2 = refreshRes.path("data.refreshToken");

        // Old refresh token cannot be reused
        given()
            .contentType(ContentType.JSON)
            .body(Map.of("refreshToken", refreshToken1))
            .when()
            .post("/api/v1/auth/refresh")
            .then()
            .statusCode(401);

        // Logout invalidates both refresh token and access token
        given()
            .header("Authorization", "Bearer " + accessToken2)
            .contentType(ContentType.JSON)
            .body(Map.of("refreshToken", refreshToken2))
            .when()
            .post("/api/v1/auth/logout")
            .then()
            .statusCode(200);

        given()
            .header("Authorization", "Bearer " + accessToken2)
            .when()
            .get("/api/v1/users/me")
            .then()
            .statusCode(401)
            .body("errorCode", equalTo("TOKEN_REVOKED"));

        given()
            .header("Authorization", "Bearer " + accessToken1)
            .when()
            .get("/api/v1/users/me")
            .then()
            .statusCode(401);

        given()
            .contentType(ContentType.JSON)
            .body(Map.of("refreshToken", refreshToken2))
            .when()
            .post("/api/v1/auth/refresh")
            .then()
            .statusCode(401);

        // Forgot password & reset password
        String resetToken = given()
            .contentType(ContentType.JSON)
            .body(Map.of("email", email))
            .when()
            .post("/api/v1/auth/forgot-password")
            .then()
            .statusCode(200)
            .body("data.emailDispatched", equalTo(false))
            .body("data.devResetToken", notNullValue())
            .extract()
            .path("data.devResetToken");

        given()
            .contentType(ContentType.JSON)
            .body(Map.of("token", resetToken, "newPassword", "ResetNew@456"))
            .when()
            .post("/api/v1/auth/reset-password")
            .then()
            .statusCode(200);

        // Reusing reset token fails
        given()
            .contentType(ContentType.JSON)
            .body(Map.of("token", resetToken, "newPassword", "ResetNew@789"))
            .when()
            .post("/api/v1/auth/reset-password")
            .then()
            .statusCode(400);

        // Login with new password succeeds
        given()
            .contentType(ContentType.JSON)
            .body(Map.of("email", email, "password", "ResetNew@456"))
            .when()
            .post("/api/v1/auth/login")
            .then()
            .statusCode(200);
    }

    @Test
    void invalidAndExpiredJwtTokensAreRejected() {
        given()
            .when()
            .get("/api/v1/users/me")
            .then()
            .statusCode(401);

        given()
            .header("Authorization", "Bearer not-a-valid-jwt")
            .when()
            .get("/api/v1/users/me")
            .then()
            .statusCode(401);

        String expiredJwt = Jwt.issuer("https://foodfly.local")
            .subject(UUID.randomUUID().toString())
            .upn("expired@foodfly.test")
            .groups(Set.of("CUSTOMER"))
            .claim("uid", 999999L)
            .claim("tv", 0L)
            .issuedAt(Instant.now().minusSeconds(3600))
            .expiresAt(Instant.now().minusSeconds(60))
            .sign();

        given()
            .header("Authorization", "Bearer " + expiredJwt)
            .when()
            .get("/api/v1/users/me")
            .then()
            .statusCode(401);
    }
}
