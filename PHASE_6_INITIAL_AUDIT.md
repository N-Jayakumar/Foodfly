# FoodFly â€” Phase 6 Initial Audit

**Date:** 2026-12-08
**Scope:** Audit of existing Phase 1â€“5 codebase against Phase 6 Restaurant Owner Dashboard requirements before writing any Phase 6 code.

---

## 1. Capability Classification Matrix

| Phase 6 Area | Classification | Existing Reusable Assets | Gaps to Implement |
| --- | --- | --- | --- |
| **Owner Auth & Onboarding** | **COMPLETE** | `AuthService`, `PortalOnboardingResource`, `CurrentUserService`, `RoleConstants.RESTAURANT_OWNER`, `RestaurantProfilePage`, `ProtectedRoute` | None (preserve existing behavior). |
| **Restaurant Profile, Settings, Weekly Hours & Open/Close** | **COMPLETE** | `OwnerRestaurantResource`, `RestaurantService`, `RestaurantFormPage`, `RestaurantHoursPage`, `RestaurantDashboardPage` open/close toggle | Preserve existing behavior; prevent accepting orders when closed/unapproved. |
| **Menu Management (Categories, Dishes, Customizations, Images)** | **COMPLETE** | `OwnerFoodResource`, `FoodCatalogService`, `FoodCustomizationService`, `MediaUploadResource`, `FoodCategoriesPage`, `FoodListingPage`, `FoodFormPage`, `FoodCustomizationPage` | Preserve existing CRUD; do not duplicate. |
| **Inventory Management** | **PARTIAL** | `InventoryService`, `InventoryItemEntity`, `InventoryHistoryEntity`, `InventoryManagementPage` | Verify/enforce `stockQuantity >= reservedQuantity` guard in `adjustStock`, add owner threshold configuration (`lowStockThreshold` / `trackInventory`) endpoint + UI control. |
| **Owner Dashboard Overview** | **PARTIAL** | `OwnerRestaurantResource.getDashboard`, `RestaurantDashboardSummaryResponse`, `RestaurantDashboardPage` | Add real order & sales KPIs (`totalOrders`, `todaysOrders`, `pendingOrders`, `acceptedOrders`, `preparingOrders`, `readyForPickupOrders`, `completedOrders`, `cancelledOrders`, `todaysSales`, `totalSales`, `averageOrderValue`, `bestSellingDishes`). |
| **Order Management & Lifecycle** | **MISSING** | `OrderEntity`, `OrderItemEntity`, `OrderItemCustomizationEntity`, `OrderStatus`, `OrderRepository` | Add `OrderStatus` values (`ACCEPTED`, `PREPARING`, `READY_FOR_PICKUP`, `REJECTED`, `DELIVERED`), Flyway `V7` (`order_status_history` + `customer_instructions` + `accepted_at`/`preparing_at`/`ready_at`/`cancelled_at`), `OwnerOrderService`, `OwnerOrderResource` (list, filter, search, paginate, detail, valid transitions with pessimistic locking & status history), `OwnerOrdersPage`, `OwnerOrderDetailPage`. |
| **Restaurant Analytics** | **MISSING** | `OrderEntity`, `OrderItemEntity`, `PaymentStatus.CAPTURED` | Add `OwnerAnalyticsService` / endpoint (`dailySales`, `weeklySales`, `monthlySales`, `orderCount`, `averageOrderValue`, `bestSellingFoods`, `leastSellingFoods`, `cancelledOrders`, `salesTrends`) excluding unpaid/failed/duplicate payments, plus `OwnerAnalyticsPage`. |
| **Owner Portal Navigation** | **PARTIAL** | `OwnerRestaurantSubnav`, `AppShell` | Add `Orders` and `Analytics` links in `OwnerRestaurantSubnav` and `AppShell` for `RESTAURANT_OWNER` (responsive layout, loading/empty/error states). |

---

## 2. Database & Migration Plan (Incremental Only)

- **V1â€“V6:** Untouched.
- **New Incremental Migration `V7__phase6_owner_orders_and_history.sql`:**
  - Add optional `customer_instructions` (`VARCHAR(500)`) and lifecycle timestamps (`accepted_at`, `preparing_at`, `ready_at`, `cancelled_at`, `rejection_reason`) on `orders`.
  - Create `order_status_history` table (`id`, `order_id`, `from_status`, `to_status`, `changed_by_user_id`, `actor_role`, `notes`, `created_at`) with foreign keys to `orders` and `users` and index `(order_id, created_at)`.

---

## 3. Security & Boundary Rules Confirmed

- All `/api/v1/owner/**` endpoints restricted to `@RolesAllowed(RoleConstants.RESTAURANT_OWNER)`.
- Every read and write verifies `restaurantService.requireOwnedRestaurant(owner, restaurantId)` and `order.getRestaurant().getId().equals(restaurantId)`.
- Owners cannot mark orders `DELIVERED`, cannot assign delivery partners (Phase 7), cannot mark unpaid orders paid, and cannot accept orders when the restaurant is closed, inactive, or unapproved.
