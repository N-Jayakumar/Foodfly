package com.foodfly.resource;

import com.foodfly.dto.ApiResponse;
import com.foodfly.security.CurrentUserService;
import com.foodfly.security.RoleConstants;
import com.foodfly.service.SmartAssignmentService;
import jakarta.annotation.security.RolesAllowed;
import jakarta.inject.Inject;
import jakarta.ws.rs.Consumes;
import jakarta.ws.rs.GET;
import jakarta.ws.rs.POST;
import jakarta.ws.rs.Path;
import jakarta.ws.rs.PathParam;
import jakarta.ws.rs.Produces;
import jakarta.ws.rs.core.MediaType;
import jakarta.ws.rs.core.Response;
import java.util.Map;
import org.eclipse.microprofile.openapi.annotations.Operation;
import org.eclipse.microprofile.openapi.annotations.tags.Tag;

@Path("/api/v1/admin")
@Produces(MediaType.APPLICATION_JSON)
@Consumes(MediaType.APPLICATION_JSON)
@RolesAllowed(RoleConstants.ADMIN)
@Tag(name = "Smart Delivery Assignment", description = "Distance/workload-scored partner matching and timeout reassignment")
public class SmartAssignmentResource {

    @Inject
    CurrentUserService currentUserService;

    @Inject
    SmartAssignmentService smartAssignmentService;

    @POST
    @Path("/orders/{orderId}/smart-assign")
    @Consumes(MediaType.WILDCARD)
    @Operation(summary = "Assign best eligible ONLINE delivery partner to a paid order")
    public Response smartAssign(@PathParam("orderId") Long orderId) {
        currentUserService.requireActiveUser();
        return Response.ok(ApiResponse.ok(
            "Smart delivery assignment completed",
            smartAssignmentService.assignBestPartner(orderId)
        )).build();
    }

    @POST
    @Path("/assignments/process-expired")
    @Consumes(MediaType.WILDCARD)
    @Operation(summary = "Expire timed-out assignment offers and reassign where eligible")
    public Response processExpired() {
        currentUserService.requireActiveUser();
        int count = smartAssignmentService.processExpiredAssignmentsAndReassign();
        return Response.ok(ApiResponse.ok(
            "Processed expired assignments",
            Map.of("expiredProcessed", count)
        )).build();
    }

    @GET
    @Path("/orders/{orderId}/assignment-logs")
    @Operation(summary = "View smart assignment scoring and decision logs for an order")
    public Response getDecisionLogs(@PathParam("orderId") Long orderId) {
        currentUserService.requireActiveUser();
        return Response.ok(ApiResponse.ok(
            "Assignment decision logs retrieved",
            smartAssignmentService.getDecisionLogs(orderId)
        )).build();
    }
}
