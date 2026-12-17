package com.foodfly;

import com.foodfly.service.RazorpayGatewayClient;
import io.quarkus.test.Mock;
import jakarta.enterprise.context.ApplicationScoped;
import java.util.Map;
import java.util.UUID;

/**
 * Test-only mock boundary for external Razorpay Order Creation API calls.
 * All local persistence, pricing, stock reservation, and HMAC-SHA256 verification remain real.
 */
@Mock
@ApplicationScoped
public class MockRazorpayGatewayClient implements RazorpayGatewayClient {

    @Override
    public RazorpayOrderResult createOrder(
        long amountPaise,
        String currency,
        String receipt,
        Map<String, String> notes
    ) {
        String rzpOrderId = "order_test_" + UUID.randomUUID().toString().replace("-", "").substring(0, 14);
        return new RazorpayOrderResult(rzpOrderId, amountPaise, currency, "created");
    }
}
