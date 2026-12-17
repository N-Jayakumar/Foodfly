package com.foodfly.resource;

import com.foodfly.dto.AdminPortalDtos.CreateRefundRequest;
import com.foodfly.dto.ApiResponse;
import com.foodfly.dto.Phase10Dtos.CustomerSupportCreateRequest;
import com.foodfly.entity.UserAccountEntity;
import com.foodfly.security.CurrentUserService;
import com.foodfly.security.RoleConstants;
import com.foodfly.service.CustomerReviewAndSupportService;
import io.vertx.core.http.HttpServerRequest;
import jakarta.annotation.security.PermitAll;
import jakarta.annotation.security.RolesAllowed;
import jakarta.inject.Inject;
import jakarta.validation.Valid;
import jakarta.ws.rs.Consumes;
import jakarta.ws.rs.GET;
import jakarta.ws.rs.POST;
import jakarta.ws.rs.Path;
import jakarta.ws.rs.PathParam;
import jakarta.ws.rs.Produces;
import jakarta.ws.rs.core.Context;
import jakarta.ws.rs.core.MediaType;
import jakarta.ws.rs.core.Response;
import org.eclipse.microprofile.openapi.annotations.Operation;
import org.eclipse.microprofile.openapi.annotations.tags.Tag;

@Path("/api/v1")
@Produces(MediaType.APPLICATION_JSON)
@Consumes(MediaType.APPLICATION_JSON)
@Tag(name = "Customer Reviews, Support & Refunds", description = "Public restaurant reviews and customer support/refund visibility")
public class CustomerReviewAndSupportResource {

    @Inject
    CurrentUserService currentUserService;

    @Inject
    CustomerReviewAndSupportService service;

    @Context
    HttpServerRequest httpRequest;

    @GET
    @Path("/restaurants/{restaurantId}/reviews")
    @PermitAll
    @Operation(summary = "List public customer reviews for a restaurant")
    public Response listRestaurantReviews(@PathParam("restaurantId") Long restaurantId) {
        return Response.ok(ApiResponse.ok(
            "Restaurant reviews retrieved",
            service.listRestaurantReviews(restaurantId)
        )).build();
    }

    @GET
    @Path("/customer/support-tickets")
    @RolesAllowed(RoleConstants.CUSTOMER)
    @Operation(summary = "List authenticated customer's support tickets")
    public Response listMyTickets() {
        UserAccountEntity customer = currentUserService.requireActiveUser();
        return Response.ok(ApiResponse.ok("Support tickets retrieved", service.listMyTickets(customer))).build();
    }

    @POST
    @Path("/customer/support-tickets")
    @RolesAllowed(RoleConstants.CUSTOMER)
    @Operation(summary = "Create a support ticket as an authenticated customer")
    public Response createMyTicket(@Valid CustomerSupportCreateRequest request) {
        UserAccountEntity customer = currentUserService.requireActiveUser();
        return Response.status(Response.Status.CREATED)
            .entity(ApiResponse.ok("Support ticket submitted", service.createMyTicket(customer, request, resolveIp())))
            .build();
    }

    @GET
    @Path("/customer/refunds")
    @RolesAllowed(RoleConstants.CUSTOMER)
    @Operation(summary = "List authenticated customer's refund requests and statuses")
    public Response listMyRefunds() {
        UserAccountEntity customer = currentUserService.requireActiveUser();
        return Response.ok(ApiResponse.ok("Refund requests retrieved", service.listMyRefunds(customer))).build();
    }

    @POST
    @Path("/customer/refunds")
    @RolesAllowed(RoleConstants.CUSTOMER)
    @Operation(summary = "Request a refund for customer's own CAPTURED order")
    public Response requestMyRefund(@Valid CreateRefundRequest request) {
        UserAccountEntity customer = currentUserService.requireActiveUser();
        return Response.status(Response.Status.CREATED)
            .entity(ApiResponse.ok("Refund request submitted", service.requestMyRefund(customer, request, resolveIp())))
            .build();
    }

    private String resolveIp() {
        return httpRequest == null || httpRequest.remoteAddress() == null
            ? "127.0.0.1"
            : httpRequest.remoteAddress().host();
    }
}
