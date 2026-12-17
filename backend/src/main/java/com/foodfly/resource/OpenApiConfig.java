package com.foodfly.resource;

import jakarta.ws.rs.core.Application;
import org.eclipse.microprofile.openapi.annotations.OpenAPIDefinition;
import org.eclipse.microprofile.openapi.annotations.info.Info;
import org.eclipse.microprofile.openapi.annotations.servers.Server;

/**
 * OpenAPI specification metadata for the FoodFly REST API.
 */
@OpenAPIDefinition(
    info = @Info(
        title = "FoodFly Platform API",
        version = "1.0.0-phase1",
        description = "Production-oriented REST API for FoodFly (Chennai, India). Phase 1 exposes platform health and readiness foundations."
    ),
    servers = {
        @Server(url = "http://localhost:8080", description = "Local Development Server")
    }
)
public class OpenApiConfig extends Application {
}
