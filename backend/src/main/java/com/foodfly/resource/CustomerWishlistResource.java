package com.foodfly.resource;

import com.foodfly.dto.ApiResponse;
import com.foodfly.dto.WishlistItemResponse;
import com.foodfly.entity.UserAccountEntity;
import com.foodfly.security.CurrentUserService;
import com.foodfly.security.RoleConstants;
import com.foodfly.service.WishlistService;
import io.vertx.core.http.HttpServerRequest;
import jakarta.annotation.security.RolesAllowed;
import jakarta.inject.Inject;
import jakarta.ws.rs.Consumes;
import jakarta.ws.rs.DELETE;
import jakarta.ws.rs.GET;
import jakarta.ws.rs.POST;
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
 * Customer-only persisted wishlist management endpoints enforcing per-customer ownership.
 */
@Path("/api/v1/customer/wishlist")
@Produces(MediaType.APPLICATION_JSON)
@Consumes(MediaType.APPLICATION_JSON)
@RolesAllowed(RoleConstants.CUSTOMER)
@Tag(name = "Customer Wishlist", description = "Customer saved food wishlist management")
public class CustomerWishlistResource {

    @Inject
    CurrentUserService currentUserService;

    @Inject
    WishlistService wishlistService;

    @Context
    HttpServerRequest httpRequest;

    @GET
    @Operation(summary = "List authenticated customer's persisted wishlist items")
    public Response listWishlist() {
        UserAccountEntity customer = currentUserService.requireActiveUser();
        List<WishlistItemResponse> items = wishlistService.listMyWishlist(customer);
        return Response.ok(ApiResponse.ok("Wishlist retrieved successfully", items)).build();
    }

    @POST
    @Path("/{foodId}")
    @Consumes(MediaType.WILDCARD)
    @Operation(summary = "Add a food item to authenticated customer's wishlist")
    public Response addToWishlist(@PathParam("foodId") Long foodId) {
        UserAccountEntity customer = currentUserService.requireActiveUser();
        WishlistItemResponse created = wishlistService.addToWishlist(customer, foodId, clientIp());
        return Response.status(Response.Status.CREATED)
            .entity(ApiResponse.ok("Added to wishlist", created))
            .build();
    }

    @DELETE
    @Path("/{foodId}")
    @Operation(summary = "Remove a food item from authenticated customer's wishlist by food ID")
    public Response removeFromWishlistByFoodId(@PathParam("foodId") Long foodId) {
        UserAccountEntity customer = currentUserService.requireActiveUser();
        wishlistService.removeFromWishlistByFoodId(customer, foodId, clientIp());
        return Response.ok(ApiResponse.ok("Removed from wishlist", null)).build();
    }

    @DELETE
    @Path("/items/{wishlistItemId}")
    @Operation(summary = "Remove a wishlist item by entry ID enforcing ownership")
    public Response removeWishlistEntryById(@PathParam("wishlistItemId") Long wishlistItemId) {
        UserAccountEntity customer = currentUserService.requireActiveUser();
        wishlistService.removeWishlistEntryById(customer, wishlistItemId, clientIp());
        return Response.ok(ApiResponse.ok("Wishlist item removed", null)).build();
    }

    private String clientIp() {
        return httpRequest != null && httpRequest.remoteAddress() != null
            ? httpRequest.remoteAddress().hostAddress()
            : null;
    }
}
