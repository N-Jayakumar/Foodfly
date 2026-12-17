package com.foodfly.resource;

import com.foodfly.dto.ApiResponse;
import com.foodfly.dto.OwnerDtos.OwnerAnalyticsResponse;
import com.foodfly.dto.OwnerDtos.OwnerDashboardOverview;
import com.foodfly.dto.RestaurantDashboardSummaryResponse;
import com.foodfly.dto.RestaurantDetailResponse;
import com.foodfly.dto.RestaurantDetailResponse.OperatingHourView;
import com.foodfly.dto.RestaurantHoursUpdateRequest;
import com.foodfly.dto.RestaurantRequest;
import com.foodfly.dto.RestaurantResponse;
import com.foodfly.entity.UserAccountEntity;
import com.foodfly.security.CurrentUserService;
import com.foodfly.security.RoleConstants;
import com.foodfly.service.OwnerAnalyticsService;
import com.foodfly.service.RestaurantService;
import io.vertx.core.http.HttpServerRequest;
import jakarta.annotation.security.RolesAllowed;
import jakarta.inject.Inject;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import jakarta.ws.rs.Consumes;
import jakarta.ws.rs.GET;
import jakarta.ws.rs.PATCH;
import jakarta.ws.rs.POST;
import jakarta.ws.rs.PUT;
import jakarta.ws.rs.Path;
import jakarta.ws.rs.PathParam;
import jakarta.ws.rs.Produces;
import jakarta.ws.rs.core.Context;
import jakarta.ws.rs.core.MediaType;
import jakarta.ws.rs.core.Response;
import java.util.List;
import org.eclipse.microprofile.openapi.annotations.Operation;
import org.eclipse.microprofile.openapi.annotations.tags.Tag;

/**
 * Restaurant Owner CRUD, operating hours, open/active toggles, and dashboard overview endpoints.
 */
@Path("/api/v1/owner/restaurants")
@Produces(MediaType.APPLICATION_JSON)
@Consumes(MediaType.APPLICATION_JSON)
@RolesAllowed(RoleConstants.RESTAURANT_OWNER)
@Tag(name = "Owner Restaurants", description = "Restaurant Owner management APIs with strict ownership enforcement")
public class OwnerRestaurantResource {

    @Inject
    CurrentUserService currentUserService;

    @Inject
    RestaurantService restaurantService;

    @Inject
    OwnerAnalyticsService ownerAnalyticsService;

    @Context
    HttpServerRequest httpRequest;

    @GET
    @Operation(summary = "List restaurants owned by the authenticated owner")
    public Response listMyRestaurants() {
        UserAccountEntity owner = currentUserService.requireActiveUser();
        List<RestaurantResponse> list = restaurantService.listOwnerRestaurants(owner);
        return Response.ok(ApiResponse.ok("Owner restaurants retrieved successfully", list)).build();
    }

    @POST
    @Operation(summary = "Create a new restaurant listing")
    public Response createRestaurant(@Valid RestaurantRequest request) {
        UserAccountEntity owner = currentUserService.requireActiveUser();
        RestaurantResponse created = restaurantService.createRestaurant(owner, request, resolveIp());
        return Response.status(Response.Status.CREATED)
            .entity(ApiResponse.ok("Restaurant created successfully", created))
            .build();
    }

    @GET
    @Path("/{restaurantId}")
    @Operation(summary = "Get full details for an owned restaurant")
    public Response getRestaurant(@PathParam("restaurantId") Long restaurantId) {
        UserAccountEntity owner = currentUserService.requireActiveUser();
        RestaurantDetailResponse detail = restaurantService.getOwnerRestaurantDetail(owner, restaurantId);
        return Response.ok(ApiResponse.ok("Restaurant details retrieved", detail)).build();
    }

    @GET
    @Path("/{restaurantId}/dashboard")
    @Operation(summary = "Get real-time overview metrics, low-stock alerts, and recent inventory activity")
    public Response getDashboard(@PathParam("restaurantId") Long restaurantId) {
        UserAccountEntity owner = currentUserService.requireActiveUser();
        RestaurantDashboardSummaryResponse summary = restaurantService.getOwnerDashboard(owner, restaurantId);
        return Response.ok(ApiResponse.ok("Restaurant dashboard loaded", summary)).build();
    }

    @GET
    @Path("/{restaurantId}/overview")
    @Operation(summary = "Get Phase 6 owner dashboard overview with real order/sales KPIs, best sellers, and low-stock alerts")
    public Response getOverview(@PathParam("restaurantId") Long restaurantId) {
        UserAccountEntity owner = currentUserService.requireActiveUser();
        OwnerDashboardOverview overview = ownerAnalyticsService.getDashboardOverview(owner, restaurantId);
        return Response.ok(ApiResponse.ok("Owner dashboard overview loaded", overview)).build();
    }

    @GET
    @Path("/{restaurantId}/analytics")
    @Operation(summary = "Get daily/weekly/monthly sales, AOV, best/least selling dishes, and sales trends")
    public Response getAnalytics(@PathParam("restaurantId") Long restaurantId) {
        UserAccountEntity owner = currentUserService.requireActiveUser();
        OwnerAnalyticsResponse analytics = ownerAnalyticsService.getAnalytics(owner, restaurantId);
        return Response.ok(ApiResponse.ok("Owner analytics loaded", analytics)).build();
    }

    @PUT
    @Path("/{restaurantId}")
    @Operation(summary = "Update an owned restaurant profile and images")
    public Response updateRestaurant(
        @PathParam("restaurantId") Long restaurantId,
        @Valid RestaurantRequest request
    ) {
        UserAccountEntity owner = currentUserService.requireActiveUser();
        RestaurantResponse updated = restaurantService.updateRestaurant(owner, restaurantId, request, resolveIp());
        return Response.ok(ApiResponse.ok("Restaurant updated successfully", updated)).build();
    }

    @POST
    @Path("/{restaurantId}/submit")
    @Consumes(MediaType.WILDCARD)
    @Operation(summary = "Submit a draft or rejected restaurant for admin approval")
    public Response submitForApproval(@PathParam("restaurantId") Long restaurantId) {
        UserAccountEntity owner = currentUserService.requireActiveUser();
        RestaurantResponse updated = restaurantService.submitForApproval(owner, restaurantId, resolveIp());
        return Response.ok(ApiResponse.ok("Restaurant submitted for admin approval", updated)).build();
    }

    @PUT
    @Path("/{restaurantId}/hours")
    @Operation(summary = "Update 7-day operating hours for an owned restaurant")
    public Response updateHours(
        @PathParam("restaurantId") Long restaurantId,
        @Valid RestaurantHoursUpdateRequest request
    ) {
        UserAccountEntity owner = currentUserService.requireActiveUser();
        List<OperatingHourView> hours = restaurantService.updateOperatingHours(owner, restaurantId, request);
        return Response.ok(ApiResponse.ok("Operating hours updated", hours)).build();
    }

    @PATCH
    @Path("/{restaurantId}/open")
    @Operation(summary = "Toggle open/closed status for an owned restaurant")
    public Response toggleOpen(
        @PathParam("restaurantId") Long restaurantId,
        @Valid ToggleStateRequest request
    ) {
        UserAccountEntity owner = currentUserService.requireActiveUser();
        RestaurantResponse updated = restaurantService.updateOpenStatus(owner, restaurantId, request.enabled());
        return Response.ok(ApiResponse.ok("Restaurant open status updated", updated)).build();
    }

    @PATCH
    @Path("/{restaurantId}/active")
    @Operation(summary = "Activate or deactivate an owned restaurant")
    public Response toggleActive(
        @PathParam("restaurantId") Long restaurantId,
        @Valid ToggleStateRequest request
    ) {
        UserAccountEntity owner = currentUserService.requireActiveUser();
        RestaurantResponse updated = restaurantService.updateActiveStatusByOwner(
            owner,
            restaurantId,
            request.enabled(),
            resolveIp()
        );
        return Response.ok(ApiResponse.ok("Restaurant active status updated", updated)).build();
    }

    private String resolveIp() {
        if (httpRequest != null && httpRequest.remoteAddress() != null) {
            return httpRequest.remoteAddress().hostAddress();
        }
        return null;
    }

    public record ToggleStateRequest(@NotNull Boolean enabled) {}
}
