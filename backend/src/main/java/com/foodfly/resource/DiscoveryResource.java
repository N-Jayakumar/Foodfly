package com.foodfly.resource;

import com.foodfly.dto.ApiResponse;
import com.foodfly.dto.CustomerHomeResponse;
import com.foodfly.dto.FoodItemResponse;
import com.foodfly.dto.PriceQuoteRequest;
import com.foodfly.dto.PriceQuoteRequest.PriceQuoteResponse;
import com.foodfly.dto.RestaurantDetailResponse;
import com.foodfly.entity.DietaryType;
import com.foodfly.service.CustomerDiscoveryService;
import com.foodfly.service.FoodCatalogService;
import com.foodfly.service.FoodCatalogService.PagedFoodsResult;
import com.foodfly.service.FoodCustomizationService;
import com.foodfly.service.RestaurantService;
import com.foodfly.service.RestaurantService.PagedRestaurantsResult;
import jakarta.annotation.security.PermitAll;
import jakarta.inject.Inject;
import jakarta.validation.Valid;
import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.ws.rs.Consumes;
import jakarta.ws.rs.DefaultValue;
import jakarta.ws.rs.GET;
import jakarta.ws.rs.POST;
import jakarta.ws.rs.Path;
import jakarta.ws.rs.PathParam;
import jakarta.ws.rs.Produces;
import jakarta.ws.rs.QueryParam;
import jakarta.ws.rs.core.MediaType;
import jakarta.ws.rs.core.Response;
import java.math.BigDecimal;
import org.eclipse.microprofile.openapi.annotations.Operation;
import org.eclipse.microprofile.openapi.annotations.tags.Tag;

/**
 * Customer-facing discovery endpoints exposing only APPROVED and ACTIVE restaurants and menus.
 */
@Path("/api/v1/discovery")
@Produces(MediaType.APPLICATION_JSON)
@Consumes(MediaType.APPLICATION_JSON)
@PermitAll
@Tag(name = "Customer Discovery", description = "Approved restaurant browsing, menu filtering, and customization quotes")
public class DiscoveryResource {

    @Inject
    RestaurantService restaurantService;

    @Inject
    FoodCatalogService foodCatalogService;

    @Inject
    FoodCustomizationService foodCustomizationService;

    @Inject
    CustomerDiscoveryService customerDiscoveryService;

    @GET
    @Path("/home")
    @Operation(summary = "Retrieve aggregated Customer Home feed (cuisines, featured & new restaurants, popular & discounted dishes)")
    public Response getHomeFeed() {
        CustomerHomeResponse home = customerDiscoveryService.getHomeFeed();
        return Response.ok(ApiResponse.ok("Customer home feed retrieved", home)).build();
    }

    @GET
    @Path("/suggestions")
    @Operation(summary = "Live typeahead suggestions for dishes and restaurants")
    public Response getSuggestions(
        @QueryParam("q") String q,
        @QueryParam("limit") @DefaultValue("6") @Min(1) @Max(12) int limit
    ) {
        return Response.ok(
            ApiResponse.ok("Suggestions retrieved", customerDiscoveryService.getSuggestions(q, limit))
        ).build();
    }

    @GET
    @Path("/restaurants")
    @Operation(summary = "List approved and active restaurants with search, filters, and sorting")
    public Response listRestaurants(
        @QueryParam("page") @DefaultValue("0") @Min(0) int page,
        @QueryParam("size") @DefaultValue("20") @Min(1) @Max(100) int size,
        @QueryParam("search") String search,
        @QueryParam("cuisine") String cuisine,
        @QueryParam("locality") String locality,
        @QueryParam("openOnly") Boolean openOnly,
        @QueryParam("minRating") @DecimalMin("0") @DecimalMax("5") BigDecimal minRating,
        @QueryParam("maxDeliveryMinutes") @Min(1) @Max(240) Integer maxDeliveryMinutes,
        @QueryParam("sortBy") String sortBy
    ) {
        PagedRestaurantsResult result = restaurantService.listPublicRestaurants(
            page,
            size,
            search,
            cuisine,
            locality,
            openOnly,
            minRating,
            maxDeliveryMinutes,
            sortBy
        );
        return Response.ok(ApiResponse.ok("Restaurants retrieved", result.items(), result.meta())).build();
    }

    @GET
    @Path("/foods")
    @Operation(summary = "Search and filter food items across all approved and active restaurants")
    public Response searchFoods(
        @QueryParam("page") @DefaultValue("0") @Min(0) int page,
        @QueryParam("size") @DefaultValue("20") @Min(1) @Max(100) int size,
        @QueryParam("search") String search,
        @QueryParam("cuisine") String cuisine,
        @QueryParam("dietaryType") DietaryType dietaryType,
        @QueryParam("availableOnly") Boolean availableOnly,
        @QueryParam("discountedOnly") Boolean discountedOnly,
        @QueryParam("bestsellerOnly") Boolean bestsellerOnly,
        @QueryParam("minPrice") @DecimalMin("0") BigDecimal minPrice,
        @QueryParam("maxPrice") @DecimalMin("0") BigDecimal maxPrice,
        @QueryParam("minRating") @DecimalMin("0") @DecimalMax("5") BigDecimal minRating,
        @QueryParam("maxDeliveryMinutes") @Min(1) @Max(240) Integer maxDeliveryMinutes,
        @QueryParam("openOnly") Boolean openOnly,
        @QueryParam("sortBy") String sortBy
    ) {
        PagedFoodsResult result = customerDiscoveryService.searchPublicFoods(
            page,
            size,
            search,
            cuisine,
            dietaryType,
            availableOnly,
            discountedOnly,
            bestsellerOnly,
            minPrice,
            maxPrice,
            minRating,
            maxDeliveryMinutes,
            openOnly,
            sortBy
        );
        return Response.ok(ApiResponse.ok("Food items retrieved", result.items(), result.meta())).build();
    }

    @GET
    @Path("/restaurants/{restaurantId}")
    @Operation(summary = "Get approved restaurant details, hours, active categories, and menu")
    public Response getRestaurantDetail(@PathParam("restaurantId") Long restaurantId) {
        RestaurantDetailResponse detail = restaurantService.getPublicRestaurantDetail(restaurantId);
        return Response.ok(ApiResponse.ok("Restaurant details retrieved", detail)).build();
    }

    @GET
    @Path("/restaurants/{restaurantId}/menu")
    @Operation(summary = "Filter and browse menu items for an approved restaurant")
    public Response getRestaurantMenu(
        @PathParam("restaurantId") Long restaurantId,
        @QueryParam("page") @DefaultValue("0") @Min(0) int page,
        @QueryParam("size") @DefaultValue("50") @Min(1) @Max(100) int size,
        @QueryParam("categoryId") Long categoryId,
        @QueryParam("dietaryType") DietaryType dietaryType,
        @QueryParam("availableOnly") Boolean availableOnly,
        @QueryParam("search") String search
    ) {
        PagedFoodsResult result = foodCatalogService.listPublicMenu(
            restaurantId,
            page,
            size,
            categoryId,
            dietaryType,
            availableOnly,
            search
        );
        return Response.ok(ApiResponse.ok("Restaurant menu retrieved", result.items(), result.meta())).build();
    }

    @GET
    @Path("/foods/{foodId}")
    @Operation(summary = "View food item details, customization groups, and orderability status")
    public Response getFoodDetail(@PathParam("foodId") Long foodId) {
        FoodItemResponse food = foodCatalogService.getPublicFoodDetail(foodId);
        return Response.ok(ApiResponse.ok("Food item details retrieved", food)).build();
    }

    @POST
    @Path("/foods/{foodId}/quote")
    @Operation(summary = "Calculate authoritative unit and line total with selected customizations")
    public Response calculateFoodQuote(
        @PathParam("foodId") Long foodId,
        @Valid PriceQuoteRequest request
    ) {
        PriceQuoteResponse quote = foodCustomizationService.calculatePriceQuote(foodId, request);
        return Response.ok(ApiResponse.ok("Customization price calculated", quote)).build();
    }
}
