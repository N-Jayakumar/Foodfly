package com.foodfly.config;

import io.smallrye.config.ConfigMapping;
import io.smallrye.config.WithDefault;
import java.math.BigDecimal;
import java.util.Optional;

/**
 * Strongly-typed FoodFly platform configuration separated from business logic.
 */
@ConfigMapping(prefix = "foodfly")
public interface FoodFlyConfig {

    @WithDefault("dev")
    String environment();

    @WithDefault("Chennai, India")
    String serviceRegion();

    AuthConfig auth();

    OrdersConfig orders();

    BootstrapAdminConfig bootstrapAdmin();

    StorageConfig storage();

    DemoSeedConfig demoSeed();

    CheckoutPricingConfig checkout();

    RazorpayConfig razorpay();

    interface CheckoutPricingConfig {
        @WithDefault("35.00")
        BigDecimal baseDeliveryFee();

        @WithDefault("499.00")
        BigDecimal freeDeliveryThreshold();

        @WithDefault("25.00")
        BigDecimal minDeliveryCharge();

        @WithDefault("15.00")
        BigDecimal packagingFee();

        @WithDefault("2.50")
        BigDecimal cgstRatePercent();

        @WithDefault("2.50")
        BigDecimal sgstRatePercent();
    }

    interface RazorpayConfig {
        Optional<String> keyId();

        Optional<String> keySecret();

        Optional<String> webhookSecret();

        @WithDefault("https://api.razorpay.com/v1")
        String apiBaseUrl();
    }

    interface StorageConfig {
        @WithDefault("uploads")
        String uploadDir();

        @WithDefault("5242880")
        long maxFileSizeBytes();
    }

    interface DemoSeedConfig {
        @WithDefault("false")
        boolean enabled();

        @WithDefault("demo.owner@foodfly.local")
        String ownerEmail();

        @WithDefault("+919840000101")
        String ownerPhone();

        @WithDefault("Chennai@2026!")
        String ownerPassword();
    }

    interface AuthConfig {
        @WithDefault("900")
        long accessTokenTtlSeconds();

        @WithDefault("604800")
        long refreshTokenTtlSeconds();

        @WithDefault("900")
        long resetTokenTtlSeconds();

        @WithDefault("5")
        int maxFailedLoginAttempts();

        @WithDefault("15")
        long lockoutMinutes();

        @WithDefault("DEV_CONSOLE")
        String resetDeliveryMode();

        @WithDefault("false")
        boolean exposeDevResetToken();

        @WithDefault("http://localhost:5173/reset-password")
        String frontendResetUrl();
    }

    interface BootstrapAdminConfig {
        Optional<String> email();

        Optional<String> password();

        @WithDefault("FoodFly Platform Admin")
        String fullName();

        Optional<String> phone();
    }

    interface OrdersConfig {
        @WithDefault("PLACED,CONFIRMED")
        String cancellableStatuses();

        @WithDefault("0")
        long maxCancelMinutes();
    }
}
