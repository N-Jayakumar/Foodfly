# FoodFly â€” Phase 2 Status & Verification Report
## Authentication + User Management

> **Status:** Implementation Complete â€” **Pending Local MySQL Database Initialization** to execute live `@QuarkusTest`, Flyway migration, and browser end-to-end integration tests.

---

## 1. Features Completed

### Backend (Java 21 + Quarkus 3.17.5 + MySQL + Flyway)
- **Registration (`CUSTOMER`, `RESTAURANT_OWNER`, `DELIVERY_PARTNER`):**
  - Public registration endpoints with Jakarta Bean Validation, normalized Indian mobile number detection (`+91`), duplicate email (`409 DUPLICATE_EMAIL`), duplicate phone (`409 DUPLICATE_PHONE`), and BCrypt password hashing (`BcryptUtil.bcryptHash(..., 12)`).
  - Public admin registration is strictly unavailable; initial admin bootstrapping is environment-driven (`AdminBootstrapRunner` via `FOODFLY_BOOTSTRAP_ADMIN_EMAIL` / `FOODFLY_BOOTSTRAP_ADMIN_PASSWORD`).
  - `RESTAURANT_OWNER` and `DELIVERY_PARTNER` accounts initialize with `UserStatus.PENDING_APPROVAL`.
- **Authentication & Session Management:**
  - RS256 JWT access tokens (`JwtTokenService`, 15-minute default TTL) carrying `uid`, `tv` (token version), and `groups` role claims.
  - Opaque refresh token issuance and rotation (`refresh_tokens` table storing SHA-256 hashes only).
  - Account lockout brute-force protection (`failed_login_attempts`, `locked_until` after 5 consecutive invalid attempts).
  - Account status checks (`SUSPENDED`, `DEACTIVATED`, `REJECTED` blocked with HTTP `403`).
  - Logout (`POST /api/v1/auth/logout`) revokes all active refresh tokens and increments `users.token_version`, causing `SessionValidationFilter` to immediately reject previously issued JWTs (`401 TOKEN_REVOKED`).
- **Forgot Password & Reset Password:**
  - Token-based flow (`password_reset_tokens` storing SHA-256 token hashes, 15-minute TTL, single-use).
  - Honest delivery reporting (`DEV_CONSOLE` mode reports `emailDispatched: false` and logs the reset link rather than falsely claiming an email was sent; `devResetToken` is returned only when `foodfly.auth.expose-dev-reset-token=true` in non-production environments).
- **Role-Based Access Control & Operational Gates:**
  - Backend `@RolesAllowed` enforcement across `CUSTOMER`, `RESTAURANT_OWNER`, `DELIVERY_PARTNER`, and `ADMIN`.
  - Operational gate endpoints (`/api/v1/restaurant/operations/status`, `/api/v1/delivery/assignments/eligibility`) enforce `UserStatus.ACTIVE` (`403 ACCOUNT_PENDING_APPROVAL` prior to admin approval).
- **User Profile & Password Management:**
  - `/api/v1/users/me`, `/api/v1/users/me/profile`, `/api/v1/users/me/password` scoped strictly to `CurrentUserService.requireAuthenticatedUser()` (privileged fields such as `role` and `status` cannot be modified by users).
- **Customer Address Management:**
  - Full CRUD (`/api/v1/customer/addresses/**`) supporting `recipientName`, `phoneNumber`, `buildingDetails`, `street`, `area`, `city`, `state`, `postalCode`, `landmark`, `addressType` (`HOME`, `WORK`, `OTHER`), and `defaultAddress`.
  - Strict ownership verification (`403 FORBIDDEN` on cross-user access attempts) and atomic single-default-address enforcement.
- **Admin User Management & Audit Logging:**
  - Paginated user listing with role, status, and search filters (`GET /api/v1/admin/users`), user inspection (`GET /api/v1/admin/users/{id}`), status governance (`PATCH /api/v1/admin/users/{id}/status`), partner onboarding approval/rejection (`PATCH /api/v1/admin/users/{id}/approval`), and audit trail inspection (`GET /api/v1/admin/audit-logs`).

### Frontend (React 18 + Vite + TypeScript + Tailwind CSS + Motion + Axios)
- **Pages Implemented:**
  - `/login` (`LoginPage`)
  - `/register/customer` (`CustomerRegisterPage`)
  - `/register/restaurant` (`RestaurantRegisterPage`)
  - `/register/delivery` (`DeliveryRegisterPage`)
  - `/forgot-password` (`ForgotPasswordPage`)
  - `/reset-password` (`ResetPasswordPage`)
  - `/access-denied` (`AccessDeniedPage`)
  - `/customer/profile` (`CustomerProfilePage`)
  - `/customer/addresses` (`CustomerAddressesPage`)
  - `/restaurant/profile` (`RestaurantProfilePage`)
  - `/delivery/profile` (`DeliveryProfilePage`)
  - `/admin/profile` (`AdminProfilePage`)
  - `/admin/users` (`AdminUsersPage`)
- **Protected Routing & Session Handling:**
  - `ProtectedRoute` redirects unauthenticated requests to `/login`, redirects authenticated users to their portal home on `/login`, and redirects cross-portal URL attempts to `/access-denied`.
  - Axios interceptors (`httpClient.ts`) attach Bearer JWTs and perform automatic single-flight refresh token rotation on `401`.

---

## 2. Database Changes & Migrations

- **Added:** `backend/src/main/resources/db/migration/V3__phase2_auth_profiles_addresses.sql`
  - `ALTER TABLE users`: adds `failed_login_attempts`, `locked_until`, `token_version`, `password_changed_at`.
  - `CREATE TABLE user_profiles`: 1:1 extended profile + owner/delivery onboarding fields (`business_name`, `fssai_license_number`, `vehicle_type`, `vehicle_number`, `driving_license_number`, `onboarding_notes`).
  - `CREATE TABLE addresses`: customer addresses with `service_zone_id` link, `address_type`, `is_default`, and `idx_addresses_user_default`.
  - `CREATE TABLE refresh_tokens`: hashed refresh tokens (`token_hash` unique) with rotation and revocation metadata.
  - `CREATE TABLE password_reset_tokens`: single-use hashed reset tokens (`token_hash` unique) with expiry.

---

## 3. Automated Tests Executed & Observed Results

| Suite / Command | Scope | Result | Details |
|---|---|---|---|
| `npm run typecheck` (`tsc --noEmit`) | Frontend TypeScript | **PASSED** | 0 type errors |
| `npm test` (`vitest run`) | Frontend Unit & Flow Tests (`App.test.tsx`, `Phase2AuthFlows.test.tsx`) | **PASSED (11/11)** | 2 test files, 11 tests passed (5 Phase 1 health + 6 Phase 2 auth/RBAC/profile/address/admin flows with mocked API layer) |
| `npm run build` (`tsc -b && vite build`) | Frontend Production Bundle | **PASSED** | Built cleanly (`dist/assets/index-BVAxAZSc.js` 465.91 kB) |
| `mvn test-compile` | Backend Java 21 + Quarkus 3.17.5 Compilation | **PASSED** | 70 main classes + 4 test classes (`HealthResourceTest`, `DatabaseAndFlywayTest`, `AuthAndRbacTest`, `ProfileAddressAndAdminTest`) compiled cleanly |
| `mvn test` (`@QuarkusTest`) | Live MySQL, Flyway `V1`â€“`V3`, JWT/RBAC, Address IDOR, Admin APIs | **BLOCKED (Not Run)** | Blocked because local MySQL schemas (`foodfly_db`, `foodfly_test`), `foodfly_app` user, and `backend/.env` have not been initialized yet (`MySQL80` root requires user password; Docker Desktop is not running) |
| Live Integration & Browser E2E (Scenarios Aâ€“F) | Live Frontend <-> Quarkus <-> MySQL | **BLOCKED (Not Run)** | Depends on initializing MySQL + `backend/.env` first |

---

## 4. Known Issues & Blockers

1. **MySQL Database Initialization Required:** `MySQL80` is running locally on `127.0.0.1:3306`, but `root@localhost` requires your MySQL root password and Docker Desktop is not running, so `foodfly_db`, `foodfly_test`, and `foodfly_app` could not be created automatically without your credentials.
2. **SMTP Not Configured:** Password reset uses `DEV_CONSOLE` mode by default (`emailDispatched: false`). To send real emails in production, configure an SMTP provider and set `FOODFLY_EXPOSE_DEV_RESET_TOKEN=false`.

---

## 5. Exact Commands to Unblock Verification & Start Applications

### Step 1: Initialize Local MySQL & `backend/.env`
1. Edit `CHANGE_ME_LOCAL_DEV_PASSWORD` in `database/documentation/local-mysql-setup.sql`, then run:
   ```powershell
   & "C:\Program Files\MySQL\MySQL Server 8.0\bin\mysql.exe" -u root -p -e "source database/documentation/local-mysql-setup.sql"
   ```
2. Create `backend/.env` (gitignored):
   ```dotenv
   DB_HOST=localhost
   DB_PORT=3306
   DB_NAME=foodfly_db
   TEST_DB_NAME=foodfly_test
   DB_USER=foodfly_app
   DB_PASSWORD=<same-password-from-step-1>
   FOODFLY_BOOTSTRAP_ADMIN_EMAIL=admin@foodfly.local
   FOODFLY_BOOTSTRAP_ADMIN_PASSWORD=<choose-admin-password>
   ```

### Step 2: Run Full Backend Integration Test Suite
```powershell
$env:JAVA_HOME = "C:\Program Files\Java\jdk-21.0.11"
cd backend
mvn test
```

### Step 3: Start Backend & Frontend
- **Backend (Quarkus):**
  ```powershell
  $env:JAVA_HOME = "C:\Program Files\Java\jdk-21.0.11"
  cd backend
  mvn quarkus:dev
  ```
- **Frontend (React + Vite):**
  ```powershell
  cd frontend
  npm run dev
  ```
