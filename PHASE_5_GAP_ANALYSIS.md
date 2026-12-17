# FoodFly Phase 5 â€” Complete Gap Analysis

> **Audit Scope:** Existing backend (`backend/`), MySQL schema (`V1`â€“`V5`), and frontend (`frontend/`) inspected prior to Phase 5 implementation.

## 1. Feature Classification Audit

| Feature | Current Status | Evidence | Required Action |
|---|---|---|---|
| **Customer Cart Entities & Persistence (`carts`, `cart_items`)** | **MISSING** | Only `V1`â€“`V5` exist (`V5` ends at `customer_wishlist_items`); no `CartEntity` or `CartRepository` | Create `V6__phase5_cart_coupons_orders_payments.sql`, `CartEntity`, `CartItemEntity`, `CartItemCustomizationEntity`, and repositories |
| **Cart REST APIs & Service Rules** | **MISSING** | No `/api/v1/customer/cart` endpoints or `CartService` exist | Implement `CustomerCartResource` & `CartService` (single-restaurant restriction, duplicate line merge, backend pricing, ownership checks, unavailability detection) |
| **Cart Frontend Page, Context & Add-to-Cart Actions** | **MISSING** | `CustomerFoodDetailPage.tsx` currently displays a Phase 4 notice (`Cart & checkout placement will be enabled in Phase 5`) | Implement `CartContext`, `cartService.ts`, `CartPage.tsx`, `CartDrawer`/badge in `AppShell.tsx`, and Add-to-Cart + restaurant-switch confirmation modal |
| **Delivery Address Selection & Ownership** | **COMPLETE** | `CustomerAddressResource` (`/api/v1/customer/addresses`), `CustomerAddressService`, `CustomerAddressesPage.tsx`, and `CustomerContext` default address selection already enforce `CUSTOMER` ownership and sole default invariant | Reuse as-is during Checkout |
| **Food Price Quote & Customization Validation** | **COMPLETE** | `FoodCustomizationService.calculatePriceQuote` & `/api/v1/discovery/foods/{foodId}/quote` validate required/min/max selections, stock limits, and `BigDecimal` unit/line totals | Reuse backend pricing logic for Cart & Checkout recalculations |
| **Inventory Deduction & Concurrency Safety** | **PARTIAL** | `InventoryService.deductStockIdempotent` handles idempotent `ORDER_DEDUCTION` (`InventoryHistoryEntity`), but lacks stock reservation & release (`ORDER_RELEASE`) for pending/failed/cancelled Razorpay checkouts | Add `reserveStockForCheckout`, `commitReservedStockIdempotent`, and `releaseReservedStockIdempotent` in `InventoryService` using pessimistic locking & idempotency keys |
| **Configurable Delivery Fee & Tax Calculation** | **MISSING** | `FoodFlyConfig` has auth, storage, bootstrap admin, and demo seed config only; no delivery fee or tax rate config or `CheckoutService` | Add `CheckoutPricingConfig` in `FoodFlyConfig` & `application.properties` and implement server-side `BigDecimal` bill calculation in `CheckoutService` |
| **Coupon Management (`coupons`, `customer_coupon_usages`)** | **MISSING** | No coupon entity, validation service, or admin/seed coupons exist | Add `CouponEntity`, `CustomerCouponUsageEntity`, `CouponService` (percentage/fixed, min order, max discount, date window, active flag, global & per-customer limits, restaurant scoping), and demo seed coupons |
| **Checkout Flow & Page** | **MISSING** | No `/checkout` route, `CheckoutPage.tsx`, `checkoutService.ts`, or `/api/v1/customer/checkout/*` endpoints | Implement `CheckoutService`, `CustomerCheckoutResource` (`/quote`, `/validate`), and `CheckoutPage.tsx` |
| **Razorpay Test-Mode Payment Integration** | **MISSING** | `pom.xml` has no Razorpay client/SDK; `backend/.env` and `.env.example` have no `RAZORPAY_*` env vars; `frontend/index.html` has no Razorpay Checkout script | Add `RazorpayConfig` in `FoodFlyConfig`, `.env.example` placeholders, official Razorpay REST client (`HttpClient` + HMAC-SHA256 `Mac` verification), `PaymentService`, `CustomerPaymentResource`, `RazorpayWebhookResource`, and frontend Checkout integration |
| **Order Creation & Immutable Snapshots (`orders`, `order_items`)** | **MISSING** | No `OrderEntity`, `OrderItemEntity`, `OrderService`, or `/api/v1/customer/orders` endpoints | Implement immutable order/item/customization/address snapshot persistence and `CustomerOrderResource` |
| **Order Confirmation & Order History Pages** | **MISSING** | No `/customer/orders`, `/customer/orders/:orderId`, or `/customer/orders/:orderId/confirmation` routes or pages | Implement `OrderConfirmationPage.tsx`, `CustomerOrdersPage.tsx`, `CustomerOrderDetailPage.tsx`, and `PaymentStatusPage.tsx` |
| **Customer Navigation & Auth/RBAC** | **COMPLETE** | `AppShell.tsx`, `ProtectedRoute.tsx`, and JWT `RolesAllowed("CUSTOMER")` work cleanly across desktop & mobile | Extend `AppShell.tsx` with `Cart` (badge) and `My Orders` links for `CUSTOMER` |

---

## 2. Summary of Reusable Phase 1â€“4 Assets

- **Reused APIs & Services:** `CustomerAddressService` & `/api/v1/customer/addresses/**`, `FoodCustomizationService.calculatePriceQuote`, `InventoryService` & `InventoryHistoryRepository`, `AuditService`, `CurrentUserService`, `GlobalExceptionMapper`, `ConstraintViolationExceptionMapper`.
- **Reused Frontend Modules:** `httpClient.ts`, `AuthContext.tsx`, `CustomerContext.tsx`, `ProtectedRoute.tsx`, `FormAlert.tsx`, `DietaryBadge`, `formatInr`, `parseApiError`.

---

## 3. Database Migration Plan (`V6__phase5_cart_coupons_orders_payments.sql`)

Preserving `V1`â€“`V5` untouched, `V6` adds:
1. `carts` (`id`, `user_id` UNIQUE, `restaurant_id`, `applied_coupon_code`, `created_at`, `updated_at`)
2. `cart_items` (`id`, `cart_id`, `food_item_id`, `quantity`, `selection_signature`, `created_at`, `updated_at`, unique `(cart_id, food_item_id, selection_signature)`)
3. `cart_item_customizations` (`id`, `cart_item_id`, `option_id`, `created_at`)
4. `coupons` (`id`, `code` UNIQUE, `description`, `discount_type`, `discount_value`, `min_order_amount`, `max_discount_amount`, `starts_at`, `expires_at`, `is_active`, `usage_limit`, `per_customer_limit`, `used_count`, `restaurant_id`, `created_at`, `updated_at`)
5. `customer_coupon_usages` (`id`, `coupon_id`, `user_id`, `order_id`, `used_at`)
6. `orders` (`id`, `order_number` UNIQUE, `user_id`, `restaurant_id`, `restaurant_name_snapshot`, `restaurant_locality_snapshot`, `delivery_address_snapshot` JSON/TEXT, `delivery_recipient_name`, `delivery_phone`, `delivery_address_line`, `subtotal_amount`, `item_discount_amount`, `coupon_code`, `coupon_discount_amount`, `delivery_fee_amount`, `tax_amount`, `tax_breakdown_json`, `total_amount`, `order_status`, `payment_status`, `idempotency_key` UNIQUE, `confirmed_at`, `created_at`, `updated_at`)
7. `order_items` (`id`, `order_id`, `food_item_id`, `food_name_snapshot`, `dietary_type_snapshot`, `unit_base_price`, `unit_customization_price`, `unit_final_price`, `quantity`, `line_total`, `created_at`)
8. `order_item_customizations` (`id`, `order_item_id`, `option_id`, `group_name_snapshot`, `option_name_snapshot`, `additional_price_snapshot`)
9. `payments` (`id`, `payment_reference` UNIQUE, `order_id` UNIQUE, `user_id`, `gateway`, `razorpay_order_id` UNIQUE, `razorpay_payment_id` UNIQUE, `razorpay_signature_verified`, `amount_paise`, `currency`, `status`, `failure_reason`, `idempotency_key` UNIQUE, `verified_at`, `created_at`, `updated_at`)
10. `payment_webhook_events` (`id`, `event_id` UNIQUE, `event_type`, `razorpay_order_id`, `razorpay_payment_id`, `payload_json`, `processed`, `processed_at`, `created_at`)
