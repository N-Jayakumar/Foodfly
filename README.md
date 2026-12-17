# FoodFly â€” Real-Time Food Delivery Platform

FoodFly is a multi-portal, real-time food delivery platform initially serving **Chennai, India**, built with **Java 21 + Quarkus 3.17.5**, **React 18 + Vite + TypeScript**, **MySQL 8.0**, and **Capacitor 6** for the Customer Android app.

---

## Screenshots

| Customer Mobile Home & Carousels | My Orders & Live Tracking |
|---|---|
| *Mobile-first discovery, horizontal dish carousels, and Order Now flow* | *Active/Past order split, 7-step lifecycle timeline, and live GPS tracking* |

| Loyalty & Rewards | Owner / Delivery / Admin Portals |
|---|---|
| *Tier progression, points balance, checkout redemption, and ledger* | *Role-isolated web dashboards for restaurant, delivery, and admin operations* |

*(Add your repository screenshots under `docs/screenshots/` and link them here before publishing releases.)*

---

## Four User Roles

- **Customer (`CUSTOMER`)**: Restaurant & dish discovery, food customizations, single-restaurant cart, wishlist, saved delivery addresses, Cash on Delivery (COD) checkout, active/past order tracking with live GPS & WebSocket updates, loyalty rewards, reviews, and help/support tickets.
- **Restaurant Owner (`RESTAURANT_OWNER`)**: Restaurant profile, operating hours, menu & category management, inventory tracking, incoming order acceptance/preparation workflow, and analytics.
- **Delivery Partner (`DELIVERY_PARTNER`)**: Online/offline availability, delivery offer acceptance, pickup/delivery status updates, COD collection confirmation, live GPS broadcasting, earnings, and delivery history.
- **Admin (`ADMIN`)**: Platform KPIs, user/restaurant/delivery-partner approvals, order & COD monitoring, coupons, loyalty configuration, support ticket resolution, audit logs, and system health.

---

## Technology Stack

- **Frontend (Web + Mobile):** React 18, Vite 6, TypeScript, Tailwind CSS, Motion, React Router, Axios, Vitest, Capacitor 6 (`com.foodfly.app`)
- **Backend:** Java 21, Quarkus 3.17.5, Maven, Quarkus REST + Jackson, Hibernate ORM with Panache, Flyway, Bean Validation, SmallRye JWT (RS256), Quarkus WebSockets Next, Quarkus Scheduler, SmallRye Health
- **Database:** MySQL 8.0 (InnoDB, UTC timestamps, `utf8mb4_unicode_ci`)

---

## Prerequisites

- **Java:** JDK 21 (`JAVA_HOME` configured)
- **Maven:** Apache Maven 3.9+
- **Node.js:** Node.js 20+ and npm 10+
- **Database:** MySQL 8.0 Server running on port `3306` *(or Docker Desktop with `docker-compose.yml`)*
- **Android (Optional, for mobile builds):** Android Studio / Android SDK

---

## 1. MySQL Database Setup

### Option A: Local MySQL 8.0 Installation
1. Ensure the MySQL 8.0 service is running.
2. Review [`database/documentation/local-mysql-setup.sql`](database/documentation/local-mysql-setup.sql), replace `CHANGE_ME_LOCAL_DEV_PASSWORD` with a strong local password, and execute it as MySQL `root`:
   ```bash
   mysql -u root -p < database/documentation/local-mysql-setup.sql
   ```
   This creates `foodfly_db` (development), `foodfly_test` (automated tests), and the `foodfly_app` database user.

### Option B: Docker Compose
1. Copy `.env.example` to `.env` at the repository root and set `DB_PASSWORD` and `MYSQL_ROOT_PASSWORD`.
2. Start MySQL:
   ```bash
   docker compose up -d mysql
   ```

---

## 2. Safe Environment Configuration

Copy `.env.example` to `.env` (or `backend/.env`) and `frontend/.env.example` to `frontend/.env.local` for local overrides. **Never commit `.env`, `.env.android`, private keys, or keystore files.**

Example shell variables for local backend startup:

```powershell
$env:JAVA_HOME = "<path-to-your-jdk-21>"
$env:DB_HOST = "localhost"
$env:DB_PORT = "3306"
$env:DB_NAME = "foodfly_db"
$env:DB_USER = "foodfly_app"
$env:DB_PASSWORD = "<your-local-db-password>"
```

Ensure RS256 development keys exist at `backend/keys/privateKey.pem` and `backend/keys/publicKey.pem` (excluded by `.gitignore`; test-only keys live in `backend/src/test/resources/`).

---

## 3. Running the Quarkus Backend

```bash
cd backend
mvn quarkus:dev
```

- Flyway automatically validates and applies schema migrations (`V1`â€“`V17`) on startup.
- In `dev` profile, Quarkus binds to `0.0.0.0:8080` so both the local browser and LAN Android devices can connect.
- Health endpoint: `http://localhost:8080/q/health/live` and `http://localhost:8080/api/v1/health`

---

## 4. Running the React Frontend

```bash
cd frontend
npm install
npm run dev
```

Open `http://localhost:5173`.

---

## 5. Android (Capacitor) Setup & Local Network Instructions

1. Copy `frontend/.env.android.example` to `frontend/.env.android` and set your machine's LAN IPv4 address:
   ```env
   VITE_API_BASE_URL=http://<YOUR_LAN_IPV4>:8080/api/v1
   ```
2. For debug builds on a physical Android device over local Wi-Fi, ensure your LAN IP is permitted in `frontend/android/app/src/debug/res/xml/network_security_config.xml` (cleartext HTTP is restricted to debug builds only; release builds use `https`).
3. Allow inbound TCP port `8080` on your Private Wi-Fi firewall profile if testing from a physical device.
4. Build and copy the Android web bundle:
   ```bash
   cd frontend
   npx vite build --mode android
   npx cap copy android
   ```
5. Open `frontend/android` in Android Studio to run on an emulator or USB-connected device.

---

## 6. Running Automated Tests & Builds

### Backend Tests (QuarkusTest + MySQL `foodfly_test`)
```bash
cd backend
mvn test
```

### Frontend Verification (TypeScript + Vitest + Web & Android Builds)
```bash
cd frontend
npm run typecheck
npx vitest run --no-file-parallelism
npm run build
npx vite build --mode android
npx cap copy android
```

---

## Documentation Index

- [System Architecture](docs/architecture/system-architecture.md)
- [Project Structure](docs/architecture/project-structure.md)
- [Complete Database Design](docs/database/database-design.md)
- [Entity Relationships (Mermaid ER)](docs/database/entity-relationships.md)
- [API Conventions](docs/api/api-conventions.md)
