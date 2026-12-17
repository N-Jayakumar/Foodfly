package com.foodfly.resource;

import com.foodfly.dto.ApiErrorResponse;
import com.foodfly.dto.ApiResponse;
import com.foodfly.dto.HealthStatusResponse;
import com.foodfly.service.HealthService;
import jakarta.inject.Inject;
import jakarta.validation.constraints.Pattern;
import jakarta.ws.rs.DefaultValue;
import jakarta.ws.rs.GET;
import jakarta.ws.rs.Path;
import jakarta.ws.rs.Produces;
import jakarta.ws.rs.QueryParam;
import jakarta.ws.rs.core.MediaType;
import jakarta.ws.rs.core.Response;
import org.eclipse.microprofile.openapi.annotations.Operation;
import org.eclipse.microprofile.openapi.annotations.media.Content;
import org.eclipse.microprofile.openapi.annotations.media.Schema;
import org.eclipse.microprofile.openapi.annotations.parameters.Parameter;
import org.eclipse.microprofile.openapi.annotations.responses.APIResponse;
import org.eclipse.microprofile.openapi.annotations.responses.APIResponses;
import org.eclipse.microprofile.openapi.annotations.tags.Tag;

/**
 * Platform health and database readiness endpoint under /api/v1/health.
 */
@Path("/api/v1/health")
@Produces(MediaType.APPLICATION_JSON)
@Tag(name = "System Health", description = "Live backend, MySQL connectivity, and Flyway migration verification")
public class HealthResource {

    @Inject
    HealthService healthService;

    @GET
    @Operation(
        summary = "Check backend and database health",
        description = "Verifies live Quarkus runtime status, MySQL connectivity, Flyway migration state, and seeded reference counts."
    )
    @APIResponses({
        @APIResponse(
            responseCode = "200",
            description = "Backend and MySQL database are operational",
            content = @Content(schema = @Schema(implementation = ApiResponse.class))
        ),
        @APIResponse(
            responseCode = "400",
            description = "Invalid query parameter",
            content = @Content(schema = @Schema(implementation = ApiErrorResponse.class))
        ),
        @APIResponse(
            responseCode = "503",
            description = "Backend is running but MySQL database connectivity failed",
            content = @Content(schema = @Schema(implementation = ApiResponse.class))
        )
    })
    public Response getHealth(
        @Parameter(description = "Response detail level: 'basic' or 'full'")
        @QueryParam("detail")
        @DefaultValue("full")
        @Pattern(regexp = "basic|full", message = "detail must be either 'basic' or 'full'")
        String detail
    ) {
        boolean includeDetails = "full".equals(detail);
        HealthStatusResponse health = healthService.checkHealth(includeDetails);

        if ("UP".equals(health.status())) {
            return Response.ok(ApiResponse.ok("FoodFly backend is operational", health)).build();
        }

        return Response.status(Response.Status.SERVICE_UNAVAILABLE)
            .entity(new ApiResponse<>(
                false,
                "FoodFly backend is degraded: database connectivity check failed",
                health,
                health.timestamp(),
                null
            ))
            .build();
    }
}
