package com.foodfly.service;

import java.util.Map;

/**
 * Gateway boundary for creating Razorpay Orders in TEST MODE.
 */
public interface RazorpayGatewayClient {

    RazorpayOrderResult createOrder(long amountPaise, String currency, String receipt, Map<String, String> notes);

    record RazorpayOrderResult(
        String razorpayOrderId,
        long amountPaise,
        String currency,
        String status
    ) {}
}
