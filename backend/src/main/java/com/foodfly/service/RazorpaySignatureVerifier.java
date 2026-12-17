package com.foodfly.service;

import jakarta.enterprise.context.ApplicationScoped;
import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.MessageDigest;
import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;

/**
 * Constant-time HMAC-SHA256 verifier for Razorpay checkout signatures and webhook payloads.
 */
@ApplicationScoped
public class RazorpaySignatureVerifier {

    public boolean verifyPaymentSignature(
        String razorpayOrderId,
        String razorpayPaymentId,
        String razorpaySignature,
        String keySecret
    ) {
        if (isBlank(razorpayOrderId) || isBlank(razorpayPaymentId)
            || isBlank(razorpaySignature) || isBlank(keySecret)) {
            return false;
        }
        String payload = razorpayOrderId.trim() + "|" + razorpayPaymentId.trim();
        return verifyHmacSha256Hex(payload, razorpaySignature.trim(), keySecret.trim());
    }

    public boolean verifyWebhookSignature(String rawBody, String signatureHeader, String webhookSecret) {
        if (rawBody == null || isBlank(signatureHeader) || isBlank(webhookSecret)) {
            return false;
        }
        return verifyHmacSha256Hex(rawBody, signatureHeader.trim(), webhookSecret.trim());
    }

    public String computeHmacSha256Hex(String payload, String secret) {
        try {
            Mac mac = Mac.getInstance("HmacSHA256");
            SecretKeySpec secretKeySpec = new SecretKeySpec(
                secret.getBytes(StandardCharsets.UTF_8),
                "HmacSHA256"
            );
            mac.init(secretKeySpec);
            byte[] rawHmac = mac.doFinal(payload.getBytes(StandardCharsets.UTF_8));
            StringBuilder hex = new StringBuilder(rawHmac.length * 2);
            for (byte b : rawHmac) {
                hex.append(String.format("%02x", b));
            }
            return hex.toString();
        } catch (GeneralSecurityException ex) {
            throw new IllegalStateException("Unable to initialize HMAC-SHA256 verification", ex);
        }
    }

    private boolean verifyHmacSha256Hex(String payload, String expectedHexSignature, String secret) {
        String computed = computeHmacSha256Hex(payload, secret);
        return MessageDigest.isEqual(
            computed.getBytes(StandardCharsets.UTF_8),
            expectedHexSignature.toLowerCase().getBytes(StandardCharsets.UTF_8)
        );
    }

    private boolean isBlank(String s) {
        return s == null || s.isBlank();
    }
}
