# FoodFly Database Migrations

The authoritative Flyway SQL migration scripts executed by the Quarkus backend are stored at:

`backend/src/main/resources/db/migration/`

## Phase 1 & Phase 2 Migrations

| Version | File | Purpose |
|---|---|---|
| `V1` | `V1__init_core_foundation.sql` | Creates foundational `roles`, `service_zones`, `users`, `user_roles`, and `audit_logs` tables with UTC timestamps and relational constraints. |
| `V2` | `V2__seed_reference_data.sql` | Idempotently seeds the 4 locked portal roles (`CUSTOMER`, `RESTAURANT_OWNER`, `DELIVERY_PARTNER`, `ADMIN`) and the initial `CHENNAI_CORE` service zone. |
| `V3` | `V3__phase2_auth_profiles_addresses.sql` | Adds lockout/token-version columns on `users`, and creates `user_profiles`, `addresses`, `refresh_tokens`, and `password_reset_tokens`. |
| `V4` | `V4__phase3_restaurants_food_inventory.sql` | Creates `restaurants`, `restaurant_operating_hours`, `food_categories`, `food_items`, `food_customization_groups`, `food_customization_options`, `inventory_items`, and `inventory_history`. |

See [Database Design](../../docs/database/database-design.md) and [Entity Relationships](../../docs/database/entity-relationships.md) for the complete 10-phase schema architecture.
