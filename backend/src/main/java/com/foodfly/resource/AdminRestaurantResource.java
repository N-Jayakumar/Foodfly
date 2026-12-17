package com.foodfly.resource;

import com.foodfly.dto.AdminApprovalDecisionRequest;
import com.foodfly.dto.ApiResponse;
import com.foodfly.dto.RestaurantDetailResponse;
import com.foodfly.dto.RestaurantResponse;
import com.foodfly.entity.RestaurantApprovalStatus;
import com.foodfly.entity.UserAccountEntity;
import com.foodfly.security.CurrentUserService;
import com.foodfly.security.RoleConstants;
import com.foodfly.service.RestaurantService;
import com.foodfly.service.RestaurantService.PagedRestaurantsResult;
import io.vertx.core.http.HttpServerRequest;
import jakarta.annotation.security.RolesAllowed;
import jakarta.inject.Inject;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import jakarta.ws.rs.Consumes;
import jakarta.ws.rs.DefaultValue;
import jakarta.ws.rs.GET;
import jakarta.ws.rs.PATCH;
import jakarta.ws.rs.Path;
import jakarta.ws.rs.PathParam;
import jakarta.ws.rs.Produces;
import jakarta.ws.rs.QueryParam;
import jakarta.ws.rs.core.Context;
import jakarta.ws.rs.core.MediaType;
import jakarta.ws.rs.core.Response;
import org.eclipse.microprofile.openapi.annotations.Operation;
import org.eclipse.microprofile.openapi.annotations.tags.Tag;

/**
 * Admin-only restaurant oversight, approval/rejection, activation, and menu monitoring endpoints.
 */
@Path("/api/v1/admin/restaurants")
@Produces(MediaType.APPLICATION_JSON)
@Consumes(MediaType.APPLICATION_JSON)
@RolesAllowed(RoleConstants.ADMIN)
@Tag(name = "Admin Restaurants", description = "Authorized administrative restaurant governance")
public class AdminRestaurantResource {

    @Inject
    CurrentUserService currentUserService;

    @Inject
    RestaurantService restaurantService;

    @Context
    HttpServerRequest httpRequest;

    @GET
    @Operation(summary = "List and filter all restaurants across the platform")
    public Response listRestaurants(
        @QueryParam("page") @DefaultValue("0") @Min(0) int page,
        @QueryParam("size") @DefaultValue("20") @Min(1) @Max(100) int size,
        @QueryParam("approvalStatus") RestaurantApprovalStatus approvalStatus,
        @QueryParam("active") Boolean active,
        @QueryParam("search") String search
    ) {
        currentUserService.requireActiveUser();
        PagedRestaurantsResult result = restaurantService.listAdminRestaurants(
            page,
            size,
            approvalStatus,
            active,
            search
        );
        return Response.ok(ApiResponse.ok("Restaurants retrieved successfully", result.items(), result.meta())).build();
    }

    @GET
    @Path("/{restaurantId}")
    @Operation(summary = "View full restaurant details, hours, categories, and menu oversight")
    public Response getRestaurantDetail(@PathParam("restaurantId") Long restaurantId) {
        currentUserService.requireActiveUser();
        RestaurantDetailResponse detail = restaurantService.getAdminRestaurantDetail(restaurantId);
        return Response.ok(ApiResponse.ok("Restaurant detail retrieved", detail)).build();
    }

    @PATCH
    @Path("/{restaurantId}/approval")
    @Operation(summary = "Approve or reject a restaurant listing")
    public Response decideApproval(
        @PathParam("restaurantId") Long restaurantId,
        @Valid AdminApprovalDecisionRequest request
    ) {
        UserAccountEntity admin = currentUserService.requireActiveUser();
        RestaurantResponse updated = restaurantService.decideApproval(admin, restaurantId, request, resolveIp());
        return Response.ok(ApiResponse.ok("Restaurant approval decision recorded", updated)).build();
    }

    @PATCH
    @Path("/{restaurantId}/status")
    @Operation(summary = "Activate or deactivate a restaurant listing")
    public Response updateActiveStatus(
        @PathParam("restaurantId") Long restaurantId,
        @Valid AdminRestaurantStatusRequest request
    ) {
        UserAccountEntity admin = currentUserService.requireActiveUser();
        RestaurantResponse updated = restaurantService.updateActiveStatusByAdmin(
            admin,
            restaurantId,
            request.active(),
            request.notes(),
            resolveIp()
        );
        return Response.ok(ApiResponse.ok("Restaurant activation status updated", updated)).build();
    }

    private String resolveIp() {
        if (httpRequest != null && httpRequest.remoteAddress() != null) {
            return httpRequest.remoteAddress().hostAddress();
        }
        return null;
    }

    public record AdminRestaurantStatusRequest(
        @NotNull(message = "Active flag is required")
        Boolean active,
        @Size(max = 500)
        String notes
    ) {}
}
