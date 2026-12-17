package com.foodfly.resource;

import com.foodfly.dto.ApiResponse;
import com.foodfly.dto.PaymentDtos.CreateRazorpayOrderRequest;
import com.foodfly.dto.PaymentDtos.PaymentFailureRequest;
import com.foodfly.dto.PaymentDtos.PaymentStatusView;
import com.foodfly.dto.PaymentDtos.PaymentVerificationResponse;
import com.foodfly.dto.PaymentDtos.RazorpayClientConfigResponse;
import com.foodfly.dto.PaymentDtos.RazorpayOrderCreatedResponse;
import com.foodfly.dto.PaymentDtos.VerifyRazorpayPaymentRequest;
import com.foodfly.entity.UserAccountEntity;
import com.foodfly.security.CurrentUserService;
import com.foodfly.security.RoleConstants;
import com.foodfly.service.PaymentService;
import io.vertx.core.http.HttpServerRequest;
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

/**
 * Customer Razorpay Test Mode payment creation, signature verification, and failure/cancel handling.
 */
@Path("/api/v1/customer/payments")
@Produces(MediaType.APPLICATION_JSON)
@Consumes(MediaType.APPLICATION_JSON)
@RolesAllowed(RoleConstants.CUSTOMER)
@Tag(name = "Customer Payments", description = "Razorpay Test Mode payment orchestration")
public class CustomerPaymentResource {

    @Inject
    CurrentUserService currentUserService;

    @Inject
    PaymentService paymentService;

    @GET
    @Path("/razorpay/config")
    @Operation(summary = "Return public Razorpay Test Mode configuration (never exposes secrets)")
    public Response getClientConfig() {
        currentUserService.requireActiveUser();
        RazorpayClientConfigResponse config = paymentService.getClientConfig();
        return Response.ok(ApiResponse.ok("Payment gateway configuration retrieved", config)).build();
    }

    @POST
    @Path("/razorpay/order")
    @Operation(summary = "Create pending order snapshot, reserve inventory, and initiate Razorpay order")
    public Response createRazorpayOrder(
        @Valid CreateRazorpayOrderRequest request,
        @Context HttpServerRequest httpRequest
    ) {
        UserAccountEntity customer = currentUserService.requireActiveUser();
        String ipAddress = httpRequest == null || httpRequest.remoteAddress() == null
            ? "127.0.0.1"
            : httpRequest.remoteAddress().host();
        RazorpayOrderCreatedResponse created = paymentService.createRazorpayOrder(customer, request, ipAddress);
        return Response.status(Response.Status.CREATED)
            .entity(ApiResponse.ok("Razorpay order created", created))
            .build();
    }

    @POST
    @Path("/razorpay/verify")
    @Operation(summary = "Verify Razorpay HMAC-SHA256 payment signature and confirm order")
    public Response verifyPayment(
        @Valid VerifyRazorpayPaymentRequest request,
        @Context HttpServerRequest httpRequest
    ) {
        UserAccountEntity customer = currentUserService.requireActiveUser();
        String ipAddress = httpRequest == null || httpRequest.remoteAddress() == null
            ? "127.0.0.1"
            : httpRequest.remoteAddress().host();
        PaymentVerificationResponse result = paymentService.verifyPayment(customer, request, ipAddress);
        return Response.ok(ApiResponse.ok("Payment verified and order confirmed", result)).build();
    }

    @POST
    @Path("/{paymentId}/fail")
    @Operation(summary = "Record payment failure and release reserved stock while preserving cart")
    public Response markFailed(
        @PathParam("paymentId") Long paymentId,
        @Valid PaymentFailureRequest request,
        @Context HttpServerRequest httpRequest
    ) {
        UserAccountEntity customer = currentUserService.requireActiveUser();
        String ipAddress = httpRequest == null || httpRequest.remoteAddress() == null
            ? "127.0.0.1"
            : httpRequest.remoteAddress().host();
        PaymentStatusView status = paymentService.markPaymentFailed(
            customer,
            paymentId,
            request == null ? null : request.reason(),
            ipAddress
        );
        return Response.ok(ApiResponse.ok("Payment marked as failed", status)).build();
    }

    @POST
    @Path("/{paymentId}/cancel")
    @Operation(summary = "Record payment cancellation and release reserved stock while preserving cart")
    public Response markCancelled(
        @PathParam("paymentId") Long paymentId,
        @Valid PaymentFailureRequest request,
        @Context HttpServerRequest httpRequest
    ) {
        UserAccountEntity customer = currentUserService.requireActiveUser();
        String ipAddress = httpRequest == null || httpRequest.remoteAddress() == null
            ? "127.0.0.1"
            : httpRequest.remoteAddress().host();
        PaymentStatusView status = paymentService.markPaymentCancelled(
            customer,
            paymentId,
            request == null ? null : request.reason(),
            ipAddress
        );
        return Response.ok(ApiResponse.ok("Payment cancelled", status)).build();
    }

    @GET
    @Path("/{paymentId}")
    @Operation(summary = "Retrieve payment status for the authenticated customer")
    public Response getPaymentStatus(@PathParam("paymentId") Long paymentId) {
        UserAccountEntity customer = currentUserService.requireActiveUser();
        PaymentStatusView status = paymentService.getPaymentStatus(customer, paymentId);
        return Response.ok(ApiResponse.ok("Payment status retrieved", status)).build();
    }
}
