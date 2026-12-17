# FoodFly REST API Conventions

## 1. Base Path & Versioning

- **API Prefix:** `/api/v1`
- **Local Base URL:** `http://localhost:8080/api/v1`
- **Content Type:** `application/json` (UTF-8)
- **Timestamps:** ISO-8601 UTC (`2026-12-07T15:30:00Z`)
- **OpenAPI Specification:** `GET /q/openapi`
- **Interactive Swagger UI:** `GET /q/swagger-ui`
- **SmallRye Health Probes:** `GET /q/health`, `GET /q/health/live`, `GET /q/health/ready`

## 2. Resource Naming & HTTP Methods

- Use lowercase, plural kebab-case nouns for resource collections:
  - `/api/v1/health` (singleton system health resource)
  - `/api/v1/auth/...` (Phase 2)
  - `/api/v1/restaurants`, `/api/v1/restaurants/{restaurantId}/menu-items` (Phase 3)
  - `/api/v1/orders`, `/api/v1/payments`, `/api/v1/deliveries` (Phases 5â€“7)
- Standard HTTP methods:
  - `GET` â€” Safe, idempotent reads
  - `POST` â€” Resource creation or non-idempotent state transitions (with `Idempotency-Key` header for checkout/payment in Phase 5)
  - `PUT` â€” Full resource replacement
  - `PATCH` â€” Partial updates or state transitions (e.g., availability toggle)
  - `DELETE` â€” Resource removal or cancellation where permitted

## 3. Standard Response Envelope (`ApiResponse<T>`)

All successful responses return:

```json
{
  "success": true,
  "message": "FoodFly backend is operational",
  "data": {
    "service": "foodfly-backend",
    "status": "UP",
    "version": "0.1.0",
    "environment": "dev",
    "serviceRegion": "Chennai, India",
    "timestamp": "2026-12-07T15:30:00Z",
    "database": {
      "status": "UP",
      "engine": "MySQL 8.0.45",
      "schemaVersion": "2",
      "appliedMigrations": 2,
      "activeRolesCount": 4,
      "activeServiceZonesCount": 1
    }
  },
  "timestamp": "2026-12-07T15:30:00Z"
}
```

## 4. Standard Error & Validation Format (`ApiErrorResponse`)

All `4xx` / `5xx` responses are normalized by `GlobalExceptionMapper`:

```json
{
  "success": false,
  "errorCode": "VALIDATION_ERROR",
  "message": "Request validation failed",
  "status": 400,
  "path": "/api/v1/health",
  "timestamp": "2026-12-07T15:30:00Z",
  "fieldErrors": [
    {
      "field": "detail",
      "message": "detail must be either 'basic' or 'full'",
      "rejectedValue": "invalid"
    }
  ]
}
```

### Canonical Error Status Codes

| HTTP Status | `errorCode` | Meaning |
|---|---|---|
| `400` | `VALIDATION_ERROR` | Jakarta Bean Validation (`@Valid`, `@NotBlank`, `@Pattern`, etc.) failure |
| `400` | `BAD_REQUEST` | Malformed JSON or invalid domain argument |
| `401` | `UNAUTHORIZED` | Missing, expired, or invalid JWT (Phase 2+) |
| `403` | `FORBIDDEN` | Authenticated user lacks required portal role (Phase 2+) |
| `404` | `RESOURCE_NOT_FOUND` | Unknown endpoint or entity ID |
| `405` | `METHOD_NOT_ALLOWED` | Unsupported HTTP verb for the target route |
| `409` | `CONFLICT` | Duplicate email/phone/order idempotency conflict (Phase 2+) |
| `503` | `SERVICE_UNAVAILABLE` | Dependency failure (e.g., MySQL unreachable) |
| `500` | `INTERNAL_SERVER_ERROR` | Unexpected server error (stack trace suppressed from client) |

## 5. Pagination & Filtering Conventions (Phases 3â€“8)

Collection endpoints will standardize on query parameters and `meta` pagination metadata:
- Query params: `?page=0&size=20&sort=createdAt,desc` plus domain filters (`?city=Chennai&dietType=VEG&q=biryani`).
- `meta` block in `ApiResponse`:
  ```json
  {
    "page": 0,
    "size": 20,
    "totalElements": 84,
    "totalPages": 5
  }
  ```

## 6. Authentication & Role-Based Access Control (Implemented in Phase 2)

- **Mechanism:** Stateless RS256 JWT (`Authorization: Bearer <token>`) with `quarkus-smallrye-jwt`, opaque refresh token rotation (`refresh_tokens` table storing SHA-256 hashes), BCrypt password hashing, and live `token_version` + `status` enforcement via `SessionValidationFilter`.
- **Role Enforcement:** Jakarta Security `@RolesAllowed` mapped directly to the 4 canonical `roles.code` values:
  - `CUSTOMER` â€” Customer Portal endpoints (`/api/v1/customer/addresses/**`)
  - `RESTAURANT_OWNER` â€” Restaurant Portal endpoints (`/api/v1/restaurant/onboarding/status`, `/api/v1/restaurant/operations/status`)
  - `DELIVERY_PARTNER` â€” Delivery Portal endpoints (`/api/v1/delivery/onboarding/status`, `/api/v1/delivery/assignments/eligibility`)
  - `ADMIN` â€” Admin governance endpoints (`/api/v1/admin/users/**`, `/api/v1/admin/audit-logs`)
- **Public Endpoints:** `GET /api/v1/health`, `/q/health*`, `/q/openapi`, `/q/swagger-ui`, and `/api/v1/auth/{register/customer,register/restaurant-owner,register/delivery-partner,login,refresh,forgot-password,reset-password}`.

## 7. Phase 2 Implemented Endpoints

| Method | Path | Auth / Role | Purpose |
|---|---|---|---|
| `POST` | `/api/v1/auth/register/customer` | Public | Register Customer (`ACTIVE`) |
| `POST` | `/api/v1/auth/register/restaurant-owner` | Public | Register Restaurant Owner (`PENDING_APPROVAL`) |
| `POST` | `/api/v1/auth/register/delivery-partner` | Public | Register Delivery Partner (`PENDING_APPROVAL`) |
| `POST` | `/api/v1/auth/login` | Public | Issue JWT access &amp; refresh tokens |
| `POST` | `/api/v1/auth/refresh` | Public | Rotate refresh token for fresh JWT |
| `POST` | `/api/v1/auth/logout` | Any Authenticated Role | Revoke refresh tokens &amp; bump `token_version` |
| `POST` | `/api/v1/auth/forgot-password` | Public | Generate single-use password reset token |
| `POST` | `/api/v1/auth/reset-password` | Public | Reset password &amp; revoke active sessions |
| `GET` | `/api/v1/users/me` | Any Authenticated Role | Get current user &amp; profile |
| `PUT` | `/api/v1/users/me/profile` | Any Authenticated Role | Update permitted profile fields |
| `PUT` | `/api/v1/users/me/password` | Any Authenticated Role | Change password |
| `GET/POST` | `/api/v1/customer/addresses` | `CUSTOMER` (`ACTIVE`) | List &amp; create delivery addresses |
| `GET/PUT/DELETE` | `/api/v1/customer/addresses/{id}` | `CUSTOMER` (`ACTIVE`) | Get, update, or delete own address |
| `PATCH` | `/api/v1/customer/addresses/{id}/default` | `CUSTOMER` (`ACTIVE`) | Set sole default delivery address |
| `GET` | `/api/v1/restaurant/onboarding/status` | `RESTAURANT_OWNER` | View onboarding status |
| `GET` | `/api/v1/restaurant/operations/status` | `RESTAURANT_OWNER` (`ACTIVE`) | Operational gate (403 while pending) |
| `GET` | `/api/v1/delivery/onboarding/status` | `DELIVERY_PARTNER` | View verification status |
| `GET` | `/api/v1/delivery/assignments/eligibility` | `DELIVERY_PARTNER` (`ACTIVE`) | Eligibility gate (403 while pending) |
| `GET` | `/api/v1/admin/users` | `ADMIN` (`ACTIVE`) | Paginated user list with role/status/search |
| `GET` | `/api/v1/admin/users/{id}` | `ADMIN` (`ACTIVE`) | View user details |
| `PATCH` | `/api/v1/admin/users/{id}/status` | `ADMIN` (`ACTIVE`) | Activate, suspend, or deactivate user |
| `PATCH` | `/api/v1/admin/users/{id}/approval` | `ADMIN` (`ACTIVE`) | Approve or reject partner onboarding |
| `GET` | `/api/v1/admin/audit-logs` | `ADMIN` (`ACTIVE`) | View recent security &amp; admin audit logs |

## 8. Phase 3 Implemented Endpoints

| Method | Path | Auth / Role | Purpose |
|---|---|---|---|
| `POST` | `/api/v1/media/upload` | `RESTAURANT_OWNER` / `ADMIN` (`ACTIVE`) | Upload validated JPEG/PNG/WebP image |
| `GET` | `/api/v1/media/files/{folder}/{filename}` | Public | Serve uploaded restaurant/category/food image |
| `GET/POST` | `/api/v1/owner/restaurants` | `RESTAURANT_OWNER` (`ACTIVE`) | List owned restaurants &amp; create restaurant |
| `GET/PUT` | `/api/v1/owner/restaurants/{id}` | `RESTAURANT_OWNER` (Owner) | Get or update owned restaurant |
| `GET` | `/api/v1/owner/restaurants/{id}/dashboard` | `RESTAURANT_OWNER` (Owner) | Overview metrics, low-stock alerts, inventory history |
| `POST` | `/api/v1/owner/restaurants/{id}/submit` | `RESTAURANT_OWNER` (Owner) | Submit restaurant for admin approval |
| `PUT` | `/api/v1/owner/restaurants/{id}/hours` | `RESTAURANT_OWNER` (Owner) | Manage 7-day operating hours |
| `PATCH` | `/api/v1/owner/restaurants/{id}/open` | `RESTAURANT_OWNER` (Owner) | Toggle open/closed status |
| `PATCH` | `/api/v1/owner/restaurants/{id}/active` | `RESTAURANT_OWNER` (Owner) | Activate/deactivate owned restaurant |
| `GET/POST` | `/api/v1/owner/restaurants/{id}/categories` | `RESTAURANT_OWNER` (Owner) | List &amp; create food categories |
| `PUT/PATCH/DELETE` | `/api/v1/owner/restaurants/{id}/categories/{catId}` | `RESTAURANT_OWNER` (Owner) | Update, toggle active, or delete (with reassignment) |
| `GET/POST` | `/api/v1/owner/restaurants/{id}/foods` | `RESTAURANT_OWNER` (Owner) | Filter/search foods &amp; create dish |
| `GET/PUT/PATCH/DELETE` | `/api/v1/owner/restaurants/{id}/foods/{foodId}` | `RESTAURANT_OWNER` (Owner) | View, edit, toggle availability, or delete dish |
| `GET/POST/PUT/DELETE` | `/api/v1/owner/restaurants/{id}/foods/{foodId}/customizations` | `RESTAURANT_OWNER` (Owner) | Manage customization groups &amp; options |
| `GET` | `/api/v1/owner/restaurants/{id}/inventory` | `RESTAURANT_OWNER` (Owner) | View live stock levels (`low-stock`, `history`) |
| `POST` | `/api/v1/owner/restaurants/{id}/foods/{foodId}/inventory/adjust` | `RESTAURANT_OWNER` (Owner) | Adjust stock quantity &amp; threshold |
| `GET` | `/api/v1/admin/restaurants` | `ADMIN` (`ACTIVE`) | Search, filter, paginate all restaurants |
| `GET` | `/api/v1/admin/restaurants/{id}` | `ADMIN` (`ACTIVE`) | Full restaurant, categories &amp; menu oversight |
| `PATCH` | `/api/v1/admin/restaurants/{id}/approval` | `ADMIN` (`ACTIVE`) | Approve or reject restaurant listing |
| `PATCH` | `/api/v1/admin/restaurants/{id}/status` | `ADMIN` (`ACTIVE`) | Activate or deactivate restaurant |
| `GET` | `/api/v1/discovery/restaurants` | Public | Approved &amp; active restaurant discovery |
| `GET` | `/api/v1/discovery/restaurants/{id}` | Public | Approved restaurant details, hours &amp; categories |
| `GET` | `/api/v1/discovery/restaurants/{id}/menu` | Public | Filterable restaurant menu |
| `GET` | `/api/v1/discovery/foods/{foodId}` | Public | Dish details, customizations &amp; orderability |
| `POST` | `/api/v1/discovery/foods/{foodId}/quote` | Public | Authoritative backend customization price calculation |
