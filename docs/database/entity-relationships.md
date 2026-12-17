# FoodFly Entity Relationship Diagram

## 1. Phase 1 Implemented Core Schema (`V1__init_core_foundation.sql`)

```mermaid
erDiagram
    ROLES {
        bigint id PK
        varchar code UK
        varchar name
        varchar description
        bit is_active
        datetime created_at
        datetime updated_at
    }

    SERVICE_ZONES {
        bigint id PK
        varchar code UK
        varchar name
        varchar city
        varchar state
        varchar country
        varchar currency_code
        varchar timezone
        decimal center_latitude
        decimal center_longitude
        bit is_active
        datetime created_at
        datetime updated_at
    }

    USERS {
        bigint id PK
        varchar uuid UK
        varchar email UK
        varchar phone UK
        varchar password_hash
        varchar status
        bit email_verified
        bit phone_verified
        datetime last_login_at
        datetime created_at
        datetime updated_at
    }

    USER_ROLES {
        bigint id PK
        bigint user_id FK
        bigint role_id FK
        datetime assigned_at
        datetime created_at
        datetime updated_at
    }

    AUDIT_LOGS {
        bigint id PK
        bigint actor_user_id FK
        varchar actor_role
        varchar action
        varchar entity_type
        varchar entity_id
        varchar correlation_id
        varchar ip_address
        text details_json
        datetime created_at
    }

    USERS ||--o{ USER_ROLES : "has"
    ROLES ||--o{ USER_ROLES : "assigned_via"
    USERS ||--o{ AUDIT_LOGS : "triggers"
```

## 2. Complete Platform Domain Relationships (Phases 1â€“9)

```mermaid
erDiagram
    USERS ||--|| USER_PROFILES : "has"
    USERS ||--o{ ADDRESSES : "saves"
    SERVICE_ZONES ||--o{ ADDRESSES : "contains"
    SERVICE_ZONES ||--o{ RESTAURANTS : "operates_in"
    SERVICE_ZONES ||--o{ PEAK_HOUR_RULES : "applies"

    USERS ||--o{ RESTAURANTS : "owns"
    RESTAURANTS ||--o{ RESTAURANT_STAFF : "employs"
    RESTAURANTS ||--o{ RESTAURANT_AVAILABILITY : "schedules"
    RESTAURANTS ||--o{ FOOD_CATEGORIES : "organizes"
    FOOD_CATEGORIES ||--o{ FOOD_ITEMS : "contains"
    FOOD_ITEMS ||--|| INVENTORY_ITEMS : "tracks"
    FOOD_ITEMS ||--o{ FOOD_CUSTOMIZATIONS : "offers"
    FOOD_CUSTOMIZATIONS ||--o{ FOOD_CUSTOMIZATION_OPTIONS : "lists"

    USERS ||--o{ WISHLISTS : "bookmarks"
    USERS ||--o| CARTS : "maintains"
    CARTS ||--o{ CART_ITEMS : "holds"

    USERS ||--o{ ORDERS : "places"
    RESTAURANTS ||--o{ ORDERS : "fulfills"
    ORDERS ||--o{ ORDER_ITEMS : "contains"
    ORDERS ||--o| SCHEDULED_ORDERS : "schedules"
    ORDERS ||--o{ PAYMENTS : "paid_by"
    PAYMENTS ||--o{ REFUNDS : "refunded_via"
    ORDERS ||--o| COMMISSIONS : "settles"
    COUPONS ||--o{ COUPON_USAGES : "tracked_by"
    ORDERS ||--o| COUPON_USAGES : "applies"

    ORDERS ||--o{ DELIVERY_ASSIGNMENTS : "dispatched_via"
    USERS ||--o| DELIVERY_PARTNER_AVAILABILITY : "reports"
    USERS ||--o{ DELIVERY_ASSIGNMENTS : "delivers"
    DELIVERY_ASSIGNMENTS ||--o{ GPS_LOCATION_HISTORY : "streams"

    ORDERS ||--o| REVIEWS : "rated_by"
    USERS ||--o{ NOTIFICATIONS : "receives"
    USERS ||--o{ SUPPORT_TICKETS : "raises"
```
