# LendLoop — Borrow. Return. Repeat.

LendLoop is a campus-only marketplace for students of Thapar Institute of Engineering and Technology (TIET).
Students can **sell** things they no longer need, **rent** them out by the day or week, or **lend** them for free.
Buyers and renters **bargain** with offers and counter-offers, and every pickup, return and sale is confirmed in
person with a single-use **QR code**. Think of it as OLX's practicality combined with campus renting and sharing,
open only to verified students.

![Student dashboard](docs/screenshots/dashboard.png)

| Listing and booking | Offers in the chat | Deal with pickup QR code |
|---|---|---|
| ![Listing](docs/screenshots/listing.png) | ![Messages](docs/screenshots/messages.png) | ![Deal](docs/screenshots/deal.png) |
| **Admin overview** | **Trust & Safety review** | **Sign in** |
| ![Admin overview](docs/screenshots/admin-overview.png) | ![Account review](docs/screenshots/admin-review.png) | ![Sign in](docs/screenshots/sign-in.png) |

> **Please note**
> - The demo data is **synthetic**. The students, listings, deals and disputes are made up for demonstration and are
>   not real TIET students or records. Demo accounts use the reserved `@thapar.test` domain.
> - **Payments are simulated.** LendLoop records who paid what (with receipts) so both sides stay in sync, but no
>   real UPI or bank transfer happens in the app.
> - The **roll-number format is not guessed.** A generic rule is configured (5–20 letters, digits, `-` or `/`);
>   replace it with the institute's official format in `application.yml` once confirmed.

---

## Contents

1. [Features](#features)
2. [Technology](#technology)
3. [Project structure](#project-structure)
4. [Run with Docker Compose](#run-with-docker-compose)
5. [Run for development](#run-for-development)
6. [Demo accounts](#demo-accounts)
7. [Configuration](#configuration)
8. [Tests](#tests)
9. [How it works](#how-it-works)
10. [REST API overview](#rest-api-overview)

---

## Features

**For students**

- **Three ways to share:** sell (fixed price or open to offers), rent (daily and weekly rates, refundable deposit,
  minimum/maximum days, late fee per day) or lend for free.
- **Explore and search** with filters for category, type, pickup place, price, condition, "available today",
  "verified students only" and "open to offers"; sort by newest or price.
- **Bargaining:** offers and counter-offers with dates (for bookings), notes, expiry after 48 hours, withdraw,
  decline, and the full history inside the chat. Accepting an offer creates the deal and cancels competing offers
  (all of them for a sale, those for overlapping dates for a booking).
- **Availability calendar** with booked days and dates the owner blocked; overlapping bookings are impossible
  (enforced by the database).
- **Smart help:** price check against similar listings, "renting for a week costs X, a similar one is for sale at Y",
  recommendations, trending items, recently viewed, saved items with price-drop alerts.
- **Deals:** progress timeline, simulated payments with receipts, cancellation before the handoff, deposit
  settlement after the return (late fee and damage first, the rest refunded; automatic refund after 7 days), and
  two-way reviews.
- **QR handoffs:** the customer shows a QR code; the owner scans it with the phone camera, types the 12-character
  code, or uploads a photo. Each code works once. Anything unpaid is recorded as cash at that moment.
- **Reports:** report a listing, deal, chat or student with photos as evidence, follow the case and add statements.
- **Verified campus accounts:** registration with roll number and official `@thapar.edu` e-mail, a 6-digit
  e-mail code (10 minutes, 5 attempts, 60-second resend cooldown), verified badge, profile and public reputation.

**For admins**

- Overview with campus numbers, completed deals per day and listings by category; one-click maintenance run.
- Students (manual verification with a recorded reason, roles), listings (remove/restore with a reason the owner
  sees), all deals and payments.
- **Trust & Safety queue** with explainable risk signals: multiple complaints, failed or disputed deals, excessive
  cancellations, duplicate listings, repeated late returns, possible rating manipulation, details shared with other
  accounts, reports of misleading listings. Signals only **order the queue**; nobody is labelled automatically.
  Admins read the evidence and record decisions (warn, restrict listings or trading for 1–90 days, suspend,
  investigate, confirm a violation, mark as trusted, restore) — always with a written reason.
- **Disputes** with evidence, requests for information, resolutions (including refunding a disputed deposit
  deduction) and dismissals.
- **Audit log** of every admin decision. It is append-only: the database itself rejects edits and deletions.

## Technology

| Layer | Used for |
|---|---|
| Java 21, Spring Boot 3 | REST API (`spring-boot-starter-web`, validation, mail, scheduling) |
| Spring Data JPA, Hibernate | Entities and repositories; Hibernate only *validates* the schema |
| PostgreSQL 17 | Database, including constraints such as "no overlapping bookings" |
| Flyway | Versioned database migrations (`db/migration`) and optional demo data (`db/demo`) |
| Spring Security + JWT | Stateless sign-in with signed tokens (OAuth2 resource server, HS256), BCrypt passwords |
| ZXing | QR code generation (backend) and scanning (backend for uploaded photos, browser for the camera) |
| React 19 + JavaScript, Vite | Single-page web app, React Router, lucide icons, Inter font |
| JUnit 5, Mockito, MockMvc | Unit, web-layer and full integration tests on a real embedded PostgreSQL |
| Maven, Docker, Docker Compose | Build and one-command start (PostgreSQL + API + nginx serving the web app) |

## Project structure

```
LendLoop/
├── backend/                       Spring Boot API (Maven project, run commands from here)
│   ├── src/main/java/com/lendloop/
│   │   ├── common/                errors, money and date helpers, file storage, config properties
│   │   ├── security/              JWT, security rules, current user
│   │   ├── catalog/               departments, campus places, categories, /api/meta
│   │   ├── user/                  registration, sign-in, e-mail verification, profiles
│   │   ├── listing/               listings, search, calendar blocks, saved items, price insight
│   │   ├── negotiation/           chats, offers and counter-offers
│   │   ├── deal/                  rentals, sales, payments, receipts, QR handoffs
│   │   ├── review/                ratings after completed deals
│   │   ├── notification/          in-app notifications
│   │   ├── complaint/             reports, evidence, dispute decisions
│   │   ├── trust/                 risk signals, account decisions, audit log
│   │   └── admin/                 overview statistics, moderation, scheduled maintenance
│   ├── src/main/resources/
│   │   ├── application.yml
│   │   └── db/migration (schema, reference data) and db/demo (synthetic demo data)
│   ├── src/test/                  tests, test fixture and the demo-data generator
│   └── Dockerfile
├── frontend/                      React app
│   ├── src/                       api.js, auth.jsx, format.js, components/, pages/, pages/admin/
│   ├── public/                    logo, item photos used by the demo data, demo evidence images
│   ├── nginx.conf                 serves the app and forwards /api to the backend (Docker)
│   └── Dockerfile
├── docker-compose.yml
└── .env.example
```

Each backend feature package follows the same simple pattern: **controller** (HTTP) → **service**
(`@Transactional` business rules) → **repository** (Spring Data JPA). Request and response bodies are Java
records. A few reporting queries (statistics, risk signals, card counters) use plain SQL through `JdbcTemplate`.

## Run with Docker Compose

Requirements: Docker Desktop (or Docker Engine with Compose v2).

```bash
cp .env.example .env          # then edit DB_PASSWORD and JWT_SECRET
docker compose up --build
```

Open **http://localhost:8081**. The first start downloads images and dependencies, creates the database and loads
the synthetic demo data (`SPRING_PROFILES_ACTIVE=demo`). Uploaded photos are kept in the `uploads` volume and the
database in the `db-data` volume.

- Start without demo data: set `SPRING_PROFILES_ACTIVE=default` **before the first start**. Flyway remembers which
  migrations ran, so switching an existing demo database off needs a fresh volume: `docker compose down -v`.
- Stop: `docker compose down` (add `-v` to delete the database and uploads).

## Run for development

Requirements: JDK 21 or newer, Node.js 22 or newer, and PostgreSQL 17 (or only the database from Docker:
`docker compose up -d db`, which listens on `127.0.0.1:5432`).

**Backend** (port 8080):

```bash
cd backend
# Windows PowerShell: $env:DB_PASSWORD="..." ; $env:SPRING_PROFILES_ACTIVE="demo"
export DB_PASSWORD=...                 # DB_URL defaults to jdbc:postgresql://localhost:5432/lendloop
export SPRING_PROFILES_ACTIVE=demo     # optional: load the synthetic demo data
./mvnw spring-boot:run                 # Windows: mvnw.cmd spring-boot:run
```

**Frontend** (port 5173, forwards `/api` to port 8080):

```bash
cd frontend
npm install
npm run dev
```

Open **http://localhost:5173**. `npm run build` creates the production bundle in `frontend/dist`.

## Demo accounts

Available when the `demo` profile is active. They are also offered as one-click buttons on the sign-in page.

| Role | Login | Password |
|---|---|---|
| Student (seller) — Aarav Sharma | `aarav.sharma@thapar.test` | `Student@123` |
| Student (buyer) — Priya Patel | `priya.patel@thapar.test` | `Student@123` |
| Admin — Kavita Menon | `admin@thapar.test` | `Admin@123` |
| Admin (Trust & Safety) — Rajat Sinha | `safety@thapar.test` | `Admin@123` |

All 50 demo students sign in as `firstname.lastname@thapar.test` (or their `DEMO…` roll number) with
`Student@123`. The data contains stories worth opening: Priya's ₹1,500 → ₹1,000 → ₹1,250 bargain with Aarav,
her Arduino kit pickup waiting for a QR scan, an overdue rental, a disputed deposit deduction, and several
accounts in the Trust & Safety queue for different reasons.

New accounts need an `@thapar.edu` address. Without an SMTP server the verification code appears in the
**demo inbox** on the verification page instead of being e-mailed.

## Configuration

Environment variables (Docker Compose reads them from `.env`):

| Variable | Default | Meaning |
|---|---|---|
| `DB_URL` | `jdbc:postgresql://localhost:5432/lendloop` | JDBC URL (set by Compose) |
| `DB_USERNAME` / `DB_PASSWORD` | `lendloop` / `lendloop` | Database account |
| `JWT_SECRET` | random per start | Token signing secret, at least 32 characters. Set it, or everyone is signed out on restart |
| `SPRING_PROFILES_ACTIVE` | – | `demo` loads the synthetic data |
| `CORS_ORIGINS` | `http://localhost:5173` | Browser origins allowed to call the API directly |
| `UPLOADS_DIR` | `./uploads` | Where listing photos, avatars and evidence are stored |
| `SPRING_MAIL_HOST`, `SPRING_MAIL_PORT`, `SPRING_MAIL_USERNAME`, `SPRING_MAIL_PASSWORD`, `MAIL_FROM` | – | SMTP for real verification e-mails; empty host = demo inbox |
| `PORT` | `8080` | API port |

College rules (name, e-mail domain, roll-number pattern and hint) and marketplace rules (offer expiry, listing
lifetime, OTP validity, booking horizon, deposit settlement days) are in `backend/src/main/resources/application.yml`
under `lendloop:`.

## Tests

```bash
cd backend
./mvnw verify
```

No database installation or Docker is needed: integration tests start a real **embedded PostgreSQL 17**
(zonky), run the Flyway migrations and use a small fixture (`src/test/resources/fixture.sql`).

| Test class | What it checks |
|---|---|
| `MarketplaceFlowTest` | Whole flows through the services: bargaining → sale → QR handoff → reviews; rental payments, late return and deposit settlement; overlapping bookings and blocked dates; two buyers accepting at once; offer rules; registration with OTP; Trust & Safety scan and decisions; deposit dispute with evidence; listing removal; maintenance job; discovery |
| `ApiSecurityTest` | MockMvc over the real security setup: tokens required, one generic message for wrong passwords, admin-only API, suspended accounts locked out even with an old token, per-field validation errors, multipart listing upload |
| `OfferRulesTest`, `VerificationServiceTest`, `MailServiceTest` | Mockito unit tests of offer validation, the one-time code and SMTP/demo-inbox selection |
| `PricingTest` | Rent, late fee and money formatting rules |
| `DemoDataTest`, `ApplicationStartupTest` | The demo data loads and is consistent; the application context starts |

The demo data is generated by `src/test/java/com/lendloop/tools/DemoDataGenerator.java`, which writes
`src/main/resources/db/demo/V100__demo_data.sql`.

GitHub Actions (`.github/workflows/ci.yml`) runs the backend tests, the frontend build and a Docker Compose
smoke test (build the images, start the stack, sign in, load listings, deals and a QR code through nginx) on
every push to `main` and every pull request.

## How it works

**Deal life cycle.** An accepted offer creates a *rental* (awaiting pickup → active → returned) or a *sale*
(awaiting handoff → completed). Payments are created as *pending*; the payer can mark them paid (simulated UPI), and
anything still unpaid is recorded as cash during the QR handoff. After a return the owner settles the deposit:
the late fee and any damage are taken from it first and the rest is refunded; amounts the deposit does not cover
become pending payments. A scheduled job expires old offers and listings, closes missed pickups, sends return
reminders and refunds deposits that were not settled within 7 days.

**Rules kept by the database.** Besides foreign keys and `CHECK` constraints, PostgreSQL itself guarantees that
an item cannot be booked twice for overlapping days (an exclusion constraint), that a listing has at most one open
sale, and that audit-log rows are never changed (a trigger). Concurrent requests lock rows in a fixed order
(listing → conversation → offer), so two students accepting at the same time cannot both win.

**Security.** Passwords are hashed with BCrypt. Signing in returns a JWT (12 hours) that the web app sends as a
`Bearer` token. Each request reloads the user, so a suspension takes effect immediately. Five wrong passwords
lock the login for two minutes. Students only see their own deals, payments and cases; admin endpoints require
the `ADMIN` role, and every admin decision needs a written reason.

**Uploads.** Images are checked, re-encoded as JPEG (which also removes location metadata) and limited to
10 MB. Evidence photos are served only through their case, to the students involved and to admins.

## REST API overview

All endpoints are under `/api` and return JSON. Errors look like `{"message": "...", "fields": {...}}`.

| Area | Endpoints |
|---|---|
| Account | `POST /auth/login`, `POST /auth/register`, `GET /auth/me`, `POST /auth/verification/send`, `POST /auth/verification/verify`, `GET /auth/verification/inbox`, `POST /auth/password` |
| Reference data | `GET /meta` (college, categories, campus places, departments, demo accounts) |
| Profiles | `GET /users/me/stats`, `PUT /users/me`, `POST`/`DELETE /users/me/avatar`, `GET /users/{id}` |
| Listings | `GET /listings` (filters, paging), `GET /listings/discover`, `/mine`, `/saved`, `/{id}`, `/{id}/quote`; `POST /listings` and `PUT /listings/{id}` (multipart), `POST /listings/{id}/pause`, `/resume`, `/renew`, `/save`, `DELETE /listings/{id}`, `POST`/`DELETE /listings/{id}/blocks` |
| Chats and offers | `GET /conversations`, `GET /conversations/{id}`, `POST /conversations/{id}/messages`, `POST /listings/{id}/conversation`, `POST /listings/{id}/offers`, `POST /offers/{id}/counter`, `/accept`, `/reject`, `/withdraw` |
| Deals | `GET /deals`, `GET /rentals/{id}`, `GET /sales/{id}`, `POST /rentals/{id}/cancel`, `POST /sales/{id}/cancel`, `GET /rentals/{id}/settlement`, `POST /rentals/{id}/settle`, `POST /rentals/{id}/review`, `POST /sales/{id}/review` |
| Payments and QR | `GET /payments`, `POST /payments/{id}/pay`, `GET /rentals/{id}/qr.png`, `GET /sales/{id}/qr.png`, `POST /handoffs/preview`, `POST /handoffs/verify`, `POST /handoffs/decode`, `GET /handoffs/recent` |
| Notifications | `GET /notifications`, `GET /notifications/badges`, `POST /notifications/{id}/read`, `POST /notifications/read-all`, `DELETE /notifications/{id}` |
| Reports | `POST /complaints` (multipart), `GET /complaints/mine`, `GET /complaints/{id}`, `POST /complaints/{id}/evidence`, `GET /complaints/{id}/evidence/{evidenceId}/image` |
| Admin | `GET /admin/overview`, `/users`, `/listings`, `/deals`, `/payments`, `/audit`; `POST /admin/maintenance/run`; `POST /admin/users/{id}/verify`, `/reject-verification`, `/role`; `POST /admin/listings/{id}/remove`, `/restore`; `GET /admin/trust/accounts`, `GET /admin/trust/accounts/{userId}`, `POST /admin/trust/scan`, `POST /admin/trust/accounts/{userId}/actions`, `POST /admin/trust/flags/{id}/dismiss`; `GET /admin/complaints`, `GET /admin/complaints/{id}`, `POST /admin/complaints/{id}/review`, `/request-info`, `/resolve`, `/dismiss` |
