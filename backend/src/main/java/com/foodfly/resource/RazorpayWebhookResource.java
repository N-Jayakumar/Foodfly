package com.foodfly.resource;

import com.foodfly.dto.ApiResponse;
import com.foodfly.service.PaymentService;
import io.vertx.core.http.HttpServerRequest;
import jakarta.annotation.security.PermitAll;
import jakarta.inject.Inject;
import jakarta.ws.rs.Consumes;
import jakarta.ws.rs.HeaderParam;
import jakarta.ws.rs.POST;
import jakarta.ws.rs.Path;
import jakarta.ws.rs.Produces;
import jakarta.ws.rs.core.Context;
import jakarta.ws.rs.core.MediaType;
import jakarta.ws.rs.core.Response;
import java.util.Map;
import org.eclipse.microprofile.openapi.annotations.Operation;
import org.eclipse.microprofile.openapi.annotations.tags.Tag;

/**
 * Razorpay webhook receiver enforcing HMAC-SHA256 webhook signature verification and idempotent handling.
 */
@Path("/api/v1/webhooks/razorpay")
@Produces(MediaType.APPLICATION_JSON)
@Consumes(MediaType.APPLICATION_JSON)
@PermitAll
@Tag(name = "Payment Webhooks", description = "Razorpay webhook callback endpoint")
public class RazorpayWebhookResource {

    @Inject
    PaymentService paymentService;

    @POST
    @Operation(summary = "Handle signed Razorpay webhook events idempotently")
    public Response receiveWebhook(
        String rawBody,
        @HeaderParam("X-Razorpay-Signature") String signature,
        @HeaderParam("X-Razorpay-Event-Id") String eventId,
        @Context HttpServerRequest httpRequest
    ) {
        String ipAddress = httpRequest == null || httpRequest.remoteAddress() == null
            ? "127.0.0.1"
            : httpRequest.remoteAddress().host();
        paymentService.handleWebhook(rawBody == null ? "" : rawBody, signature, eventId, ipAddress);
        return Response.ok(ApiResponse.ok("Webhook processed", Map.of("status", "ok"))).build();
    }
}
