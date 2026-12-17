package com.foodfly;

import static io.restassured.RestAssured.given;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.equalTo;
import static org.hamcrest.Matchers.greaterThanOrEqualTo;
import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.notNullValue;

import io.quarkus.test.junit.QuarkusTest;
import org.junit.jupiter.api.Test;

@QuarkusTest
class HealthResourceTest {

    @Test
    void healthEndpointReturnsOperationalStateWithDatabaseDetails() {
        given()
            .when()
            .get("/api/v1/health")
            .then()
            .statusCode(200)
            .body("success", equalTo(true))
            .body("message", equalTo("FoodFly backend is operational"))
            .body("timestamp", notNullValue())
            .body("data.service", equalTo("foodfly-backend"))
            .body("data.status", equalTo("UP"))
            .body("data.serviceRegion", equalTo("Chennai, India"))
            .body("data.database.status", equalTo("UP"))
            .body("data.database.engine", containsString("MySQL"))
            .body("data.database.schemaVersion", equalTo("17"))
            .body("data.database.appliedMigrations", greaterThanOrEqualTo(17))
            .body("data.database.activeRolesCount", equalTo(4))
            .body("data.database.activeServiceZonesCount", greaterThanOrEqualTo(1));
    }

    @Test
    void healthEndpointSupportsBasicDetailMode() {
        given()
            .queryParam("detail", "basic")
            .when()
            .get("/api/v1/health")
            .then()
            .statusCode(200)
            .body("success", equalTo(true))
            .body("data.status", equalTo("UP"))
            .body("data.database.status", equalTo("UP"));
    }

    @Test
    void invalidQueryParameterReturnsStructuredValidationError() {
        given()
            .queryParam("detail", "invalid_mode")
            .when()
            .get("/api/v1/health")
            .then()
            .statusCode(400)
            .body("success", equalTo(false))
            .body("errorCode", equalTo("VALIDATION_ERROR"))
            .body("status", equalTo(400))
            .body("path", equalTo("/api/v1/health"))
            .body("fieldErrors", hasSize(1))
            .body("fieldErrors[0].field", equalTo("detail"))
            .body("fieldErrors[0].rejectedValue", equalTo("invalid_mode"));
    }

    @Test
    void unknownEndpointReturnsStructuredNotFoundError() {
        given()
            .when()
            .get("/api/v1/non-existent-endpoint")
            .then()
            .statusCode(404)
            .body("success", equalTo(false))
            .body("errorCode", equalTo("RESOURCE_NOT_FOUND"))
            .body("status", equalTo(404))
            .body("path", equalTo("/api/v1/non-existent-endpoint"))
            .body("timestamp", notNullValue());
    }

    @Test
    void unsupportedHttpMethodReturnsStructuredMethodNotAllowedError() {
        given()
            .when()
            .post("/api/v1/health")
            .then()
            .statusCode(405)
            .body("success", equalTo(false))
            .body("errorCode", equalTo("METHOD_NOT_ALLOWED"))
            .body("status", equalTo(405))
            .body("path", equalTo("/api/v1/health"));
    }

    @Test
    void openApiDocumentAndSmallRyeReadinessAreAccessible() {
        given()
            .when()
            .get("/q/openapi")
            .then()
            .statusCode(200)
            .body(containsString("/api/v1/health"))
            .body(containsString("FoodFly Platform API"));

        given()
            .when()
            .get("/q/health/ready")
            .then()
            .statusCode(200)
            .body("status", equalTo("UP"));
    }

    @Test
    void corsPreflightAllowsConfiguredFrontendOriginWithoutWildcard() {
        given()
            .header("Origin", "http://localhost:5173")
            .header("Access-Control-Request-Method", "POST")
            .header("Access-Control-Request-Headers", "authorization,content-type")
            .when()
            .options("/api/v1/health")
            .then()
            .statusCode(200)
            .header("Access-Control-Allow-Origin", equalTo("http://localhost:5173"));
    }
}
