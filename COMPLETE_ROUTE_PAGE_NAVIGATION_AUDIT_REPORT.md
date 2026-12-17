# FoodFly â€” Complete Route, Page Inventory & Navigation Audit Report

**Generated:** 2026-12-15
**Scope:** Complete frontend route inventory, page component audit, footer & branding audit, navigation & RBAC audit, and production readiness comparison.
**Mode:** Audit only (no application code or database records modified).

---

## 1. Complete Route List (`frontend/src/routes/AppRoutes.tsx`)

### A. Public & Authentication Routes (12 routes)
| Route | Component | Access | Status |
|---|---|---|---|
| `/` | `HomeOrRoleRedirect` (`CustomerHomePage` or role redirect) | Public | Existing & working |
| `/home` | `HomeOrRoleRedirect` | Public | Existing & working |
| `/customer/home` | `HomeOrRoleRedirect` | Public | **Duplicate** alias of `/home` |
| `/restaurants` | `CustomerRestaurantsPage` | Public | Existing & working |
| `/restaurants/:restaurantId` | `CustomerRestaurantDetailPage` | Public | Existing & working |
| `/restaurants/:restaurantId/foods/:foodId` | `CustomerFoodDetailPage` | Public | Existing & working |
| `/login` | `LoginPage` | Public | Existing & working |
| `/register/customer` | `CustomerRegisterPage` | Public | Existing & working |
| `/register/restaurant` | `RestaurantRegisterPage` | Public | Existing & working |
| `/register/delivery` | `DeliveryRegisterPage` | Public | Existing & working |
| `/forgot-password` | `ForgotPasswordPage` | Public | Existing & working |
| `/reset-password` | `ResetPasswordPage` | Public | Existing & working |

### B. Customer Portal Routes (12 routes â€” `ProtectedRoute allowedRoles={['CUSTOMER']}`)
| Route | Component | Status |
|---|---|---|
| `/customer/profile` | `CustomerProfilePage` | Existing & working |
| `/customer/wishlist` | `CustomerWishlistPage` | Existing & working |
| `/customer/addresses` | `CustomerAddressesPage` | Existing & working |
| `/customer/cart` | `CartPage` | Existing & working |
| `/customer/checkout` | `CheckoutPage` | Existing & working |
| `/customer/payment/status` | `PaymentStatusPage` | Existing & working |
| `/customer/orders` | `CustomerOrdersPage` | Existing & working |
| `/customer/orders/:orderId` | `CustomerOrderDetailPage` | Existing & working |
| `/customer/orders/:orderId/confirmation` | `OrderConfirmationPage` | Existing & working |
| `/customer/scheduled-orders` | `CustomerScheduledOrdersPage` | Existing & working |
| `/customer/support` | `CustomerSupportPage` | Existing & working |
| `/customer/rewards` | `CustomerRewardsPage` | Existing & working |

### C. Restaurant Owner Portal Routes (14 routes â€” `ProtectedRoute allowedRoles={['RESTAURANT_OWNER']}`, lazy-loaded)
| Route | Component | Status |
|---|---|---|
| `/restaurant/profile` | `RestaurantProfilePage` | Existing & working |
| `/restaurant/dashboard` | `RestaurantDashboardPage` | Existing & working |
| `/restaurant/manage/new` | `RestaurantFormPage` | Existing & working |
| `/restaurant/manage/:restaurantId/edit` | `RestaurantFormPage` | Existing & working |
| `/restaurant/manage/:restaurantId/hours` | `RestaurantHoursPage` | Existing & working |
| `/restaurant/manage/:restaurantId/categories` | `FoodCategoriesPage` | Existing & working |
| `/restaurant/manage/:restaurantId/foods` | `FoodListingPage` | Existing & working |
| `/restaurant/manage/:restaurantId/foods/new` | `FoodFormPage` | Existing & working |
| `/restaurant/manage/:restaurantId/foods/:foodId/edit` | `FoodFormPage` | Existing & working |
| `/restaurant/manage/:restaurantId/foods/:foodId/customizations` | `FoodCustomizationPage` | Existing & working |
| `/restaurant/manage/:restaurantId/inventory` | `InventoryManagementPage` | Existing & working |
| `/restaurant/manage/:restaurantId/orders` | `OwnerOrdersPage` | Existing & working |
| `/restaurant/manage/:restaurantId/orders/:orderId` | `OwnerOrderDetailPage` | Existing & working |
| `/restaurant/manage/:restaurantId/analytics` | `OwnerAnalyticsPage` | Existing & working |

### D. Delivery Partner Portal Routes (4 routes â€” `ProtectedRoute allowedRoles={['DELIVERY_PARTNER']}`, lazy-loaded)
| Route | Component | Status |
|---|---|---|
| `/delivery/dashboard` | `DeliveryDashboardPage` | Existing & working |
| `/delivery/history` | `DeliveryHistoryPage` | Existing & working |
| `/delivery/earnings` | `DeliveryEarningsPage` | Existing & working |
| `/delivery/profile` | `DeliveryProfilePage` | Existing & working |

### E. Admin Portal Routes (11 routes â€” `ProtectedRoute allowedRoles={['ADMIN']}`, lazy-loaded)
| Route | Component | Status |
|---|---|---|
| `/admin/dashboard` | `AdminDashboardPage` | Existing & working |
| `/admin/users` | `AdminUsersPage` | Existing & working |
| `/admin/restaurants` | `AdminRestaurantsPage` | Existing & working |
| `/admin/restaurants/:restaurantId` | `AdminRestaurantDetailPage` | Existing & working |
| `/admin/delivery-partners` | `AdminDeliveryPartnersPage` | Existing & working |
| `/admin/orders` | `AdminOrdersPage` | Existing & working |
| `/admin/payments-refunds` | `AdminPaymentsRefundsPage` | Existing & working |
| `/admin/coupons` | `AdminCouponsPage` | Existing & working |
| `/admin/support-audit` | `AdminSupportAuditPage` | Existing & working |
| `/admin/analytics` | `AdminAnalyticsPage` | Existing & working |
| `/admin/profile` | `AdminProfilePage` | Existing & working |

### F. Shared / System Routes (3 routes)
| Route | Component | Access | Status |
|---|---|---|---|
| `/system-status` | `SystemHealthPage` | **Currently Public (Unprotected)** | **Needs Restriction** â€” restrict to `ADMIN` |
| `/access-denied` | `AccessDeniedPage` | Public | Existing & working |
| `*` | `NotFoundPage` | Public | Existing & working (404 page) |

---

## 2. Complete Page Inventory (`52` files in `frontend/src/pages/`)

All `52` page components are wired into `AppRoutes.tsx`:
- **Public & Auth (10):** `CustomerHomePage`, `CustomerRestaurantsPage`, `CustomerRestaurantDetailPage`, `CustomerFoodDetailPage`, `LoginPage`, `CustomerRegisterPage`, `RestaurantRegisterPage`, `DeliveryRegisterPage`, `ForgotPasswordPage`, `ResetPasswordPage`.
- **Customer Portal (12):** `CustomerProfilePage`, `CustomerWishlistPage`, `CustomerAddressesPage`, `CartPage`, `CheckoutPage`, `PaymentStatusPage`, `CustomerOrdersPage`, `CustomerOrderDetailPage`, `OrderConfirmationPage`, `CustomerScheduledOrdersPage`, `CustomerSupportPage`, `CustomerRewardsPage`.
- **Restaurant Owner Portal (12):** `RestaurantProfilePage`, `RestaurantDashboardPage`, `RestaurantFormPage`, `RestaurantHoursPage`, `FoodCategoriesPage`, `FoodListingPage`, `FoodFormPage`, `FoodCustomizationPage`, `InventoryManagementPage`, `OwnerOrdersPage`, `OwnerOrderDetailPage`, `OwnerAnalyticsPage`.
- **Delivery Partner Portal (4):** `DeliveryDashboardPage`, `DeliveryHistoryPage`, `DeliveryEarningsPage`, `DeliveryProfilePage`.
- **Admin Portal (11):** `AdminDashboardPage`, `AdminUsersPage`, `AdminRestaurantsPage`, `AdminRestaurantDetailPage`, `AdminDeliveryPartnersPage`, `AdminOrdersPage`, `AdminPaymentsRefundsPage`, `AdminCouponsPage`, `AdminSupportAuditPage`, `AdminAnalyticsPage`, `AdminProfilePage`.
- **Shared / System (3):** `SystemHealthPage`, `AccessDeniedPage`, `NotFoundPage`.

---

## 3. Footer & Operational Exposure Issues

1. **Developer Tech-Stack Text (`frontend/src/layouts/AppShell.tsx`):**
   - Displays `React + Vite + TypeScript â€¢ Quarkus + JWT + MySQL` in the global footer across all public and portal pages.
2. **Public OpenAPI / Swagger Link (`AppShell.tsx` & `application.properties`):**
   - Footer exposes `OpenAPI Docs` (`http://localhost:8080/q/swagger-ui`) publicly.
   - `backend/src/main/resources/application.properties` has `quarkus.swagger-ui.always-include=true` globally (should be disabled in `%prod`).
3. **Public System Status Link (`AppShell.tsx` & `AppRoutes.tsx`):**
   - `System Status` (`/system-status`) is linked in the public footer and accessible without authentication; should be restricted to `ADMIN` (`ProtectedRoute allowedRoles={['ADMIN']}`) and linked inside `AdminSubnav.tsx`.
4. **Missing Structured Footer:**
   - Needs a consistent FoodFly footer with FoodFly branding, short description, Explore links, role-aware Account links (hidden when logged in), Help & Support, Chennai service-area info, and copyright notice.

---

## 4. Missing, Duplicate & Unnecessary Items

- **Duplicate Route:** `/customer/home` duplicates `/home` / `/`.
- **Unused Legacy Assets:** `frontend/src/assets/foodfly-mark.svg` and `frontend/public/favicon.svg` remain unused after `foodfly-logo.png` integration.
- **Notifications View:** Notifications work across all 4 portals via `NotificationBell`, though there is no standalone `/customer/notifications` page.
- **Public About / Offers Landing:** Offers currently route to `/restaurants?tab=foods&discountedOnly=true`; no standalone `/about` page exists.

---

## 5. Navigation & RBAC Audit

- **Public Navbar:** `Home`, `Restaurants`, `Search`, `Offers`, `Login`, `Register` â€” no portal leaks.
- **Customer Navbar:** `Dashboard`, `Restaurants`, `Cart`, `Wishlist`, `My Orders`, `Profile`, `NotificationBell`, `Logout` (redirects to `/home`).
- **Owner Navbar:** `Dashboard`, `Menu Management`, `Orders`, `Inventory`, `Analytics`, `Profile`, `NotificationBell`, `Logout`. *(Note: on `/restaurant/dashboard` before selecting a restaurant ID, secondary links fallback to `/restaurant/dashboard`.)*
- **Delivery Partner Navbar:** `Dashboard`, `Assigned Deliveries`, `Delivery History`, `Earnings`, `Profile`, `NotificationBell`, `Logout`.
- **Admin Navbar + `AdminSubnav`:** `Dashboard`, `Users`, `Restaurants`, `Orders`, `Payments`, `Reports` + full 10-tab `AdminSubnav`.
- **RBAC:** `ProtectedRoute` redirects unauthenticated users to `/login` and unauthorized roles to `/access-denied`; backend enforces JWT + `@RolesAllowed` + ownership validation.

---

## 6. Design & Mobile Responsiveness Audit

- **FoodFly PNG Logo:** Integrated consistently via `FoodFlyLogo.tsx` (`object-contain aspect-square`) across Navbar, Login, Register pages, Splash Screen, and favicon.
- **Mobile Responsiveness:** Verified in Chrome DevTools (`320px`, `375px`, `768px`, `1440px`) with `0` horizontal overflow and `0` console errors.

---

## 7. Recommended Implementation Order

1. **Footer Cleanup (`AppShell.tsx`):** Replace developer tech-stack text, `OpenAPI Docs`, and `System Status` with the production FoodFly footer (branding, description, Explore, logged-out-only Account links, Help & Support, Chennai service area, copyright).
2. **Restrict Operational Endpoints (`AppRoutes.tsx`, `AdminSubnav.tsx`, `application.properties`):** Protect `/system-status` under `ADMIN` (linked from `AdminSubnav`), and set `%prod.quarkus.swagger-ui.always-include=false` + `%prod.quarkus.smallrye-openapi.enable=false`.
3. **Optional Cleanup:** Remove unused `foodfly-mark.svg` / `favicon.svg` and `/customer/home` duplicate alias if not needed.
