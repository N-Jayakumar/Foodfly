# FOODFLY â€” PHASE 8 INITIAL AUDIT

**Project:** FoodFly (`C:\Users\Jayakumar\OneDrive\Desktop\food_app`)
**Scope:** Pre-implementation audit of all existing Admin Portal backend APIs, entities, migrations, and frontend routes/pages.

---

## 1. Feature Classification Matrix

| Requirement | Status | Existing Implementation | Gaps to Implement |
|---|---|---|---|
| **Admin Auth & RBAC** | `COMPLETE` | `AuthResource`, `AdminBootstrapRunner`, `@RolesAllowed("ADMIN")`, `currentUserService.requireActiveUser()`, `ProtectedRoute` (`allowedRoles={['ADMIN']}`), primary admin protection in `AdminUserService` | Preserve as-is; add cross-role security tests for all new Phase 8 endpoints |
| **Admin Dashboard Overview** | `MISSING` | No `/api/v1/admin/overview` or `/admin/dashboard` page; `AuthContext` redirects `ADMIN` to `/admin/users` | Add `GET /api/v1/admin/overview` (with `from`/`to` date-range filters) + `AdminDashboardPage.tsx`, update `AuthContext` default route to `/admin/dashboard` |
| **User Management** | `COMPLETE` | `AdminUserResource` (`/users`, `/users/{id}`, `/users/{id}/status`, `/users/{id}/approval`), `AdminUserService`, `AdminUsersPage.tsx` | Reuse as-is (search, role filter, status filter, activate/suspend, primary admin protection) |
| **Restaurant Management** | `COMPLETE` | `AdminRestaurantResource` (`/restaurants`, `/restaurants/{id}`, `/approval`, `/status`), `AdminRestaurantsPage.tsx`, `AdminRestaurantDetailPage.tsx` | Reuse existing endpoints/pages; add restaurant performance aggregation in Admin Analytics |
| **Delivery Partner Management** | `PARTIAL` | `AdminUserResource` handles `DELIVERY_PARTNER` approval/status via `/users/{id}/approval` & `/users/{id}/status` | Add dedicated `/api/v1/admin/delivery-partners` overview (vehicle/license details, availability status, completed/cancelled metrics, history) + `AdminDeliveryPartnersPage.tsx` |
| **Order Management** | `MISSING` | `OrderEntity`, `OrderItemEntity`, `OrderStatusHistoryEntity` exist, but no admin-wide search/filter/detail endpoints | Add `GET /api/v1/admin/orders`, `GET /api/v1/admin/orders/{id}` (with customer/restaurant/partner associations, timeline, payment/refund status, cancellation reason) + `AdminOrdersPage.tsx` |
| **Payment & Refund Management** | `MISSING` | `PaymentEntity` (`PaymentStatus` has `CREATED..CANCELLED`), `PaymentWebhookEventEntity` exist, but no admin transaction list, refund entity/workflow, or reconciliation view | Add `refund_requests` table (`V9`), `RefundRequestEntity`, `PaymentStatus.REFUNDED`/`PARTIALLY_REFUNDED` if needed, `GET /api/v1/admin/payments`, `GET /api/v1/admin/refunds`, `POST /api/v1/admin/refunds`, `PATCH /api/v1/admin/refunds/{id}/decision` (duplicate refund guard, never mark gateway-completed without gateway confirmation) + `AdminPaymentsRefundsPage.tsx` |
| **Coupon & Promotion Management** | `PARTIAL` | `CouponEntity` & `CustomerCouponUsageEntity` exist (`V6`) for customer checkout, but no admin CRUD endpoints or UI | Extend `CouponEntity` if needed (`categoryName` or optional `restaurant_id` already exists), add `GET/POST/PUT/PATCH /api/v1/admin/coupons` (create, edit, disable, validity, limits, duplicate code prevention) + `AdminCouponsPage.tsx` |
| **Support & Audit Logs** | `PARTIAL` | `AdminUserResource` has `GET /api/v1/admin/audit-logs` and `AuditLogEntity`; no support ticket entity/API/UI exists | Add `support_tickets` table (`V9`), `SupportTicketEntity`, `GET/POST/PATCH /api/v1/admin/support-tickets` + `GET /api/v1/admin/audit-logs` filterable UI (`AdminSupportAuditPage.tsx`) |
| **Platform Analytics** | `MISSING` | Only `OwnerAnalyticsService` exists for single restaurants | Add `GET /api/v1/admin/analytics` (sales trends, order trends, restaurant performance, delivery performance, customer activity, cancellation/refund trends) + `AdminAnalyticsPage.tsx` |
| **Admin Navigation** | `PARTIAL` | `AppShell.tsx` has `Admin Users`, `Admin Restaurants`, `Admin Profile` | Add `AdminSubnav.tsx` and links for `Dashboard`, `Users`, `Restaurants`, `Delivery Partners`, `Orders`, `Payments & Refunds`, `Coupons`, `Support & Audit`, `Analytics`, `Profile` |

---

## 2. Database Plan (`V9`)

Preserve `V1`â€“`V8` unchanged. Add incremental migration `V9__phase8_admin_portal.sql`:
1. `coupons`: add `category_name VARCHAR(80) NULL` for optional category restriction.
2. `refund_requests`: `id`, `order_id` FK (`orders`), `payment_id` FK (`payments`), `requested_by_user_id` FK (`users`), `reviewed_by_admin_id` FK (`users`), `amount_paise BIGINT`, `status VARCHAR(32)` (`REQUESTED`, `APPROVED_PENDING_GATEWAY`, `REJECTED`, `COMPLETED`, `FAILED`), `reason`, `admin_notes`, `gateway_refund_id`, `reviewed_at`, `completed_at`, timestamps, unique/index constraints for duplicate refund prevention.
3. `support_tickets`: `id`, `ticket_number` unique, `user_id` FK (`users`), `order_id` nullable FK (`orders`), `subject`, `description`, `category`, `priority`, `status` (`OPEN`, `IN_PROGRESS`, `RESOLVED`, `CLOSED`), `assigned_admin_id` nullable FK (`users`), `admin_notes`, `resolution_notes`, `resolved_at`, timestamps.
