-- ============================================================================
-- FoodFly Phase 1: Reference Seed Data (Non-Sensitive Platform Constants)
-- Seeds the 4 locked portal roles and the initial Chennai service area.
-- ============================================================================

INSERT INTO roles (code, name, description, is_active)
VALUES
    ('CUSTOMER', 'Customer', 'End-user portal for discovering restaurants, ordering food, and tracking deliveries', b'1'),
    ('RESTAURANT_OWNER', 'Restaurant Owner', 'Restaurant portal for managing outlet details, menus, live inventory, and orders', b'1'),
    ('DELIVERY_PARTNER', 'Delivery Partner', 'Delivery portal for receiving assignments, sharing GPS telemetry, and fulfilling orders', b'1'),
    ('ADMIN', 'Platform Administrator', 'Admin portal for governance, restaurant approvals, refunds, support, and analytics', b'1')
ON DUPLICATE KEY UPDATE
    name = VALUES(name),
    description = VALUES(description),
    is_active = VALUES(is_active);

INSERT INTO service_zones (code, name, city, state, country, currency_code, timezone, center_latitude, center_longitude, is_active)
VALUES
    ('CHENNAI_CORE', 'Chennai Metropolitan Area', 'Chennai', 'Tamil Nadu', 'India', 'INR', 'Asia/Kolkata', 13.0826800, 80.2707184, b'1')
ON DUPLICATE KEY UPDATE
    name = VALUES(name),
    city = VALUES(city),
    state = VALUES(state),
    country = VALUES(country),
    currency_code = VALUES(currency_code),
    timezone = VALUES(timezone),
    center_latitude = VALUES(center_latitude),
    center_longitude = VALUES(center_longitude),
    is_active = VALUES(is_active);
