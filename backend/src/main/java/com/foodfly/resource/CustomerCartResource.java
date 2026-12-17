package com.foodfly.resource;

import com.foodfly.dto.ApiResponse;
import com.foodfly.dto.CartDtos.AddCartItemRequest;
import com.foodfly.dto.CartDtos.ApplyCouponRequest;
import com.foodfly.dto.CartDtos.CartResponse;
import com.foodfly.dto.CartDtos.UpdateCartItemRequest;
import com.foodfly.entity.UserAccountEntity;
import com.foodfly.security.CurrentUserService;
import com.foodfly.security.RoleConstants;
import com.foodfly.service.CartService;
import jakarta.annotation.security.RolesAllowed;
import jakarta.inject.Inject;
import jakarta.validation.Valid;
import jakarta.ws.rs.Consumes;
import jakarta.ws.rs.DELETE;
import jakarta.ws.rs.GET;
import jakarta.ws.rs.POST;
import jakarta.ws.rs.PUT;
import jakarta.ws.rs.Path;
import jakarta.ws.rs.PathParam;
import jakarta.ws.rs.Produces;
import jakarta.ws.rs.core.MediaType;
import jakarta.ws.rs.core.Response;
import org.eclipse.microprofile.openapi.annotations.Operation;
import org.eclipse.microprofile.openapi.annotations.tags.Tag;

/**
 * Customer-only persistent cart endpoints.
 */
@Path("/api/v1/customer/cart")
@Produces(MediaType.APPLICATION_JSON)
@Consumes(MediaType.APPLICATION_JSON)
@RolesAllowed(RoleConstants.CUSTOMER)
@Tag(name = "Customer Cart", description = "Customer shopping cart management")
public class CustomerCartResource {

    @Inject
    CurrentUserService currentUserService;

    @Inject
    CartService cartService;

    @GET
    @Operation(summary = "Retrieve authenticated customer's active cart")
    public Response getCart() {
        UserAccountEntity customer = currentUserService.requireActiveUser();
        CartResponse cart = cartService.getCart(customer);
        return Response.ok(ApiResponse.ok("Cart retrieved successfully", cart)).build();
    }

    @POST
    @Path("/items")
    @Operation(summary = "Add a food item with customizations to the customer's cart")
    public Response addItem(@Valid AddCartItemRequest request) {
        UserAccountEntity customer = currentUserService.requireActiveUser();
        CartResponse cart = cartService.addItem(customer, request);
        return Response.ok(ApiResponse.ok("Item added to cart", cart)).build();
    }

    @PUT
    @Path("/items/{itemId}")
    @Operation(summary = "Update cart item quantity or customizations")
    public Response updateItem(@PathParam("itemId") Long itemId, @Valid UpdateCartItemRequest request) {
        UserAccountEntity customer = currentUserService.requireActiveUser();
        CartResponse cart = cartService.updateItem(customer, itemId, request);
        return Response.ok(ApiResponse.ok("Cart item updated", cart)).build();
    }

    @DELETE
    @Path("/items/{itemId}")
    @Operation(summary = "Remove a line item from the customer's cart")
    public Response removeItem(@PathParam("itemId") Long itemId) {
        UserAccountEntity customer = currentUserService.requireActiveUser();
        CartResponse cart = cartService.removeItem(customer, itemId);
        return Response.ok(ApiResponse.ok("Item removed from cart", cart)).build();
    }

    @DELETE
    @Operation(summary = "Clear all items from the customer's cart")
    public Response clearCart() {
        UserAccountEntity customer = currentUserService.requireActiveUser();
        CartResponse cart = cartService.clearCart(customer);
        return Response.ok(ApiResponse.ok("Cart cleared", cart)).build();
    }

    @POST
    @Path("/coupon")
    @Operation(summary = "Validate and apply a coupon code to the cart")
    public Response applyCoupon(@Valid ApplyCouponRequest request) {
        UserAccountEntity customer = currentUserService.requireActiveUser();
        CartResponse cart = cartService.applyCoupon(customer, request == null ? null : request.couponCode());
        return Response.ok(ApiResponse.ok("Coupon updated", cart)).build();
    }

    @DELETE
    @Path("/coupon")
    @Operation(summary = "Remove the applied coupon from the cart")
    public Response removeCoupon() {
        UserAccountEntity customer = currentUserService.requireActiveUser();
        CartResponse cart = cartService.applyCoupon(customer, null);
        return Response.ok(ApiResponse.ok("Coupon removed", cart)).build();
    }
}
