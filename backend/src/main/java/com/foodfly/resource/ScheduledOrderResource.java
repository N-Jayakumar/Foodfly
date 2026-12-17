package com.foodfly.resource;

import com.foodfly.dto.ApiResponse;
import com.foodfly.dto.Phase9Dtos.CreateScheduledOrderRequest;
import com.foodfly.entity.UserAccountEntity;
import com.foodfly.security.CurrentUserService;
import com.foodfly.security.RoleConstants;
import com.foodfly.service.ScheduledOrderService;
import jakarta.annotation.security.RolesAllowed;
import jakarta.inject.Inject;
import jakarta.validation.Valid;
import jakarta.ws.rs.Consumes;
import jakarta.ws.rs.DELETE;
import jakarta.ws.rs.GET;
import jakarta.ws.rs.POST;
import jakarta.ws.rs.Path;
import jakarta.ws.rs.PathParam;
import jakarta.ws.rs.Produces;
import jakarta.ws.rs.core.MediaType;
import jakarta.ws.rs.core.Response;
import org.eclipse.microprofile.openapi.annotations.Operation;
import org.eclipse.microprofile.openapi.annotations.tags.Tag;

@Path("/api/v1/customer/scheduled-orders")
@Produces(MediaType.APPLICATION_JSON)
@Consumes(MediaType.APPLICATION_JSON)
@RolesAllowed(RoleConstants.CUSTOMER)
@Tag(name = "Scheduled Orders", description = "Customer future-scheduled order creation, listing, and cancellation")
public class ScheduledOrderResource {

    @Inject
    CurrentUserService currentUserService;

    @Inject
    ScheduledOrderService scheduledOrderService;

    @POST
    @Operation(summary = "Schedule an order for an eligible future date/time within restaurant operating hours")
    public Response create(@Valid CreateScheduledOrderRequest request) {
        UserAccountEntity customer = currentUserService.requireActiveUser();
        return Response.status(Response.Status.CREATED)
            .entity(ApiResponse.ok("Order scheduled", scheduledOrderService.scheduleOrder(customer, request)))
            .build();
    }

    @GET
    @Operation(summary = "List customer's scheduled orders")
    public Response list() {
        UserAccountEntity customer = currentUserService.requireActiveUser();
        return Response.ok(ApiResponse.ok("Scheduled orders retrieved", scheduledOrderService.listForCustomer(customer)))
            .build();
    }

    @DELETE
    @Path("/{id}")
    @Operation(summary = "Cancel a scheduled order before execution")
    public Response cancel(@PathParam("id") Long id) {
        UserAccountEntity customer = currentUserService.requireActiveUser();
        return Response.ok(ApiResponse.ok(
            "Scheduled order cancelled",
            scheduledOrderService.cancelScheduledOrder(customer, id)
        )).build();
    }
}
