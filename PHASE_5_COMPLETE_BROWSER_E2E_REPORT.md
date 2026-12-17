# FoodFly â€” Phase 5 Complete Customer Browser E2E Verification Report

**Date:** 2026-12-08
**Environment:** Frontend `http://localhost:5173/` | Backend `http://localhost:8080/` | Chrome MCP `http://127.0.0.1:9222` (`Chrome/158.0.8127.108`) | MySQL `foodfly_db` (Flyway `V1â€“V6`)
**Status:** **Parts Aâ€“E & Payment Guard (Part F) PASSED in Live Chrome** | **Live Razorpay Sandbox Checkout & Post-Payment Order Creation (Parts F/G) BLOCKED** (Razorpay Test Mode credentials not configured in `backend/.env`)

---

## 1. Part A â€” Browser & Application Verification â€” **PASS**

- `chrome-devtools:list_pages` & `select_page` attached to the live Chrome session on `http://127.0.0.1:9222`.
- Navigated to `http://localhost:5173/`:
  - Page title: `FoodFly â€” Platform Foundation & System Health`
  - Live health telemetry rendered: `Connected`, `foodfly-backend (UP)`, `MYSQL DATABASE: UP (MySQL 8.0.45)`, `FLYWAY MIGRATIONS: Schema v6 (6 applied migrations)`.
- **Console & Network:** 0 uncaught JavaScript errors; 0 unexpected failed network requests (only the 3 intentional negative-test API responses: `409 Conflict` on cross-restaurant cart add, `400 Bad Request` on `BADCODE99`, and `400 Bad Request` on `CHENNAI15` under minimum order amount).

---

## 2. Part B â€” Customer Authentication & RBAC â€” **PASS**

- **Unauthenticated Protection:** Navigating to `http://localhost:5173/customer/cart` while logged out redirected immediately to `http://localhost:5173/login`.
- **Registration & Login:** Registered dedicated test customer (`p5e2e_2041@foodfly.test`) at `/register/customer` -> redirected to `/login` with `"Customer account created successfully. Please sign in to continue."` -> signed in -> redirected to `/home`.
- **Authenticated Navigation:** Verified customer menu links: `Home`, `Restaurants`, `Wishlist`, `Cart`, `My Orders`, `My Profile`, `Saved Addresses`, and `Logout`.
- **Logout:** Clicking `Logout (Phase5 E2E Customer)` cleared session and navigated to `/login`.

---

## 3. Part C â€” Cart Workflow â€” **PASS**

- Opened `Chennai Spice House` (`/restaurants/14`) -> `Chicken Dum Biryani` (`/restaurants/14/foods/20`).
- Selected customization `Extra Raita & Salna (+â‚¹30.00)` alongside default `Regular Plate (+â‚¹0.00)` -> backend quote updated live from `â‚¹249.00` to `â‚¹279.00`.
- Added `Chicken Dum Biryani` (`â‚¹279.00`) and `Chicken 65` (`/restaurants/14/foods/22`, `â‚¹189.00`) to cart.
- **Single-Restaurant Cart Restriction:** Navigated to `Madras Tiffin Corner` (`/restaurants/15`) -> `Masala Dosa` (`/restaurants/15/foods/31`) -> clicked `Add to Cart` -> backend returned `409 Conflict` and UI displayed:
  `"Your cart contains items from Chennai Spice House. Replace your cart to add items from Madras Tiffin Corner."` with `Replace Cart & Add` and `Keep Existing Cart` buttons. Clicked `Keep Existing Cart`.
- **Cart Quantity & Removal (`/customer/cart`):**
  - Verified `Items (2)`, `Item Savings: -â‚¹62.00`, `Subtotal: â‚¹468.00`.
  - Increased `Chicken Dum Biryani` quantity to `2` (`â‚¹558.00`, `Subtotal: â‚¹747.00`), decreased back to `1` (`â‚¹468.00`), and removed `Chicken 65` (`"Item removed from cart."`, `Subtotal: â‚¹279.00`).
- **Persistence After Page Reload:** Reloaded `/customer/cart` (`navigate_page(type="reload")`); `Chicken Dum Biryani`, `Extra Raita & Salna (+â‚¹30.00)`, `â‚¹279.00`, and applied coupon persisted from MySQL.

---

## 4. Part D â€” Coupon Workflow â€” **PASS**

- Inspected available coupons on `/customer/cart`: `WELCOME50` and `CHENNAI15`.
- **Invalid Coupon:** Entered `BADCODE99` -> `"Invalid coupon code 'BADCODE99'"`.
- **Ineligible Coupon:** Clicked `CHENNAI15` (min â‚¹299.00 on â‚¹279.00 subtotal) -> `"Minimum order amount of INR 299.00 is required to apply 'CHENNAI15'"`.
- **Valid Coupon & Removal:** Applied `WELCOME50` -> `"Coupon WELCOME50 applied."` -> removed coupon -> `"Coupon removed."` -> re-applied `WELCOME50` for checkout.

---

## 5. Part E â€” Address & Checkout â€” **PASS**

- Created dedicated Chennai address at `/customer/addresses` (`Flat 3A, Lotus Residency, 2nd Main Road, Adyar, Chennai - 600020`, `HOME`, `Default`).
- Proceeded to `/customer/checkout` and verified authoritative backend bill breakdown:
  - `Item Subtotal`: `â‚¹279.00`
  - `Coupon (WELCOME50)`: `-â‚¹50.00`
  - `Delivery Fee`: `â‚¹35.00`
  - `Packaging Fee`: `â‚¹15.00`
  - `CGST (2.5%)`: `â‚¹6.10`
  - `SGST (2.5%)`: `â‚¹6.10`
  - `Total Payable`: `â‚¹291.20`
- **Screenshot Evidence:** `C:/Users/Jayakumar/.gemini/antigravity/brain/5bf143fc-49ff-40da-a8fb-3cdf89aa6e0e/.system_generated/steps/1784/media_0.png`

---

## 6. Part F & Part G â€” Payment & Order Workflow â€” **SAFE GUARD VERIFIED / SANDBOX BLOCKED**

- **Missing Credentials Handling (PASS):** Checkout UI displayed `"Razorpay Test Mode keys (RAZORPAY_KEY_ID / RAZORPAY_KEY_SECRET) are not configured on the server."` and kept `Pay â‚¹291.20 (Razorpay Test)` **disabled**. No false payment success or unverified order was created.
- **Orders History & Recovery UI (PASS):**
  - `/customer/orders` showed `"No orders yet"` (0 duplicate/phantom orders).
  - `/customer/payment/status?status=cancelled` rendered `"Payment Cancelled â€” Your cart items are preserved and any reserved stock has been released. You can retry payment anytime."` with `Retry Checkout`, `View Cart`, and `My Orders` links.
- **Live Razorpay Sandbox Checkout, Webhook Delivery & Post-Payment Order Creation (BLOCKED):** Blocked until `RAZORPAY_KEY_ID`, `RAZORPAY_KEY_SECRET`, and `RAZORPAY_WEBHOOK_SECRET` are configured in `backend/.env`. (Note: Server-side HMAC-SHA256 verification, webhook deduplication, inventory commit, and order snapshot creation remain verified in automated `@QuarkusTest` suite `Phase5OrderAndPaymentTest`.)
