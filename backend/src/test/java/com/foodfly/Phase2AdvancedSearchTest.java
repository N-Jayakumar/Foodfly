package com.foodfly;

import static io.restassured.RestAssured.given;
import static org.hamcrest.Matchers.empty;
import static org.hamcrest.Matchers.equalTo;
import static org.hamcrest.Matchers.everyItem;
import static org.hamcrest.Matchers.greaterThanOrEqualTo;
import static org.hamcrest.Matchers.hasItem;
import static org.hamcrest.Matchers.lessThanOrEqualTo;
import static org.hamcrest.Matchers.not;

import io.quarkus.test.junit.QuarkusTest;
import org.junit.jupiter.api.Test;

@QuarkusTest
class Phase2AdvancedSearchTest {

    @Test
    void liveSuggestionsReturnMatchingFoodsAndRestaurants() {
        given()
            .queryParam("q", "Biryani")
            .queryParam("limit", 5)
        .when()
            .get("/api/v1/discovery/suggestions")
        .then()
            .statusCode(200)
            .body("success", equalTo(true))
            .body("data.query", equalTo("Biryani"))
            .body("data.foods", not(empty()));

        given()
            .queryParam("q", "   ")
        .when()
            .get("/api/v1/discovery/suggestions")
        .then()
            .statusCode(200)
            .body("success", equalTo(true))
            .body("data.foods", empty())
            .body("data.restaurants", empty());
    }

    @Test
    void foodSearchSupportsPriceRatingDeliveryTimeOpenAndSortingFilters() {
        given()
            .queryParam("minPrice", "100")
            .queryParam("maxPrice", "400")
            .queryParam("minRating", "4.0")
            .queryParam("maxDeliveryMinutes", 45)
            .queryParam("openOnly", true)
            .queryParam("sortBy", "rating_desc")
        .when()
            .get("/api/v1/discovery/foods")
        .then()
            .statusCode(200)
            .body("success", equalTo(true))
            .body("data.effectivePrice", everyItem(greaterThanOrEqualTo(100.0f)))
            .body("data.effectivePrice", everyItem(lessThanOrEqualTo(400.0f)));

        given()
            .queryParam("search", "Chennai")
            .queryParam("sortBy", "relevance")
        .when()
            .get("/api/v1/discovery/foods")
        .then()
            .statusCode(200)
            .body("success", equalTo(true));
    }

    @Test
    void foodAndRestaurantSearchValidateInvalidParametersAndHandleEmptyResults() {
        given()
            .queryParam("minPrice", "500")
            .queryParam("maxPrice", "100")
        .when()
            .get("/api/v1/discovery/foods")
        .then()
            .statusCode(400)
            .body("success", equalTo(false));

        given()
            .queryParam("minRating", "6")
        .when()
            .get("/api/v1/discovery/restaurants")
        .then()
            .statusCode(400);

        given()
            .queryParam("search", "NonExistentDishXYZ999")
        .when()
            .get("/api/v1/discovery/foods")
        .then()
            .statusCode(200)
            .body("success", equalTo(true))
            .body("data", empty())
            .body("meta.totalElements", equalTo(0));
    }

    @Test
    void restaurantSearchSupportsMinRatingMaxDeliveryTimeAndRelevance() {
        given()
            .queryParam("minRating", "0")
            .queryParam("maxDeliveryMinutes", 60)
            .queryParam("openOnly", true)
            .queryParam("sortBy", "relevance")
            .queryParam("search", "Chennai")
        .when()
            .get("/api/v1/discovery/restaurants")
        .then()
            .statusCode(200)
            .body("success", equalTo(true))
            .body("data", not(empty()))
            .body("data.open", everyItem(equalTo(true)))
            .body("data.estimatedPrepMinutes", everyItem(lessThanOrEqualTo(60)))
            .body("data.name", hasItem("Chennai Spice House"));
    }
}
