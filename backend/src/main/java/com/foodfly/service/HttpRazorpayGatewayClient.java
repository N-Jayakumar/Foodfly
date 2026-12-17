package com.foodfly.service;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.foodfly.config.FoodFlyConfig;
import com.foodfly.exception.ApiException;
import com.foodfly.exception.ErrorCode;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;
import jakarta.ws.rs.core.Response;
import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.Base64;
import java.util.Map;
import org.jboss.logging.Logger;

/**
 * Official Razorpay Orders REST API client operating with backend-only Test Mode credentials.
 */
@ApplicationScoped
public class HttpRazorpayGatewayClient implements RazorpayGatewayClient {

    private static final Logger LOG = Logger.getLogger(HttpRazorpayGatewayClient.class);

    @Inject
    FoodFlyConfig foodFlyConfig;

    @Inject
    ObjectMapper objectMapper;

    private final HttpClient httpClient = HttpClient.newBuilder()
        .connectTimeout(Duration.ofSeconds(10))
        .build();

    @Override
    public RazorpayOrderResult createOrder(
        long amountPaise,
        String currency,
        String receipt,
        Map<String, String> notes
    ) {
        String keyId = foodFlyConfig.razorpay().keyId().map(String::trim).orElse("");
        String keySecret = foodFlyConfig.razorpay().keySecret().map(String::trim).orElse("");

        if (keyId.isBlank() || keySecret.isBlank()) {
            throw new ApiException(
                Response.Status.SERVICE_UNAVAILABLE,
                ErrorCode.SERVICE_UNAVAILABLE,
                "Razorpay test credentials are not configured on the server"
            );
        }

        if (!keyId.startsWith("rzp_test_")) {
            throw new ApiException(
                Response.Status.BAD_REQUEST,
                ErrorCode.BAD_REQUEST,
                "Only Razorpay TEST MODE keys (rzp_test_*) are permitted in this environment"
            );
        }

        try {
            String payloadJson = objectMapper.writeValueAsString(Map.of(
                "amount", amountPaise,
                "currency", currency,
                "receipt", receipt,
                "notes", notes == null ? Map.of() : notes
            ));

            String authHeader = "Basic " + Base64.getEncoder()
                .encodeToString((keyId + ":" + keySecret).getBytes(StandardCharsets.UTF_8));

            String baseUrl = foodFlyConfig.razorpay().apiBaseUrl().replaceAll("/+$", "");
            HttpRequest request = HttpRequest.newBuilder()
                .uri(URI.create(baseUrl + "/orders"))
                .timeout(Duration.ofSeconds(15))
                .header("Authorization", authHeader)
                .header("Content-Type", "application/json")
                .POST(HttpRequest.BodyPublishers.ofString(payloadJson, StandardCharsets.UTF_8))
                .build();

            HttpResponse<String> response = httpClient.send(request, HttpResponse.BodyHandlers.ofString());
            if (response.statusCode() < 200 || response.statusCode() >= 300) {
                LOG.warnf("Razorpay order creation failed with HTTP %d", response.statusCode());
                throw new ApiException(
                    Response.Status.BAD_GATEWAY,
                    ErrorCode.SERVICE_UNAVAILABLE,
                    "Unable to initiate Razorpay test order at this time"
                );
            }

            JsonNode root = objectMapper.readTree(response.body());
            return new RazorpayOrderResult(
                root.path("id").asText(),
                root.path("amount").asLong(amountPaise),
                root.path("currency").asText(currency),
                root.path("status").asText("created")
            );
        } catch (ApiException ex) {
            throw ex;
        } catch (IOException | InterruptedException ex) {
            if (ex instanceof InterruptedException) {
                Thread.currentThread().interrupt();
            }
            LOG.warn("Error communicating with Razorpay Orders API", ex);
            throw new ApiException(
                Response.Status.SERVICE_UNAVAILABLE,
                ErrorCode.SERVICE_UNAVAILABLE,
                "Payment gateway temporarily unreachable"
            );
        }
    }
}
