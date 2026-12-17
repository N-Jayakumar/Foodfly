# FoodFly System Architecture

## 1. Platform Overview

**FoodFly** is a production-oriented, real-time food delivery platform initially serving **Chennai, India** (target initial catalogue: 20+ restaurants and 80â€“100+ food items).

The platform is architected as a decoupled monorepo with strict separation between the client SPA, backend REST API, relational persistence layer, and documentation:

- **Frontend:** React 18 + Vite + TypeScript + Tailwind CSS + Motion + Axios + React Router
- **Backend:** Java 21 + Quarkus + Maven + Quarkus REST + Jackson + Hibernate ORM with Panache + Flyway + Bean Validation + SmallRye Health + SmallRye OpenAPI
- **Database:** MySQL 8.0 (InnoDB, `utf8mb4_unicode_ci`, UTC timestamps, `DECIMAL` monetary columns)

## 2. Four Locked Portals

FoodFly serves exactly four distinct user portals, backed by role-based access control (`roles` table):

1. **Customer Portal (`CUSTOMER`)** â€” Restaurant discovery, search/filters, food customization, cart, wishlist, scheduled orders, checkout/payments, one-click reorder, live order tracking, GPS view, reviews, support, and refunds.
2. **Restaurant Owner Portal (`RESTAURANT_OWNER`)** â€” Outlet onboarding, operating hours/availability, menu & customization management, live inventory, peak-hour controls, order fulfillment, and performance reports.
3. **Delivery Partner Portal (`DELIVERY_PARTNER`)** â€” Availability status, smart delivery assignment acceptance, live GPS telemetry publishing, delivery proof/completion, and performance reports.
4. **Admin Portal (`ADMIN`)** â€” Platform governance, restaurant approvals, commission rules, peak-hour & dynamic delivery fee policies, refund approvals, support escalation, audit logs, and analytics.

## 3. High-Level Runtime Architecture

```mermaid
flowchart LR
    Browser["React SPA (Vite + TS)<br/>Port 5173"] -->|HTTPS / REST JSON<br/>/api/v1/*| Quarkus["Quarkus Backend (Java 21)<br/>Port 8080"]
    Quarkus -->|JDBC / Agroal Pool| MySQL[("MySQL 8.0<br/>foodfly_db (UTC)")]
    Quarkus -->|Startup Schema Migration| Flyway["Flyway Migrations<br/>V1..Vn"]
    Quarkus -->|OpenAPI / Swagger| Swagger["/q/openapi &amp; /q/swagger-ui"]
    Quarkus -->|MicroProfile Health| Health["/q/health"]
```

## 4. Backend Layering & Cross-Cutting Design

| Layer | Package | Responsibility |
|---|---|---|
| Resource (Controller) | `com.foodfly.resource` | HTTP routing under `/api/v1`, Bean Validation triggers, OpenAPI annotations |
| Service | `com.foodfly.service` | Transactional business workflows, domain orchestration, readiness checks |
| Repository | `com.foodfly.repository` | Panache data access queries against MySQL |
| Entity | `com.foodfly.entity` | JPA/Hibernate entities mapped strictly to Flyway-managed tables |
| DTO | `com.foodfly.dto` | Immutable Java `record` contracts (`ApiResponse`, `ApiErrorResponse`, etc.) |
| Exception | `com.foodfly.exception` | Centralized `GlobalExceptionMapper` translating exceptions to uniform JSON errors |
| Config | `com.foodfly.config` | Typed `@ConfigMapping` properties and MicroProfile Health probes |
| *Phase 2+ Packages* | `security`, `mapper`, `event` | JWT/RBAC enforcement, DTO mapping, and real-time event streaming (introduced in Phases 2 and 9) |

## 5. Approved 10-Phase Delivery Roadmap

| Phase | Scope | Status |
|---|---|---|
| **1** | Architecture + Database + Project Setup | **Implemented (Current)** |
| **2** | Authentication + User Management | Planned |
| **3** | Restaurant + Food Management | Planned |
| **4** | Customer Application | Planned |
| **5** | Cart + Checkout + Payments | Planned |
| **6** | Restaurant Dashboard | Planned |
| **7** | Delivery Partner Dashboard | Planned |
| **8** | Admin Dashboard | Planned |
| **9** | Real-Time Integration | Planned |
| **10** | Complete Testing + Deployment | Planned |

## 6. Architectural Principles

1. **Flyway Owns Schema Evolution:** Hibernate ORM runs in `validate` mode (`quarkus.hibernate-orm.database.generation=validate`) so schema changes are strictly version-controlled.
2. **Environment-Driven Configuration:** Credentials and environment URLs are injected via environment variables (`.env` excluded from Git; `.env.example` committed).
3. **Monetary & Temporal Precision:** All monetary values use `DECIMAL(12, 2)` (never `FLOAT`/`DOUBLE`) and all timestamps are stored in UTC (`DATETIME(6)` / `Instant`).
4. **No Premature Abstraction or Fake Workflows:** Each phase delivers genuinely working, tested vertical slices without placeholder screens or mock APIs.
