# FoodFly Project Structure

```text
food_app/
â”œâ”€â”€ .env.example                          # Environment template (no real secrets)
â”œâ”€â”€ .gitignore                            # Ignores .env, target/, node_modules/, build artifacts
â”œâ”€â”€ docker-compose.yml                    # Optional containerized MySQL 8.0 setup
â”œâ”€â”€ README.md                             # Setup, run, and verification instructions
â”œâ”€â”€ PHASE_1_COMPLETION_REPORT.md          # Phase 1 verification & test evidence report
â”‚
â”œâ”€â”€ backend/                              # Java 21 + Quarkus Maven application
â”‚   â”œâ”€â”€ pom.xml                           # Quarkus BOM, REST, Panache, MySQL, Flyway, OpenAPI, JUnit5
â”‚   â””â”€â”€ src/
â”‚       â”œâ”€â”€ main/
â”‚       â”‚   â”œâ”€â”€ java/com/foodfly/
â”‚       â”‚   â”‚   â”œâ”€â”€ config/               # FoodFlyConfig, FoodFlyHealthCheck
â”‚       â”‚   â”‚   â”œâ”€â”€ dto/                  # ApiResponse, ApiErrorResponse, HealthStatusResponse
â”‚       â”‚   â”‚   â”œâ”€â”€ entity/               # BaseAuditableEntity, Role, ServiceZone, UserAccount, UserRole, AuditLog
â”‚       â”‚   â”‚   â”œâ”€â”€ exception/            # ErrorCode, GlobalExceptionMapper
â”‚       â”‚   â”‚   â”œâ”€â”€ repository/           # RoleRepository, ServiceZoneRepository
â”‚       â”‚   â”‚   â”œâ”€â”€ resource/             # HealthResource, OpenApiConfig
â”‚       â”‚   â”‚   â””â”€â”€ service/              # HealthService
â”‚       â”‚   â””â”€â”€ resources/
â”‚       â”‚       â”œâ”€â”€ application.properties
â”‚       â”‚       â””â”€â”€ db/migration/         # Authoritative Flyway SQL migrations (V1, V2)
â”‚       â””â”€â”€ test/java/com/foodfly/        # QuarkusTest suites (HealthResourceTest, DatabaseAndFlywayTest)
â”‚
â”œâ”€â”€ frontend/                             # React + Vite + TypeScript + Tailwind + Motion SPA
â”‚   â”œâ”€â”€ .env.example
â”‚   â”œâ”€â”€ index.html
â”‚   â”œâ”€â”€ package.json
â”‚   â”œâ”€â”€ postcss.config.js
â”‚   â”œâ”€â”€ tailwind.config.js
â”‚   â”œâ”€â”€ tsconfig.json / tsconfig.app.json / tsconfig.node.json
â”‚   â”œâ”€â”€ vite.config.ts
â”‚   â”œâ”€â”€ public/
â”‚   â”‚   â””â”€â”€ favicon.svg
â”‚   â””â”€â”€ src/
â”‚       â”œâ”€â”€ assets/                       # Brand SVG assets
â”‚       â”œâ”€â”€ components/                   # StatusBadge, HealthMetricCard, ErrorBanner, LoadingSkeleton
â”‚       â”œâ”€â”€ context/                      # PlatformConfigContext
â”‚       â”œâ”€â”€ hooks/                        # useBackendHealth
â”‚       â”œâ”€â”€ layouts/                      # AppShell
â”‚       â”œâ”€â”€ pages/                        # SystemHealthPage, NotFoundPage
â”‚       â”œâ”€â”€ routes/                       # AppRoutes
â”‚       â”œâ”€â”€ services/                     # httpClient (Axios), healthService
â”‚       â”œâ”€â”€ test/                         # Vitest setup + App.test.tsx
â”‚       â”œâ”€â”€ types/                        # api.ts, health.ts
â”‚       â”œâ”€â”€ utils/                        # errorParser.ts, formatters.ts
â”‚       â”œâ”€â”€ App.tsx
â”‚       â”œâ”€â”€ index.css
â”‚       â””â”€â”€ main.tsx
â”‚
â”œâ”€â”€ database/
â”‚   â”œâ”€â”€ documentation/
â”‚   â”‚   â””â”€â”€ local-mysql-setup.sql         # Non-Docker MySQL 8.0 schema/user initialization script
â”‚   â””â”€â”€ migrations/
â”‚       â””â”€â”€ README.md                     # Migration index pointing to backend Flyway scripts
â”‚
â””â”€â”€ docs/
    â”œâ”€â”€ architecture/
    â”‚   â”œâ”€â”€ project-structure.md
    â”‚   â””â”€â”€ system-architecture.md
    â”œâ”€â”€ database/
    â”‚   â”œâ”€â”€ database-design.md
    â”‚   â””â”€â”€ entity-relationships.md
    â””â”€â”€ api/
        â””â”€â”€ api-conventions.md
```

## Notes on Phase Boundaries

- Packages such as `com.foodfly.security`, `com.foodfly.mapper`, and `com.foodfly.event` are intentionally omitted in Phase 1 rather than populated with empty classes, and will be introduced alongside their features in **Phase 2 (Authentication)**, **Phase 3 (Domain Mapping)**, and **Phase 9 (Real-Time Integration)**.
- Frontend portal directories (Customer, Restaurant Owner, Delivery Partner, Admin dashboards) are omitted in Phase 1 and will be added incrementally in **Phases 4â€“8**.
