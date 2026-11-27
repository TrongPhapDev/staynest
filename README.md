<div align="center">

# StayNest

**Full-Stack Online Travel Agency (OTA) & Hotel Partner Management Platform**

A modern accommodation booking platform built with **Java 25 + Spring Boot 4** and **Next.js 16 + React 19 + TypeScript**, featuring separate **Guest**, **Partner**, and **Admin** portals, real-time room inventory & pricing, transactional booking holds, and **VNPAY Sandbox** payment integration.

<p>
  <img src="https://img.shields.io/badge/Java-25-ED8B00?style=flat-square&logo=openjdk&logoColor=white" alt="Java 25" />
  <img src="https://img.shields.io/badge/Spring_Boot-4.0.2-6DB33F?style=flat-square&logo=springboot&logoColor=white" alt="Spring Boot 4.0.2" />
  <img src="https://img.shields.io/badge/Next.js-16.4-000000?style=flat-square&logo=nextdotjs&logoColor=white" alt="Next.js 16" />
  <img src="https://img.shields.io/badge/React-19-149ECA?style=flat-square&logo=react&logoColor=white" alt="React 19" />
  <img src="https://img.shields.io/badge/TypeScript-5.9-3178C6?style=flat-square&logo=typescript&logoColor=white" alt="TypeScript" />
  <img src="https://img.shields.io/badge/MySQL-8.4-4479A1?style=flat-square&logo=mysql&logoColor=white" alt="MySQL 8.4" />
  <img src="https://img.shields.io/badge/Docker-Compose-2496ED?style=flat-square&logo=docker&logoColor=white" alt="Docker Compose" />
</p>

<p>
  <a href="https://staynest-mocha.vercel.app"><strong>🌐 Live Demo (Vercel)</strong></a> ·
  <a href="https://staynest-mocha.vercel.app/partner"><strong>🏨 Partner Portal</strong></a> ·
  <a href="https://staynest-backend-nyuu.onrender.com/swagger-ui/index.html"><strong>📘 Swagger API</strong></a> ·
  <a href="https://staynest-backend-nyuu.onrender.com/actuator/health"><strong>💚 Health</strong></a>
</p>

<p>
  <a href="#live-demo--accounts">Live Demo</a> ·
  <a href="#key-features">Features</a> ·
  <a href="#screenshots">Screenshots</a> ·
  <a href="#system-architecture">Architecture</a> ·
  <a href="#tech-stack">Tech Stack</a> ·
  <a href="#quick-start">Quick Start</a> ·
  <a href="#api-overview">API</a> ·
  <a href="#testing">Testing</a> ·
  <a href="#contact">Contact</a>
</p>

</div>

---

## Live Demo & Accounts

StayNest is deployed live using **Vercel** (Next.js Frontend), **Render** (Docker Java 25 Backend via [render.yaml](render.yaml)), **Aiven Free MySQL 8** (Cloud Database), and **UptimeRobot** (`/actuator/health` keep-alive):

| Portal | Live URL | Demo Account | Password |
|---|---|---|---|
| **Guest Portal** | [staynest-mocha.vercel.app](https://staynest-mocha.vercel.app) | `demo.guest@example.test` | `DemoPass123!` |
| **Partner Portal** | [staynest-mocha.vercel.app/partner](https://staynest-mocha.vercel.app/partner) | `demo.host@example.test` | `DemoPass123!` |
| **Backend Swagger UI** | [staynest-backend-nyuu.onrender.com/swagger-ui/index.html](https://staynest-backend-nyuu.onrender.com/swagger-ui/index.html) | — | — |
| **Backend Health** | [staynest-backend-nyuu.onrender.com/actuator/health](https://staynest-backend-nyuu.onrender.com/actuator/health) | Public (`{"status":"UP"}`) | — |

---

## Key Features

StayNest is organized into **three isolated role portals** (each with its own session lifecycle and RBAC enforcement):

### Guest Portal (`/`)
- **Destination & Property Discovery:** Browse curated Vietnam destinations, filter by city, dates, guests, rooms, star rating, property type, price range, and sort order.
- **Live Availability & Rate Plans:** View room types, dynamic nightly pricing, amenities, photo galleries, cancellation policies, and verified guest reviews.
- **Transactional Checkout & Promotions:** Validate promo codes in real time (`POST /api/v1/guest/promotions/quote`), lock room inventory for **15 minutes** with `Idempotency-Key`, and snapshot nightly prices + cancellation policy on booking creation.
- **Payment & Trip Management:** Pay or resume payment via **VNPAY Sandbox**, track payment/refund history, cancel eligible bookings, and submit verified post-stay reviews.

### Partner Portal (`/partner` → `/partner/overview`)
- **Partner Hub & Dedicated Login:** Dedicated onboarding landing page (`/partner`) and Partner authentication (`/partner/login`).
- **Business Overview & Performance Analytics:** Track bookings, room nights, ADR (Average Daily Rate), recognized sales, confirmed VNPAY revenue, daily occupancy charts, and guest review scores.
- **3-Column Rates & Availability Calendar:** Update daily room capacity, close sales, override nightly rates, or run **Bulk Updates** (up to 90 days with weekday filters and optimistic version locking).
- **Property, Room & Content Management:** Create/edit properties, room types, rate plans, cancellation policies, drag-and-drop photo galleries, and amenities; submit properties for Admin approval.
- **Booking Operations & Guest Reviews:** Inspect booking vouchers in a slide-over drawer, execute stay actions (**Check-in**, **Complete**, **No-show**), export CSV reports, and reply to guest reviews.

### Admin Portal (`/admin`)
- **Platform Moderation:** Approve or reject submitted properties and manage partner accounts.
- **Centralized Configuration:** Manage users/roles, global cancellation policies, and promotion codes.
- **System Oversight:** Monitor platform-wide bookings, reviews, and financial summary statistics.

---

## Screenshots

### Guest Booking Experience

<table>
  <tr>
    <td width="50%">
      <strong>Home &amp; Vietnam Destination Discovery</strong><br/>
      <img src="docs/public/screenshots/guest-home.png" alt="StayNest Guest Home Page" />
    </td>
    <td width="50%">
      <strong>Search Results &amp; Live Filters</strong><br/>
      <img src="docs/public/screenshots/guest-search.png" alt="StayNest Guest Search Results" />
    </td>
  </tr>
  <tr>
    <td width="50%">
      <strong>Property Detail, Gallery &amp; Reviews</strong><br/>
      <img src="docs/public/screenshots/guest-property.png" alt="StayNest Property Detail Page" />
    </td>
    <td width="50%">
      <strong>Checkout, Promo Code Quote &amp; Policy Snapshot</strong><br/>
      <img src="docs/public/screenshots/guest-checkout.png" alt="StayNest Guest Checkout Page" />
    </td>
  </tr>
</table>

### Partner Portal

<table>
  <tr>
    <td width="50%">
      <strong>Partner Overview Dashboard</strong><br/>
      <img src="frontend/public/images/partner-hub/overview.png" alt="StayNest Partner Portal Overview" />
    </td>
    <td width="50%">
      <strong>3-Column Rates &amp; Availability Calendar</strong><br/>
      <img src="frontend/public/images/partner-hub/inventory.png" alt="StayNest Rates and Availability Calendar" />
    </td>
  </tr>
  <tr>
    <td colspan="2" align="center">
      <strong>Performance Analytics &amp; Guest Reviews</strong><br/>
      <img src="frontend/public/images/partner-hub/performance.png" alt="StayNest Performance Analytics" width="85%" />
    </td>
  </tr>
</table>

---

## System Architecture

```mermaid
flowchart LR
    subgraph Client["Next.js 16 App Router (TypeScript)"]
        Guest["Guest Portal<br/>/, /search, /checkout, /bookings"]
        Partner["Partner Portal<br/>/partner, /partner/*"]
        Admin["Admin Portal<br/>/admin/*"]
    end

    subgraph Backend["Spring Boot 4.0.2 REST API (/api/v1)"]
        Security["Spring Security<br/>Role-Isolated JWT + Refresh Rotation"]
        Modules["15 Feature Modules<br/>auth · property · roomtype · rateplan<br/>availability · catalog · search · promotion<br/>booking · payment · review · stats · user"]
        Expiry["Booking Expiry Scheduler<br/>Auto-release after 15m"]
    end

    subgraph Infra["Infrastructure & External Services"]
        MySQL[("MySQL 8.4<br/>Transactional RDBMS")]
        Storage[("SeaweedFS / Local<br/>Media Assets")]
        VNPAY["VNPAY Sandbox<br/>Payment & IPN Callback"]
    end

    Guest --> Security
    Partner --> Security
    Admin --> Security
    Security --> Modules
    Modules --> MySQL
    Modules --> Storage
    Modules <--> VNPAY
    Expiry --> MySQL
```

### Engineering Highlights
- **Concurrency-Safe Inventory & Bookings:** Deterministic `PESSIMISTIC_WRITE` lock ordering on booking creation, 15-minute `PENDING` hold expiry, `@Version` optimistic locking on Partner availability updates, and DB-level invariants (`active_booking_id` generated-column partial unique index + composite FK proving payment-to-booking ownership).
- **Idempotency by Design:** `Idempotency-Key` + SHA-256 `request_hash` across booking creation, payment initiation, and cancellation to prevent duplicate orders or double stock releases.
- **Immutable Booking Snapshots:** Nightly room rates and cancellation policy rules are snapshotted onto each booking at creation time so later Partner edits never alter confirmed guest orders.
- **Database Governance & Query Optimization:** Versioned **Flyway** migrations (`V1` baseline + `V2` 7 composite performance indexes) with Hibernate `ddl-auto: validate`, `open-in-view: false`, tuned **HikariCP** pooling, batched `IN` queries eliminating N+1 bottlenecks, and MySQL 8 `ROW_NUMBER()` window functions for bounded review previews.
- **Production Hardening & Observability:** **Spring Boot Actuator** (`/actuator/health`), `X-Request-Id` SLF4J MDC correlation tracing across Vercel → Render → MySQL, and IP-based **API Rate Limiting** (`429 Too Many Requests` + `Retry-After`) protecting `/auth/*/login`, `/auth/guest/register`, and `/guest/bookings`.
- **Financial Precision & Portal Isolation:** All monetary values use `BigDecimal` in whole VND (`Asia/Ho_Chi_Minh` stay dates, UTC timestamps), with 3 strictly isolated role portals (`/api/v1/auth/{guest|partner|admin}/*`) and refresh token family rotation.

### Repository Structure

```text
staynest/
├── backend/                          # Spring Boot 4.0.2 (Java 25, Maven Wrapper)
│   └── src/
│       ├── main/java/vn/staynest/
│       │   ├── config/               # CORS, upload, mail, demo media seeding
│       │   ├── security/             # JWT HS256, role-scoped auth & security filter chain
│       │   ├── dto/ & exception/     # Unified ApiResponse<T>, pagination, global error handling
│       │   └── feature/              # 15 feature-first modules (Controller · Service · Repo · DTO)
│       └── test/java/vn/staynest/    # 135+ unit, MockMvc security & MySQL integration test classes
├── frontend/                         # Next.js 16.4 App Router + React 19 + TypeScript
│   ├── app/                          # Guest, Partner (/partner/*) and Admin (/admin/*) routes
│   ├── components/                   # Modular UI split by guest/, partner/, admin/, shared/
│   ├── lib/ & types/                 # API clients, session management, idempotency, DTO types
│   └── tests/                        # Playwright E2E, smoke & UI parity suites
├── scripts/                          # Demo seeding & local sandbox helper scripts
├── compose.yaml                      # Full-stack Docker Compose (MySQL, SeaweedFS, Backend, Frontend)
├── RUNNING.md                        # Detailed deployment & verification guide
└── VNPAY_SANDBOX.md                  # VNPAY Sandbox configuration & testing guide
```

---

## Tech Stack

| Layer | Technologies |
|---|---|
| **Backend** | Java 25, Spring Boot 4.0.2, Spring MVC, Spring Security, OAuth2 Resource Server (JWT HS256), Spring Data JPA, Hibernate, Flyway, Spring Boot Actuator, Jakarta Validation, Springdoc OpenAPI |
| **Frontend** | Next.js 16.4 (App Router), React 19, TypeScript 5.9, Pure CSS & CSS Modules |
| **Database & Storage** | MySQL 8.4 (Aiven Cloud / Docker), HikariCP, SeaweedFS / S3-compatible `ObjectStorage` (Cloudflare R2 ready) |
| **Payments** | VNPAY Sandbox (payment initiation, resume, return & IPN callback verification) |
| **Testing & QA** | JUnit 5, Mockito, Spring MockMvc, Playwright, TypeScript strict checks, ESLint (`--max-warnings=0`) |
| **Cloud & DevOps** | Vercel (Frontend), Render (Docker Backend Blueprint `render.yaml`), Aiven MySQL, UptimeRobot, Docker Compose, GitHub Actions CI |

---

## Quick Start

### Option 1: Docker Compose (Recommended)

Run the entire stack (**MySQL 8.4 + SeaweedFS + Spring Boot Backend + Next.js Frontend**) with one command:

```bash
git clone https://github.com/TrongPhapDev/staynest.git
cd staynest
cp .env.example .env
# Update DB_PASSWORD, DB_ROOT_PASSWORD, JWT_SECRET, MEDIA_SECRET_KEY in .env
docker compose up --build
```

| Service | Local URL |
|---|---|
| **Frontend (Guest / Partner / Admin)** | `http://localhost:3001` |
| **Backend API** | `http://localhost:8081/api/v1` |
| **Swagger UI** | `http://localhost:8081/swagger-ui/index.html` |

---

### Option 2: Local Development (Native)

**Prerequisites:** JDK 25, Node.js 24+, MySQL 8.x.

1. **Create MySQL databases:**
   ```sql
   CREATE DATABASE IF NOT EXISTS staynest CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci;
   CREATE DATABASE IF NOT EXISTS staynest_test CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci;
   ```

2. **Configure environment variables:**
   Copy `.env.example` to `.env` in the repository root and set your local MySQL, `JWT_SECRET`, and optional VNPAY Sandbox credentials (`VNPAY_ENABLED`, `VNPAY_TERMINAL`, `VNPAY_SECRET`). Backend automatically reads `.env` via `spring.config.import`.

3. **Start the Backend (port `8080`):**
   ```bash
   cd backend
   ./mvnw spring-boot:run          # Windows: .\mvnw.cmd spring-boot:run
   ```

4. **Start the Frontend (port `3000`):**
   ```bash
   cd frontend
   npm install
   npm run dev
   ```

### Portal Entry Routes
- **Guest:** `http://127.0.0.1:3000/` · Login: `/login` · Bookings: `/bookings`
- **Partner:** `http://127.0.0.1:3000/partner` · Login: `/partner/login` · Workspace: `/partner/overview`
- **Admin:** `http://127.0.0.1:3000/admin/login` · Dashboard: `/admin`

For full sandbox setup and VNPAY testing instructions, see [RUNNING.md](RUNNING.md) and [VNPAY_SANDBOX.md](VNPAY_SANDBOX.md).

---

## API Overview

Interactive documentation is available at `http://localhost:8080/swagger-ui/index.html` once the backend is running. All endpoints use the `/api/v1` prefix and return a consistent `ApiResponse<T>` envelope.

| Scope | Base Path | Key Capabilities |
|---|---|---|
| **Auth** | `/api/v1/auth/{guest\|partner\|admin}/*` | Register (Guest), Login, Refresh rotation, Logout, Me, Session check |
| **Public Catalog** | `/api/v1/public/*` | Property search, top stays, property/room/rate-plan details, availability, amenities, reviews |
| **Guest** | `/api/v1/guest/*` | Promotion quote, booking create/list/detail/cancel, VNPAY payment initiate/resume/history, reviews, profile & avatar |
| **Partner** | `/api/v1/partner/*` | Owned property/room/rate-plan CRUD, submit/deactivate, media & content editor, daily & bulk availability, booking check-in/complete/no-show, review replies, performance analytics |
| **Admin** | `/api/v1/admin/*` | User & partner management, property approve/reject, cancellation policies, promotions, platform stats |
| **Payment Webhook** | `/api/v1/payments/callback/vnpay` | Idempotent VNPAY IPN & return callback verification |

---

## Testing

### Backend (JUnit 5 + Mockito + MockMvc)
```bash
cd backend

# Run unit & HTTP security tests (fast, no external MySQL required)
./mvnw test "-Dtest=!*MySqlIntegrationTest"

# Run full test suite including MySQL integration & concurrency tests
./mvnw test
```

### Frontend (TypeScript + ESLint + Playwright)
```bash
cd frontend

npm run typecheck         # TypeScript strict check
npm run typecheck:tests   # Test suite TypeScript check
npm run lint              # ESLint (--max-warnings=0)
npm run test:browser      # Playwright smoke tests
```

---

## Contact

**Lê Trọng Pháp**

- Email: [letrongphap.work@gmail.com](mailto:letrongphap.work@gmail.com)
- GitHub: [github.com/TrongPhapDev](https://github.com/TrongPhapDev)
- Issues & Feedback: [StayNest GitHub Issues](https://github.com/TrongPhapDev/staynest/issues)
