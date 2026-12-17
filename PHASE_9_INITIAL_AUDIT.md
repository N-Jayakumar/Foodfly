# FOODFLY â€” PHASE 9 INITIAL AUDIT

**Project:** FoodFly (`C:\Users\Jayakumar\OneDrive\Desktop\food_app`)
**Scope:** Pre-implementation audit of real-time GPS tracking, WebSockets, live order status, smart delivery assignment, instant notifications, and scheduled orders.

---

## 1. Feature Classification Matrix

| Feature | Status | Existing Implementation | Gaps to Implement |
|---|---|---|---|
| **Real-Time GPS Tracking** | `MISSING` | Static coordinates exist only on `RestaurantEntity` (`latitude`, `longitude`) and `ServiceZoneEntity`. No partner live location storage or customer live tracking panel. | Add `delivery_partner_locations` table (`V10`), `DeliveryLocationResource` / `GpsTrackingService` (coordinate validation, active-assignment ownership guard, privacy gate before assignment, live/stale/unavailable state calculation, stop after completion/cancellation) + frontend geolocation sharing & customer live tracker. |
| **WebSocket Infrastructure** | `MISSING` | `pom.xml` has no `quarkus-websockets-next` dependency; no WebSocket endpoints or frontend socket hook exist. | Add `quarkus-websockets-next` to `pom.xml`, `FoodFlyWebSocketEndpoint` (`/ws/realtime?token=...`) with JWT validation, channel subscription authorization (`customer:{id}`, `restaurant:{id}`, `partner:{id}`, `admin:platform`, `order:{id}`), heartbeat/ping, missed-event sync, and frontend `useRealtimeChannel` hook with REST polling fallback. |
| **Live Order Status** | `PARTIAL` | `OrderService`, `OwnerOrderService`, `DeliveryPartnerService`, `OrderStatusHistoryEntity` persist valid transitions. | Publish real-time order lifecycle events (`PLACED` â†’ `DELIVERED` / `CANCELLED` / `REJECTED`) over WebSocket only *after* `OrderStatusHistoryEntity` persists. |
| **Smart Delivery Assignment** | `PARTIAL` | Phase 7 created `delivery_partner_availability`, `delivery_assignments`, `PESSIMISTIC_WRITE` accept/reject/fail/cancel. | Add `delivery_assignment_logs` (`V10`), `SmartAssignmentService` (scoring by online status, Haversine distance to restaurant, active workload, eligibility, expiry/reassignment, transactional locking, and decision audit). |
| **Instant Notifications** | `MISSING` | No persistent notifications entity, deduplication, or unread UI exists. | Add `notifications` table (`V10`, unique `dedup_key`), `NotificationService` & `NotificationResource` (`/api/v1/notifications`, unread count, mark read, mark all read) + `NotificationBell.tsx` in `AppShell` + WebSocket push. |
| **Scheduled Orders** | `MISSING` | No scheduled order table, operating-hours validation, or background Quarkus scheduler exists (`quarkus-scheduler` not in `pom.xml`). | Add `quarkus-scheduler` to `pom.xml`, `scheduled_orders` table (`V10`), `ScheduledOrderService` & `ScheduledOrderResource` (validate future slot, restaurant operating hours, schedule limits, prevent duplicate execution, handle restaurant closure, notify customer) + `@Scheduled` processor + Customer scheduling UI. |

---

## 2. Database Plan (`V10`)

Preserve `V1`â€“`V9` unchanged. Add incremental migration `V10__phase9_realtime_integration.sql`:
1. `delivery_partner_locations`: `partner_user_id` PK (FK `users`), `assignment_id` nullable FK (`delivery_assignments`), `latitude`, `longitude`, `accuracy_meters`, `active_tracking`, `recorded_at`, `updated_at`.
2. `delivery_assignment_logs`: `id`, `order_id` FK (`orders`), `assignment_id` nullable FK, `candidate_partner_id` nullable FK (`users`), `decision`, `score`, `distance_km`, `reason`, `created_at`.
3. `notifications`: `id`, `recipient_user_id` FK (`users`), `event_type`, `title`, `message`, `resource_type`, `resource_id`, `dedup_key` UNIQUE, `is_read`, `read_at`, `created_at`.
4. `scheduled_orders`: `id`, `customer_user_id` FK (`users`), `restaurant_id` FK (`restaurants`), `address_id` FK (`customer_addresses`), `scheduled_for`, `status` (`SCHEDULED`, `PROCESSING`, `EXECUTED`, `FAILED`, `CANCELLED`), `items_json`, `coupon_code`, `customer_instructions`, `executed_order_id` nullable FK (`orders`), `failure_reason`, `processed_at`, timestamps.
