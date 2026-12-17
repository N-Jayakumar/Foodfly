# FoodFly Complete Relational Database Design

## 1. Global Database Standards

- **RDBMS:** MySQL 8.0+ (InnoDB storage engine)
- **Character Set & Collation:** `utf8mb4` / `utf8mb4_unicode_ci`
- **Timezone:** All timestamps stored strictly in **UTC** as `DATETIME(6)`. Application services convert to `Asia/Kolkata` only at presentation boundaries.
- **Monetary Precision:** All currency amounts (`INR`) use `DECIMAL(12, 2)` (and `DECIMAL(5, 2)` for tax/commission percentages). `FLOAT` and `DOUBLE` are strictly prohibited for monetary or coordinate values (`DECIMAL(10, 7)` for GPS coordinates).
- **Schema Governance:** Version-controlled via Flyway (`V1`, `V2`, ...). Hibernate ORM runs with `database.generation=validate` and never mutates production schemas.
- **Data Retention & Deletion Policy:** Financial, order, payment, refund, commission, and audit tables use `ON DELETE RESTRICT` or soft-deactivation (`is_active`, `status`) so historical records are never accidentally lost.
- **Idempotency & Duplicate Prevention:** Unique constraints (`idempotency_key`, `payment_reference`, `client_order_token`, `user_id + role_id`, etc.) prevent duplicate orders and duplicate payments.

---

## 2. Phase 1 Implemented Tables (`V1` & `V2`)

### 2.1 `roles` (Phase 1 â€” Implemented)
- **Purpose:** Canonical definition of the four locked FoodFly portals (`CUSTOMER`, `RESTAURANT_OWNER`, `DELIVERY_PARTNER`, `ADMIN`).
- **Primary Key:** `id BIGINT AUTO_INCREMENT`
- **Foreign Keys:** None
- **Required Fields & Data Types:**
  - `id BIGINT NOT NULL AUTO_INCREMENT`
  - `code VARCHAR(40) NOT NULL`
  - `name VARCHAR(80) NOT NULL`
  - `description VARCHAR(255) NOT NULL`
  - `is_active BIT(1) NOT NULL DEFAULT b'1'`
- **Relationships:** One-to-many with `user_roles`.
- **Unique Constraints:** `uq_roles_code (code)`
- **Indexes:** Primary key + unique index on `code`.
- **Timestamps:** `created_at DATETIME(6) NOT NULL`, `updated_at DATETIME(6) NOT NULL`

### 2.2 `service_zones` (Phase 1 â€” Implemented)
- **Purpose:** Geographic operating areas (seeded with `CHENNAI_CORE` for Chennai, India), defining currency, timezone, and map center.
- **Primary Key:** `id BIGINT AUTO_INCREMENT`
- **Foreign Keys:** None
- **Required Fields & Data Types:**
  - `code VARCHAR(40) NOT NULL`, `name VARCHAR(120) NOT NULL`
  - `city VARCHAR(80) NOT NULL`, `state VARCHAR(80) NOT NULL`, `country VARCHAR(80) NOT NULL`
  - `currency_code VARCHAR(3) NOT NULL DEFAULT 'INR'`, `timezone VARCHAR(64) NOT NULL DEFAULT 'Asia/Kolkata'`
  - `center_latitude DECIMAL(10, 7) NOT NULL`, `center_longitude DECIMAL(10, 7) NOT NULL`
  - `is_active BIT(1) NOT NULL DEFAULT b'1'`
- **Relationships:** One-to-many with `restaurants`, `addresses`, `peak_hour_rules`, `dynamic_fee_rules` (Phases 2â€“8).
- **Unique Constraints:** `uq_service_zones_code (code)`
- **Indexes:** `idx_service_zones_city_active (city, is_active)`
- **Timestamps:** `created_at DATETIME(6) NOT NULL`, `updated_at DATETIME(6) NOT NULL`

### 2.3 `users` (Phase 1 â€” Implemented; Auth Workflows in Phase 2)
- **Purpose:** Core authentication identity anchor shared across all four portals.
- **Primary Key:** `id BIGINT AUTO_INCREMENT`
- **Foreign Keys:** None
- **Required Fields & Data Types:**
  - `uuid VARCHAR(36) NOT NULL`
  - `email VARCHAR(190) NOT NULL`, `phone VARCHAR(20) NOT NULL`
  - `password_hash VARCHAR(255) NOT NULL`
  - `status VARCHAR(32) NOT NULL DEFAULT 'PENDING_VERIFICATION'`
  - `email_verified BIT(1) NOT NULL DEFAULT b'0'`, `phone_verified BIT(1) NOT NULL DEFAULT b'0'`
  - `last_login_at DATETIME(6) NULL`
- **Relationships:** One-to-many with `user_roles`, `addresses`, `orders`, `notifications`, `support_tickets`, `audit_logs`; one-to-one with `user_profiles`.
- **Unique Constraints:** `uq_users_uuid (uuid)`, `uq_users_email (email)`, `uq_users_phone (phone)`
- **Indexes:** `idx_users_status (status)`
- **Timestamps:** `created_at DATETIME(6) NOT NULL`, `updated_at DATETIME(6) NOT NULL`

### 2.4 `user_roles` (Phase 1 â€” Implemented)
- **Purpose:** Many-to-many assignment between `users` and `roles`.
- **Primary Key:** `id BIGINT AUTO_INCREMENT`
- **Foreign Keys:**
  - `user_id BIGINT NOT NULL -> users(id) ON DELETE RESTRICT`
  - `role_id BIGINT NOT NULL -> roles(id) ON DELETE RESTRICT`
- **Required Fields & Data Types:** `user_id`, `role_id`, `assigned_at DATETIME(6) NOT NULL`
- **Relationships:** Many-to-one to `users` and `roles`.
- **Unique Constraints:** `uq_user_roles_user_role (user_id, role_id)`
- **Indexes:** `idx_user_roles_role_id (role_id)`
- **Timestamps:** `created_at DATETIME(6) NOT NULL`, `updated_at DATETIME(6) NOT NULL`

### 2.5 `audit_logs` (Phase 1 â€” Implemented)
- **Purpose:** Immutable platform audit trail for security events, approvals, refunds, and administrative actions.
- **Primary Key:** `id BIGINT AUTO_INCREMENT`
- **Foreign Keys:** `actor_user_id BIGINT NULL -> users(id) ON DELETE SET NULL`
- **Required Fields & Data Types:**
  - `actor_role VARCHAR(40) NULL`, `action VARCHAR(80) NOT NULL`
  - `entity_type VARCHAR(80) NOT NULL`, `entity_id VARCHAR(64) NOT NULL`
  - `correlation_id VARCHAR(64) NULL`, `ip_address VARCHAR(45) NULL`, `details_json TEXT NULL`
- **Relationships:** Many-to-one optional to `users`.
- **Unique Constraints:** None (append-only log).
- **Indexes:** `idx_audit_logs_entity (entity_type, entity_id)`, `idx_audit_logs_actor_created (actor_user_id, created_at)`, `idx_audit_logs_created_at (created_at)`
- **Timestamps:** `created_at DATETIME(6) NOT NULL` (immutable, no `updated_at`)

---

## 3. Complete Domain Model Scheduled for Phases 2â€“9

All tables below are architected now so future Flyway migrations (`V3+`) extend the schema cleanly without refactoring existing Phase 1 tables.

### Phase 2: User Profiles & Addresses

| Entity / Table | Purpose | PK | Foreign Keys | Key Required Fields & Types | Relationships & Constraints | Indexes |
|---|---|---|---|---|---|---|
| `user_profiles` | Stores display name, avatar URL, preferred language, dietary preference | `id BIGINT` | `user_id -> users(id) ON DELETE RESTRICT` | `full_name VARCHAR(120) NOT NULL`, `avatar_url VARCHAR(512)`, `dietary_preference VARCHAR(32)` | 1:1 with `users`; `UNIQUE(user_id)`; `created_at`, `updated_at` UTC | `uq_user_profiles_user_id` |
| `addresses` | Customer saved delivery addresses (Chennai localities, pincodes, GPS pin) | `id BIGINT` | `user_id -> users(id) ON DELETE RESTRICT`, `service_zone_id -> service_zones(id) ON DELETE RESTRICT` | `label VARCHAR(40) NOT NULL`, `address_line1 VARCHAR(255) NOT NULL`, `locality VARCHAR(120) NOT NULL`, `city VARCHAR(80) NOT NULL`, `pincode VARCHAR(10) NOT NULL`, `latitude DECIMAL(10,7) NOT NULL`, `longitude DECIMAL(10,7) NOT NULL`, `is_default BIT(1) NOT NULL` | Many-to-one `users`, `service_zones`; `created_at`, `updated_at` UTC | `idx_addresses_user_default (user_id, is_default)`, `idx_addresses_zone (service_zone_id)` |

### Phase 3: Restaurants, Staff, Availability, Menu & Inventory

| Entity / Table | Purpose | PK | Foreign Keys | Key Required Fields & Types | Relationships & Constraints | Indexes |
|---|---|---|---|---|---|---|
| `restaurants` | Restaurant outlets in Chennai with approval, cuisine, prep time, and commission tier | `id BIGINT` | `owner_user_id -> users(id) ON DELETE RESTRICT`, `service_zone_id -> service_zones(id) ON DELETE RESTRICT` | `slug VARCHAR(140) NOT NULL`, `name VARCHAR(140) NOT NULL`, `fssai_license VARCHAR(32) NOT NULL`, `address_line VARCHAR(255) NOT NULL`, `locality VARCHAR(120) NOT NULL`, `latitude DECIMAL(10,7) NOT NULL`, `longitude DECIMAL(10,7) NOT NULL`, `avg_prep_minutes INT NOT NULL`, `min_order_amount DECIMAL(12,2) NOT NULL`, `approval_status VARCHAR(32) NOT NULL`, `rating_avg DECIMAL(3,2) NOT NULL DEFAULT 0.00`, `is_active BIT(1) NOT NULL` | `UNIQUE(slug)`, `UNIQUE(fssai_license)`; `created_at`, `updated_at` UTC | `idx_restaurants_zone_status (service_zone_id, approval_status, is_active)`, `idx_restaurants_owner (owner_user_id)` |
| `restaurant_staff` | Links owners and managers/cashiers to specific restaurant outlets | `id BIGINT` | `restaurant_id -> restaurants(id) ON DELETE RESTRICT`, `user_id -> users(id) ON DELETE RESTRICT` | `staff_role VARCHAR(32) NOT NULL` (`OWNER`, `MANAGER`, `KITCHEN`), `is_active BIT(1) NOT NULL` | `UNIQUE(restaurant_id, user_id)`; `created_at`, `updated_at` UTC | `idx_restaurant_staff_user (user_id)` |
| `restaurant_availability` | Operating schedule by day-of-week plus real-time pause/rush override | `id BIGINT` | `restaurant_id -> restaurants(id) ON DELETE CASCADE` | `day_of_week TINYINT NOT NULL`, `open_time TIME NOT NULL`, `close_time TIME NOT NULL`, `is_accepting_orders BIT(1) NOT NULL`, `rush_mode_until DATETIME(6) NULL` | `UNIQUE(restaurant_id, day_of_week)`; `created_at`, `updated_at` UTC | `idx_rest_avail_lookup (restaurant_id, is_accepting_orders)` |
| `food_categories` | Menu categories per restaurant (e.g., South Indian, Biryani, Desserts) | `id BIGINT` | `restaurant_id -> restaurants(id) ON DELETE RESTRICT` | `name VARCHAR(80) NOT NULL`, `display_order INT NOT NULL`, `is_active BIT(1) NOT NULL` | `UNIQUE(restaurant_id, name)`; `created_at`, `updated_at` UTC | `idx_food_cat_rest_order (restaurant_id, display_order)` |
| `food_items` | Catalogue dishes (80â€“100+ items across 20+ Chennai restaurants) | `id BIGINT` | `restaurant_id -> restaurants(id) ON DELETE RESTRICT`, `category_id -> food_categories(id) ON DELETE RESTRICT` | `sku VARCHAR(64) NOT NULL`, `name VARCHAR(140) NOT NULL`, `description TEXT`, `base_price DECIMAL(12,2) NOT NULL`, `diet_type VARCHAR(20) NOT NULL` (`VEG`, `NON_VEG`, `VEGAN`, `EGG`), `prep_minutes INT NOT NULL`, `image_url VARCHAR(512)`, `is_available BIT(1) NOT NULL`, `is_featured BIT(1) NOT NULL` | `UNIQUE(restaurant_id, sku)`; `created_at`, `updated_at` UTC | `idx_food_items_rest_avail (restaurant_id, is_available)`, `idx_food_items_cat (category_id)` |
| `food_customizations` | Customization groups for an item (e.g., Portion Size, Spice Level, Add-ons) | `id BIGINT` | `food_item_id -> food_items(id) ON DELETE CASCADE` | `group_name VARCHAR(80) NOT NULL`, `selection_type VARCHAR(16) NOT NULL` (`SINGLE`, `MULTIPLE`), `is_required BIT(1) NOT NULL`, `max_selections INT NOT NULL` | 1:N to `food_customization_options`; `created_at`, `updated_at` UTC | `idx_food_cust_item (food_item_id)` |
| `food_customization_options` | Individual selectable choices with price delta | `id BIGINT` | `customization_id -> food_customizations(id) ON DELETE CASCADE` | `option_name VARCHAR(80) NOT NULL`, `price_delta DECIMAL(12,2) NOT NULL DEFAULT 0.00`, `is_available BIT(1) NOT NULL` | `UNIQUE(customization_id, option_name)`; `created_at`, `updated_at` UTC | `idx_cust_opt_group (customization_id)` |
| `inventory_items` | Live stock tracking per dish (`stock_quantity`, `reserved_quantity`, low-stock threshold) | `id BIGINT` | `food_item_id -> food_items(id) ON DELETE RESTRICT` | `stock_quantity INT NOT NULL`, `reserved_quantity INT NOT NULL DEFAULT 0`, `low_stock_threshold INT NOT NULL DEFAULT 5`, `track_inventory BIT(1) NOT NULL`, `version BIGINT NOT NULL DEFAULT 0` (optimistic lock) | 1:1 with `food_items`; `UNIQUE(food_item_id)`; `created_at`, `updated_at` UTC | `idx_inventory_low_stock (track_inventory, stock_quantity)` |

### Phase 4: Customer Wishlist & Reviews

| Entity / Table | Purpose | PK | Foreign Keys | Key Required Fields & Types | Relationships & Constraints | Indexes |
|---|---|---|---|---|---|---|
| `wishlists` | Customer saved favorite restaurants and dishes | `id BIGINT` | `user_id -> users(id) ON DELETE CASCADE`, `restaurant_id -> restaurants(id) ON DELETE CASCADE`, `food_item_id -> food_items(id) ON DELETE CASCADE` | `target_type VARCHAR(20) NOT NULL` (`RESTAURANT`, `FOOD_ITEM`) | `UNIQUE(user_id, restaurant_id, food_item_id)`; `created_at` UTC | `idx_wishlists_user (user_id)` |
| `reviews` | Verified order-backed ratings & reviews for restaurants and delivery partners | `id BIGINT` | `order_id -> orders(id) ON DELETE RESTRICT`, `customer_id -> users(id) ON DELETE RESTRICT`, `restaurant_id -> restaurants(id) ON DELETE RESTRICT`, `delivery_partner_id -> users(id) ON DELETE RESTRICT` | `restaurant_rating TINYINT NOT NULL`, `delivery_rating TINYINT NULL`, `comment TEXT NULL`, `is_visible BIT(1) NOT NULL` | `UNIQUE(order_id)` (1 review per order); `created_at`, `updated_at` UTC | `idx_reviews_restaurant (restaurant_id, created_at)` |

### Phase 5: Carts, Coupons, Orders, Scheduled Orders, Payments, Refunds & Commissions

| Entity / Table | Purpose | PK | Foreign Keys | Key Required Fields & Types | Relationships & Constraints | Indexes |
|---|---|---|---|---|---|---|
| `carts` | Active single-restaurant shopping cart per customer | `id BIGINT` | `user_id -> users(id) ON DELETE CASCADE`, `restaurant_id -> restaurants(id) ON DELETE RESTRICT` | `status VARCHAR(20) NOT NULL DEFAULT 'ACTIVE'` | `UNIQUE(user_id, status)` or 1 active cart per user; `created_at`, `updated_at` UTC | `idx_carts_user (user_id)` |
| `cart_items` | Line items in customer cart with quantity and selected customizations snapshot | `id BIGINT` | `cart_id -> carts(id) ON DELETE CASCADE`, `food_item_id -> food_items(id) ON DELETE RESTRICT` | `quantity INT NOT NULL`, `unit_price DECIMAL(12,2) NOT NULL`, `customizations_json TEXT NULL` | Many-to-one `carts`, `food_items`; `created_at`, `updated_at` UTC | `idx_cart_items_cart (cart_id)` |
| `coupons` | Promotional discount rules (flat/percentage, min order, Chennai zone or restaurant scoped) | `id BIGINT` | `restaurant_id -> restaurants(id) NULL`, `service_zone_id -> service_zones(id) NULL` | `code VARCHAR(40) NOT NULL`, `discount_type VARCHAR(20) NOT NULL`, `discount_value DECIMAL(12,2) NOT NULL`, `max_discount DECIMAL(12,2) NULL`, `min_order_amount DECIMAL(12,2) NOT NULL`, `valid_from DATETIME(6) NOT NULL`, `valid_until DATETIME(6) NOT NULL`, `usage_limit INT NULL`, `per_user_limit INT NOT NULL`, `is_active BIT(1) NOT NULL` | `UNIQUE(code)`; `created_at`, `updated_at` UTC | `idx_coupons_active_window (is_active, valid_from, valid_until)` |
| `coupon_usages` | Tracks per-user coupon redemption to enforce limits | `id BIGINT` | `coupon_id -> coupons(id) ON DELETE RESTRICT`, `user_id -> users(id) ON DELETE RESTRICT`, `order_id -> orders(id) ON DELETE RESTRICT` | `discount_applied DECIMAL(12,2) NOT NULL`, `redeemed_at DATETIME(6) NOT NULL` | `UNIQUE(coupon_id, order_id)`; `created_at` UTC | `idx_coupon_usage_user (coupon_id, user_id)` |
| `orders` | Core order record with itemized bill breakdown, duplicate prevention token, and state machine | `id BIGINT` | `customer_id -> users(id) ON DELETE RESTRICT`, `restaurant_id -> restaurants(id) ON DELETE RESTRICT`, `delivery_address_id -> addresses(id) ON DELETE RESTRICT`, `coupon_id -> coupons(id) ON DELETE SET NULL`, `reordered_from_order_id -> orders(id) ON DELETE SET NULL` | `order_number VARCHAR(32) NOT NULL`, `idempotency_key VARCHAR(64) NOT NULL`, `status VARCHAR(32) NOT NULL`, `order_type VARCHAR(20) NOT NULL` (`IMMEDIATE`, `SCHEDULED`), `item_subtotal DECIMAL(12,2) NOT NULL`, `packaging_fee DECIMAL(12,2) NOT NULL`, `delivery_fee DECIMAL(12,2) NOT NULL`, `surge_fee DECIMAL(12,2) NOT NULL DEFAULT 0.00`, `tax_amount DECIMAL(12,2) NOT NULL`, `discount_amount DECIMAL(12,2) NOT NULL DEFAULT 0.00`, `grand_total DECIMAL(12,2) NOT NULL`, `delivery_address_snapshot TEXT NOT NULL`, `placed_at DATETIME(6) NOT NULL` | `UNIQUE(order_number)`, `UNIQUE(customer_id, idempotency_key)` (duplicate order prevention); `created_at`, `updated_at` UTC | `idx_orders_customer_placed (customer_id, placed_at)`, `idx_orders_rest_status (restaurant_id, status)`, `idx_orders_status (status)` |
| `order_items` | Immutable snapshot of ordered dishes, unit prices, and selected customizations | `id BIGINT` | `order_id -> orders(id) ON DELETE RESTRICT`, `food_item_id -> food_items(id) ON DELETE RESTRICT` | `item_name VARCHAR(140) NOT NULL`, `quantity INT NOT NULL`, `unit_price DECIMAL(12,2) NOT NULL`, `customization_total DECIMAL(12,2) NOT NULL DEFAULT 0.00`, `line_total DECIMAL(12,2) NOT NULL`, `customizations_snapshot TEXT NULL` | Many-to-one `orders`; `created_at` UTC | `idx_order_items_order (order_id)` |
| `scheduled_orders` | Execution window metadata for scheduled orders | `id BIGINT` | `order_id -> orders(id) ON DELETE RESTRICT` | `scheduled_for DATETIME(6) NOT NULL`, `dispatch_trigger_at DATETIME(6) NOT NULL`, `schedule_status VARCHAR(24) NOT NULL` | `UNIQUE(order_id)`; `created_at`, `updated_at` UTC | `idx_sched_dispatch (schedule_status, dispatch_trigger_at)` |
| `payments` | Payment ledger supporting duplicate payment prevention via unique `idempotency_key` & gateway ref | `id BIGINT` | `order_id -> orders(id) ON DELETE RESTRICT`, `user_id -> users(id) ON DELETE RESTRICT` | `payment_reference VARCHAR(64) NOT NULL`, `idempotency_key VARCHAR(64) NOT NULL`, `method VARCHAR(32) NOT NULL`, `provider VARCHAR(40) NOT NULL`, `provider_txn_id VARCHAR(128) NULL`, `amount DECIMAL(12,2) NOT NULL`, `currency_code VARCHAR(3) NOT NULL DEFAULT 'INR'`, `status VARCHAR(32) NOT NULL`, `paid_at DATETIME(6) NULL` | `UNIQUE(payment_reference)`, `UNIQUE(idempotency_key)`, `UNIQUE(provider, provider_txn_id)`; `created_at`, `updated_at` UTC | `idx_payments_order (order_id)`, `idx_payments_user_status (user_id, status)` |
| `refunds` | Refund workflow records linked to payment and order with admin/system approval tracking | `id BIGINT` | `order_id -> orders(id) ON DELETE RESTRICT`, `payment_id -> payments(id) ON DELETE RESTRICT`, `requested_by_user_id -> users(id) ON DELETE RESTRICT`, `approved_by_user_id -> users(id) NULL` | `refund_reference VARCHAR(64) NOT NULL`, `amount DECIMAL(12,2) NOT NULL`, `reason VARCHAR(255) NOT NULL`, `status VARCHAR(32) NOT NULL`, `provider_refund_id VARCHAR(128) NULL`, `processed_at DATETIME(6) NULL` | `UNIQUE(refund_reference)`; `created_at`, `updated_at` UTC | `idx_refunds_order (order_id)`, `idx_refunds_status (status)` |
| `commissions` | Platform commission calculation per completed order for restaurant payout reconciliation | `id BIGINT` | `order_id -> orders(id) ON DELETE RESTRICT`, `restaurant_id -> restaurants(id) ON DELETE RESTRICT` | `gross_item_total DECIMAL(12,2) NOT NULL`, `commission_rate_pct DECIMAL(5,2) NOT NULL`, `commission_amount DECIMAL(12,2) NOT NULL`, `net_restaurant_payout DECIMAL(12,2) NOT NULL`, `settlement_status VARCHAR(24) NOT NULL` | `UNIQUE(order_id)`; `created_at`, `updated_at` UTC | `idx_commissions_rest_status (restaurant_id, settlement_status)` |

### Phases 7, 8 & 9: Delivery, GPS Tracking, Peak-Hour Pricing, Notifications & Support

| Entity / Table | Purpose | PK | Foreign Keys | Key Required Fields & Types | Relationships & Constraints | Indexes |
|---|---|---|---|---|---|---|
| `delivery_partner_availability` | Real-time online/offline/busy shift state and last known GPS coordinates per partner | `id BIGINT` | `partner_user_id -> users(id) ON DELETE RESTRICT`, `service_zone_id -> service_zones(id) ON DELETE RESTRICT` | `availability_status VARCHAR(24) NOT NULL` (`OFFLINE`, `AVAILABLE`, `ON_DELIVERY`), `vehicle_type VARCHAR(24) NOT NULL`, `current_latitude DECIMAL(10,7) NULL`, `current_longitude DECIMAL(10,7) NULL`, `last_ping_at DATETIME(6) NULL` | `UNIQUE(partner_user_id)`; `created_at`, `updated_at` UTC | `idx_partner_avail_zone_status (service_zone_id, availability_status)` |
| `delivery_assignments` | Smart delivery assignment lifecycle from dispatch to customer handover | `id BIGINT` | `order_id -> orders(id) ON DELETE RESTRICT`, `partner_user_id -> users(id) ON DELETE RESTRICT` | `assignment_status VARCHAR(32) NOT NULL`, `assigned_at DATETIME(6) NOT NULL`, `accepted_at DATETIME(6) NULL`, `picked_up_at DATETIME(6) NULL`, `delivered_at DATETIME(6) NULL`, `distance_km DECIMAL(6,2) NULL`, `partner_payout DECIMAL(12,2) NOT NULL` | `UNIQUE(order_id, partner_user_id)` or active assignment constraint; `created_at`, `updated_at` UTC | `idx_deliv_assign_partner_status (partner_user_id, assignment_status)`, `idx_deliv_assign_order (order_id)` |
| `gps_location_history` | Append-only real-time GPS breadcrumb trail during active deliveries | `id BIGINT` | `partner_user_id -> users(id) ON DELETE RESTRICT`, `assignment_id -> delivery_assignments(id) ON DELETE RESTRICT` | `latitude DECIMAL(10,7) NOT NULL`, `longitude DECIMAL(10,7) NOT NULL`, `speed_kmh DECIMAL(5,2) NULL`, `heading_deg DECIMAL(5,2) NULL`, `recorded_at DATETIME(6) NOT NULL` | Many-to-one `delivery_assignments`; `created_at` UTC | `idx_gps_assign_recorded (assignment_id, recorded_at)` |
| `peak_hour_rules` | Admin-configured peak-hour surge windows and dynamic delivery fee multipliers | `id BIGINT` | `service_zone_id -> service_zones(id) ON DELETE RESTRICT` | `name VARCHAR(80) NOT NULL`, `start_time TIME NOT NULL`, `end_time TIME NOT NULL`, `base_delivery_fee DECIMAL(12,2) NOT NULL`, `per_km_fee DECIMAL(12,2) NOT NULL`, `surge_multiplier DECIMAL(4,2) NOT NULL DEFAULT 1.00`, `is_active BIT(1) NOT NULL` | Many-to-one `service_zones`; `created_at`, `updated_at` UTC | `idx_peak_rules_zone_active (service_zone_id, is_active)` |
| `notifications` | Instant multi-channel notification log (WebSocket/SSE push, email, in-app) | `id BIGINT` | `user_id -> users(id) ON DELETE RESTRICT` | `channel VARCHAR(24) NOT NULL`, `event_type VARCHAR(64) NOT NULL`, `title VARCHAR(140) NOT NULL`, `body TEXT NOT NULL`, `reference_type VARCHAR(40) NULL`, `reference_id VARCHAR(64) NULL`, `is_read BIT(1) NOT NULL DEFAULT b'0'`, `sent_at DATETIME(6) NOT NULL` | Many-to-one `users`; `created_at` UTC | `idx_notif_user_read (user_id, is_read, created_at)` |
| `support_tickets` | Customer/partner/restaurant issue tickets linked optionally to an order | `id BIGINT` | `raised_by_user_id -> users(id) ON DELETE RESTRICT`, `order_id -> orders(id) ON DELETE SET NULL`, `assigned_admin_id -> users(id) ON DELETE SET NULL` | `ticket_number VARCHAR(32) NOT NULL`, `category VARCHAR(40) NOT NULL`, `priority VARCHAR(16) NOT NULL`, `subject VARCHAR(160) NOT NULL`, `description TEXT NOT NULL`, `status VARCHAR(24) NOT NULL` | `UNIQUE(ticket_number)`; `created_at`, `updated_at` UTC | `idx_tickets_status_priority (status, priority)`, `idx_tickets_user (raised_by_user_id)` |
