# FoodFly â€” Phase 7 Initial Audit

**Date:** 2026-12-08
**Scope:** Audit of existing Phase 1â€“6 codebase against Phase 7 Delivery Partner Dashboard requirements before writing any Phase 7 code.

---

## 1. Capability Classification Matrix

| Phase 7 Area | Classification | Existing Reusable Assets | Gaps to Implement |
| --- | --- | --- | --- |
| **Partner Auth & Onboarding** | **COMPLETE** | `AuthService`, `DeliveryRegisterPage`, `PortalOnboardingResource` (`/delivery/onboarding/status`, `/delivery/operations/status`), `RoleConstants.DELIVERY_PARTNER` | Preserve existing registration, login, and admin approval gate. |
| **Partner Profile & Availability** | **PARTIAL** | `UserProfileEntity` (`fullName`, `avatarUrl`, `vehicleType`, `vehicleNumber`, `drivingLicenseNumber`, `onboardingNotes`), `ProfileService`, `DeliveryProfilePage` | Add partner availability table/state (`OFFLINE`, `ONLINE`, `BUSY`) with active-delivery offline protection and profile image/document upload support. |
| **Delivery Partner Dashboard** | **MISSING** | `OrderEntity`, `UserAccountEntity` | Build `DeliveryDashboardService` / `DeliveryResource` (`/api/v1/delivery/dashboard`) + `DeliveryDashboardPage` with real KPIs (`onlineStatus`, `newAssignmentsCount`, `activeDeliveriesCount`, `completedDeliveriesCount`, `cancelledDeliveriesCount`, `todaysEarnings`, `totalEarnings`). |
| **Delivery Assignment & Concurrency** | **MISSING** | `OrderEntity` (`OrderStatus.READY_FOR_PICKUP`, `ACCEPTED`, `PREPARING`, `DELIVERED`), `RestaurantEntity` | Add Flyway `V8` (`delivery_partner_availability`, `delivery_assignments`, `delivery_earnings`), `PESSIMISTIC_WRITE` locking to prevent concurrent acceptance, expiry handling, active-delivery conflict guard, and customer privacy masking until assigned. |
| **Delivery Lifecycle (`ASSIGNED -> ACCEPTED -> PICKED_UP -> DELIVERED`)** | **MISSING** | `OrderStatus`, `OrderStatusHistoryEntity` | Enforce valid transitions, require `OrderStatus.READY_FOR_PICKUP` before `PICKED_UP`, prevent duplicate completion, record `OrderStatusHistoryEntity` & timestamps, never alter payment status or restaurant prep states directly. |
| **Earnings & Delivery History** | **MISSING** | None | Add `delivery_earnings` table (separate partner payout from customer payment total), daily/weekly/monthly earnings, delivery history, and earnings ledger endpoints + `DeliveryHistoryPage` / `DeliveryEarningsPage`. |
| **Delivery Portal Frontend & Navigation** | **PARTIAL** | `DeliveryProfilePage`, `ProtectedRoute`, `AppShell` | Add `DeliverySubnav`, update `AppShell` nav links (`Dashboard`, `Assignments`, `History`, `Earnings`, `Partner Profile`), and build responsive pages with loading/empty/error states. |

---

## 2. Database Plan (`V8__phase7_delivery_partner_portal.sql`)

- **V1â€“V7:** Untouched.
- **New Incremental Migration `V8`:**
  - `delivery_partner_availability`: `user_id` (PK/FK -> `users.id`), `availability_status` (`OFFLINE`/`ONLINE`/`BUSY`), `updated_at`.
  - `delivery_assignments`: `id`, `order_id` (`FK -> orders.id`), `delivery_partner_user_id` (`FK -> users.id`), `status` (`ASSIGNED`, `ACCEPTED`, `PICKED_UP`, `DELIVERED`, `REJECTED`, `CANCELLED`, `FAILED`, `EXPIRED`), `estimated_payout_amount` (`DECIMAL(12,2)`), `estimated_minutes`, `expires_at`, `accepted_at`, `picked_up_at`, `delivered_at`, `cancelled_at`, `failure_reason`, `notes`, `created_at`, `updated_at`.
  - `delivery_earnings`: `id`, `delivery_partner_user_id` (`FK -> users.id`), `order_id` (`UNIQUE FK -> orders.id`), `assignment_id` (`UNIQUE FK -> delivery_assignments.id`), `payout_amount` (`DECIMAL(12,2)`), `earned_at`, `notes`, `created_at`.
  - Add `picked_up_at` and `delivered_at` columns to `orders` for complete order lifecycle timestamps.
