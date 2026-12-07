# Rentaly — Car Rental Management System

A full-stack car rental platform built with **Spring Boot (REST API + session security)** and a
**React + TypeScript (Vite) single-page app**. It has two kinds of users — **ADMIN** and
**CUSTOMER** — each with their own dashboard. Customers browse an hourly-rate fleet, check live
availability, book a car, and complete a **simulated UPI QR payment**. Admins manage cars, bookings,
driving-license verification, customers, and revenue.

> The **active application lives in [`rental-app/`](rental-app/)**. The repository root also still
> contains an older Thymeleaf-based version (`src/`, root `pom.xml`, root `Dockerfile`); that is
> legacy and is **not** the app described here. All commands below run inside `rental-app/`.

---

## 1. Project overview

```
Browser (React SPA)
   │  fetch('/api/...', { credentials: 'include', X-XSRF-TOKEN })
   ▼
Spring Boot 3 (Security + REST controllers, serves the built SPA)
   │  JPA / Hibernate
   ▼
MySQL 8
```

In development the React app runs on Vite (`:5173`) and proxies `/api` and `/csrf-token` to Spring
Boot (`:8080`). In production the React build is copied into Spring Boot's static resources, so a
single Spring Boot process serves both the API and the UI on `:8080`.

---

## 2. Features

### Public / guest
- Landing page with hero, search, fleet stats, featured cars, how-it-works, about and CTA.
- Browse cars with search + filters (keyword, fuel type, max hourly price).
- Car details page with a multi-image gallery, live price estimate and a colour-coded availability
  calendar (green/amber/red/grey legend).
- Occupied time slots are exposed as **times only** — no customer data leaks.
- Customer reviews and rating breakdown per car.
- Rule-based **RentBot** chatbot backed by live data.
- Terms & Conditions, Privacy Policy and a custom 404 page.

### Customer (`ROLE_USER`)
- Register (optionally uploading a driving license) and log in with session-based auth.
- Browse and filter the fleet; view full car details and gallery.
- Request a booking with pickup/return date + time and a live price preview.
- Complete a **mock UPI QR payment** (5-minute session, unique 12-digit reference).
- See only their own bookings, with booking + payment status.
- Cancel pending or upcoming confirmed bookings.
- Leave a **verified review** after a completed booking; mark reviews helpful.
- Read-only profile showing driving-license verification status.

### Admin (`ROLE_ADMIN`)
- Dashboard with live statistics (cars, available cars, customers, bookings by status, revenue).
- Add / edit / delete cars (delete blocked while active bookings exist).
- View all bookings and confirm / reject / complete them (valid transitions only).
- View all customers, open a customer's bookings, and preview + verify driving licenses.
- See the recorded revenue from completed bookings.

### Security
- BCrypt password hashing; passwords never serialised (`@JsonIgnore`).
- Session auth with an HttpOnly `JSESSIONID` cookie.
- CSRF ON: readable `XSRF-TOKEN` cookie echoed as `X-XSRF-TOKEN`.
- Role-based access (`ROLE_ADMIN`, `ROLE_USER`) via URL rules + `@PreAuthorize`.
- 401/403 returned as JSON for API calls.
- Ownership checks so a customer can never read or cancel another customer's booking.
- Pessimistic car lock to prevent overlapping/double bookings under concurrency.

---

## 3. Technology stack

| Layer | Technology |
|---|---|
| Language | Java 17 |
| Backend | Spring Boot 3.5.4 (REST) |
| Build tool | Maven (wrapper included) |
| Security | Spring Security (session + form login + CSRF) |
| Persistence | Spring Data JPA / Hibernate |
| Database | MySQL 8 |
| Validation | Jakarta Bean Validation |
| Frontend | React 18 + TypeScript |
| Build/dev server | Vite 5 |
| Routing | React Router 6 |
| Styling | Tailwind CSS 3 |
| Icons | lucide-react |
| Payments | Simulated mock UPI QR (no real money) |
| Containerization | Docker + Docker Compose (multi-stage) |
| Tests | JUnit 5, Mockito, MockMvc, Spring Security Test, H2 (in-memory) |
| CI | GitHub Actions + Jenkinsfile |

---

## 4. Repository layout

```
rentaly/                              # repository root
├── readme.md                         # this file
├── PROJECT_ARCHITECTURE.md           # beginner-friendly deep dive
├── FEATURES.md                       # feature inventory
├── .github/workflows/ci.yml          # GitHub Actions (backend + frontend)
├── rental-app/                       # ← ACTIVE APPLICATION
│   ├── pom.xml
│   ├── mvnw / mvnw.cmd               # Maven wrapper
│   ├── Dockerfile                    # 3-stage: React build -> Maven jar -> JRE
│   ├── docker-compose.yml            # MySQL + backend
│   ├── Jenkinsfile                   # Jenkins pipeline
│   ├── .env.example
│   ├── frontend/                     # React + TypeScript SPA
│   │   ├── package.json
│   │   ├── vite.config.ts            # dev proxy + build → backend static
│   │   ├── tailwind.config.js
│   │   └── src/
│   │       ├── api/client.ts         # fetch wrapper (+ CSRF)
│   │       ├── context/AuthContext.tsx
│   │       ├── components/           # Navbar, CarCard, BookingCalendar, Chatbot,
│   │       │                         # VehicleGallery, CarReviewsSection,
│   │       │                         # MockQrPaymentModal, RecommendedCars, ...
│   │       ├── layouts/              # SiteLayout, DashboardLayout
│   │       ├── pages/                # Landing, BrowseCars, CarDetails, Login,
│   │       │                         # Register, Customer*, Admin*, Legal, NotFound
│   │       ├── types.ts
│   │       └── utils/format.ts
│   └── src/
│       ├── main/
│       │   ├── java/com/rentaly/
│       │   │   ├── RentalyApplication.java
│       │   │   ├── admin/controller/AdminController.java
│       │   │   ├── auth/              # controller, dto, entity, repository, service
│       │   │   ├── bookings/          # controller, dto, entity, repository, service
│       │   │   ├── cars/              # controller, dto, entity, repository, service
│       │   │   ├── chatbot/           # controller, dto, service
│       │   │   ├── payments/          # controller, dto, entity, repository, service
│       │   │   ├── reviews/           # controller, dto, entity, repository, service
│       │   │   └── shared/
│       │   │       ├── config/        # SecurityConfig, DataInitializer,
│       │   │       │                  # CsrfTokenController, SpaFallbackFilter,
│       │   │       │                  # RoleBasedAuthSuccessHandler
│       │   │       ├── exception/     # BusinessException, ResourceNotFound, handler
│       │   │       └── security/      # CustomUserDetailsService
│       │   └── resources/
│       │       ├── application.properties
│       │       └── static/            # built SPA + /images/cars/** galleries
│       └── test/
│           ├── java/com/rentaly/...   # 52 tests in 9 classes
│           └── resources/application.properties   # H2 test config
└── src/                              # LEGACY Thymeleaf version (not active)
```

The backend uses **feature-based packages** (`auth`, `cars`, `bookings`, `payments`, `reviews`,
`chatbot`, `admin`, `shared`). Each feature owns its controller, service, repository, entity and DTOs.

---

## 5. REST API

### Public

| Method | Path | Purpose |
|---|---|---|
| GET | `/api/cars?keyword=&fuelType=&maxPrice=` | Search / filter active cars |
| GET | `/api/cars/{id}` | Car details |
| GET | `/api/cars/{id}/images` | Gallery images + attribution |
| GET | `/api/cars/{id}/recommendations?pickupDatetime=&returnDatetime=` | Similar/available cars |
| GET | `/api/cars/available` | All active cars |
| GET | `/api/cars/{id}/booked-slots` | Occupied slots (times only) |
| GET | `/api/cars/{id}/reviews?sort=&rating=` | Reviews, summary + eligibility |
| GET | `/api/csrf-token` | Issue/read CSRF token |
| POST | `/api/chatbot/message` | Rule-based assistant |
| POST | `/api/auth/register` | Register (JSON or multipart + driving license) |

### Authentication

| Method | Path | Purpose |
|---|---|---|
| POST | `/api/auth/login` | Session login (`email`, `password`) |
| POST | `/api/auth/logout` | Invalidate session |
| GET | `/api/auth/user` | Current user profile |

### Customer (`ROLE_USER`)

| Method | Path | Purpose |
|---|---|---|
| POST | `/api/bookings` | Create a booking directly (PENDING) |
| GET | `/api/bookings` | My bookings (with latest payment) |
| GET | `/api/bookings/{id}` | One of my bookings |
| POST | `/api/bookings/{id}/cancel` | Cancel eligible booking |
| POST | `/api/payments/initiate` | Create booking + mock QR session |
| POST | `/api/payments/retry/{bookingId}` | Retry payment for a booking |
| GET | `/api/payments/{paymentId}` | Payment session |
| POST | `/api/payments/{paymentId}/submit` | Submit UPI reference → confirm |
| POST | `/api/payments/{paymentId}/cancel` | Cancel payment (releases slot) |
| POST | `/api/payments/{paymentId}/expire` | Force expiry check |
| POST | `/api/cars/{carId}/reviews` | Submit a verified review |
| POST | `/api/reviews/{reviewId}/helpful` | Mark review helpful |

### Admin (`ROLE_ADMIN`)

| Method | Path | Purpose |
|---|---|---|
| GET | `/api/admin/dashboard` | Live statistics + revenue |
| GET | `/api/admin/cars` | All cars |
| POST | `/api/admin/cars` | Add car |
| GET | `/api/admin/cars/{id}` | Car details |
| PUT | `/api/admin/cars/{id}` | Edit car |
| DELETE | `/api/admin/cars/{id}` | Delete car (blocked if active bookings) |
| GET | `/api/admin/bookings` | All bookings |
| POST | `/api/admin/bookings/{id}/confirm` | Confirm a pending booking |
| POST | `/api/admin/bookings/{id}/reject` | Reject a pending booking |
| POST | `/api/admin/bookings/{id}/complete` | Complete a confirmed booking |
| GET | `/api/admin/customers` | All customers |
| GET | `/api/admin/customers/{id}/driving-license` | Preview license file |
| POST | `/api/admin/customers/{id}/verify-driving-license` | Verify license |
| GET | `/api/admin/customers/{id}/bookings` | A customer's bookings |
| GET | `/api/admin/revenue` | Completed booking revenue |

---

## 6. Database design

Hibernate creates/updates the schema (`spring.jpa.hibernate.ddl-auto=update`).

### `users`
| Column | Notes |
|---|---|
| id | primary key |
| full_name | customer/admin name |
| email | unique login name |
| password | BCrypt hash (`@JsonIgnore`) |
| phone | contact number |
| driving_license_path | uploaded license filename (nullable) |
| driving_license_verified | boolean |
| role | `ADMIN` or `USER` |
| created_at | timestamp |

### `cars`
| Column | Notes |
|---|---|
| id | primary key |
| car_name, brand, model | description |
| registration_number | unique |
| description | free text |
| price_per_hour | decimal (INR) |
| image_url | primary image path/URL |
| seating_capacity | number |
| fuel_type, transmission | text |
| category | e.g. Hatchback, SUV, Sedan |
| manufacturing_year | integer |
| mileage | text |
| active | bookable flag |
| created_at | timestamp |

### `car_images`
| Column | Notes |
|---|---|
| id | primary key |
| car_id | FK → cars.id |
| image_url | gallery image path |
| view_type | Front / Side / Rear / Interior / Angle |
| source_website, source_url | attribution metadata |
| attribution, description | credit + caption |
| display_order | gallery order |

### `bookings`
| Column | Notes |
|---|---|
| id | primary key |
| user_id | FK → users.id |
| car_id | FK → cars.id |
| pickup_datetime, return_datetime | date + time |
| total_hours | actual duration |
| billable_hours | ceil(hours), min 1 |
| price_per_hour_snapshot | hourly rate frozen at booking |
| total_price | billable_hours × rate |
| booking_status | PENDING / CONFIRMED / REJECTED / CANCELLED / COMPLETED |
| created_at | timestamp |

### `payments`
| Column | Notes |
|---|---|
| id | primary key |
| booking_id, user_id, car_id | FKs |
| amount | authoritative server-side amount |
| upi_reference_id | unique, 12 digits |
| transaction_id | unique mock transaction id |
| payment_method | `MOCK_UPI_QR` |
| payment_mode | `DEMO_STATIC_QR` |
| payment_status | PENDING / SUCCESS / FAILED / EXPIRED / CANCELLED |
| created_at, expires_at (5 min), completed_at | timestamps |
| failure_reason | text |

### `reviews`
| Column | Notes |
|---|---|
| id | primary key |
| car_id | FK → cars.id |
| user_id, booking_id | FK (nullable for seeded demo reviews) |
| reviewer_name | display name |
| rating | 1–5 |
| title, comment | text |
| helpful_count | votes |
| is_demo | seeded sample review flag |
| verified_booking | completed-rental review flag |
| pros_tags, cons_tags | comma-separated tags |
| created_at | timestamp |

Relationships:
- One user → many bookings, payments, reviews.
- One car → many bookings, images, reviews.
- One booking → at most one review and many payment attempts.

> `ddl-auto=update` is convenient for development. In production you would use controlled
> migrations (e.g. Flyway) instead.

---

## 7. Roles and permissions

| Action | Guest | CUSTOMER | ADMIN |
|---|---|---|---|
| Browse cars / reviews / chatbot | yes | yes | yes |
| Register / login | yes | — | — |
| Create booking + payment | no | yes | no |
| View / cancel own bookings | no | yes | no |
| Submit verified review | no | yes | no |
| Confirm / reject / complete bookings | no | no | yes |
| Manage cars | no | no | yes |
| View customers / verify licenses | no | no | yes |

Security rules (`SecurityConfig`):
- Public: `GET /api/cars/**`, `/api/chatbot/**`, `/api/csrf-token`, `/api/auth/register`,
  `/api/auth/login`, `/api/auth/logout`, `/error`, and all static/SPA assets.
- `ROLE_ADMIN`: `/api/admin/**`.
- `ROLE_USER`: `/api/bookings/**`, `/api/payments/**`, `POST /api/cars/*/reviews`, `/api/reviews/**`.
- `GET /api/auth/user`: authenticated.

---

## 8. Authentication and CSRF flow

1. Customer registers at `/register` (optionally uploading a driving license).
2. Password is hashed with BCrypt and saved with role `USER`.
3. Login posts `email` + `password` (form-urlencoded) to `/api/auth/login`.
4. Spring Security verifies the password and creates a session (`JSESSIONID`, HttpOnly).
5. The React client reads the readable `XSRF-TOKEN` cookie and sends it as `X-XSRF-TOKEN` on
   mutations. If it is missing, `client.ts` calls `GET /api/csrf-token` first.
6. Logout posts to `/api/auth/logout`, invalidates the session and deletes both cookies.

```mermaid
sequenceDiagram
    participant U as User
    participant B as Browser (React)
    participant S as Spring Security
    participant DB as MySQL

    U->>B: Enter email + password
    B->>S: POST /api/auth/login
    S->>DB: Load user by email
    DB-->>S: User + BCrypt hash
    S->>S: Compare password
    alt valid
        S-->>B: 200 JSON + JSESSIONID cookie
        B->>B: Redirect by role
    else invalid
        S-->>B: 401 JSON
    end
```

---

## 9. Booking + payment workflow

The UI books through the payment flow; a successful payment confirms the booking.

```
POST /api/payments/initiate
   -> BookingService.createBooking()  (validates dates, overlap, price) -> PENDING
   -> PaymentService creates a mock UPI QR session (5-minute expiry)  -> PENDING
POST /api/payments/{id}/submit  (12-digit unique UPI reference)
   -> server re-checks availability + authoritative price
   -> Payment SUCCESS, Booking CONFIRMED
```

Statuses:
- Booking: `PENDING → CONFIRMED → COMPLETED`, or `PENDING → REJECTED`, or cancel to `CANCELLED`.
- Payment: `PENDING → SUCCESS`, or `PENDING → CANCELLED / EXPIRED / FAILED`.

Rules enforced in the services:
- Pickup cannot be in the past; return must be after pickup.
- `billableHours = ceil(hours)`, minimum 1; `totalPrice = billableHours × pricePerHour`.
- The hourly price is snapshotted on the booking; payment re-verifies the amount on the server.
- Overlapping `PENDING`/`CONFIRMED` bookings block the car; adjacent slots do not overlap.
- Only `PENDING` can be confirmed/rejected; only `CONFIRMED` after the return time can be completed.
- Customers can cancel only `PENDING`/`CONFIRMED` bookings before the rental starts.
- Expired or cancelled payments automatically cancel the unpaid `PENDING` booking and release the slot.
- A car with active bookings cannot be deleted.
- Reviews require a `COMPLETED` booking for that car, one review per booking.

### Concurrency safety
Before the overlap check, `CarRepository.lockById` runs with `@Lock(PESSIMISTIC_WRITE)`, serialising
competing bookings for the same car so two requests cannot both pass the check. Payment submission
repeats the lock + overlap + pricing check before confirming.

---

## 10. RentBot chatbot

`ChatbotService` is a **rule-based** assistant that inspects the message for intents and answers from
**live database queries** (no external AI key). It handles availability (today/tomorrow/a time
window), prices for a named car, budget searches, automatic/manual/fuel/seats filters, fleet size,
how to book, my bookings (with payment status), cancellation help, greetings and a fallback.

`ChatbotController` passes the authenticated user's email to the service, so “my bookings” works and
never trusts an email supplied by the client.

---

## 11. Reviews and ratings

- `ReviewService` builds a Flipkart-style summary: average rating, satisfaction %, per-star
  distribution, top pros/cons tags, and a demo-vs-real count.
- Only customers with a `COMPLETED` booking for a car can post a **verified review**; one review per
  booking.
- Sorting supports relevant / recent / highest / lowest and a star filter.
- Seeded **demo** reviews are clearly labelled (`is_demo=true`, reviewer names prefixed
  “Sample Profile … (Demo)”).
- Car responses are enriched with average rating and review count.

---

## 12. Docker architecture

```
+---------------------------+        +----------------------+
|  backend-app              |  --->  |  db (MySQL 8)        |
|  Spring Boot + React SPA  |        |  internal :3306      |
|  :8080                    |        |  host :3307          |
+---------------------------+        +----------------------+
```

The `Dockerfile` has three stages:
1. **frontend** (`node:20-alpine`): `npm ci` + `npm run build` → static assets.
2. **build** (`maven:3.9-eclipse-temurin-17`): copy source + built SPA, `mvn package` → jar.
3. **runtime** (`eclipse-temurin:17-jre`): copy only the jar, run with `TZ=Asia/Kolkata`.

- The backend connects to `jdbc:mysql://db:3306/rentaly_db` (service name `db`).
- MySQL data is stored in the named volume `mysql_data` (persists across restarts).
- A healthcheck makes the backend wait until MySQL is ready.
- Host port **3307** avoids clashing with a locally installed MySQL on 3306; inside Docker it is 3306.

---

## 13. Running with Docker Compose (recommended)

```powershell
cd rental-app
docker compose up -d --build
```

This builds the backend image (React + jar), starts MySQL, waits for it to be healthy, then starts the app.

Useful commands:

```powershell
docker compose ps
docker compose logs -f backend-app
docker compose logs -f db
docker compose down            # stop, keeps data
docker compose down -v         # stop and delete the MySQL volume (clean DB)
```

Open http://localhost:8080

---

## 14. Local development (Maven + Vite)

Prerequisites: Java 17+, Node 20+, Docker Desktop (for the DB). No Maven install needed (wrapper included).

```powershell
cd rental-app

# 1) start only the database
docker compose up -d db

# 2) run the backend against the Docker DB (host port 3307)
$env:DB_URL="jdbc:mysql://localhost:3307/rentaly_db?useSSL=false&allowPublicKeyRetrieval=true&serverTimezone=UTC"
$env:DB_USERNAME="rentaly"
$env:DB_PASSWORD="rentaly123"
.\mvnw.cmd spring-boot:run

# 3) in a second terminal, run the React dev server
cd frontend
npm install
npm run dev
```

Open http://localhost:5173. Vite proxies `/api` and `/csrf-token` to Spring Boot on `:8080`, so the
browser sees a single origin and the session cookie works.

If you prefer your own MySQL on `localhost:3306`, create database `rentaly_db` and user
`rentaly` / `rentaly123`, then just run `.\mvnw.cmd spring-boot:run` (defaults point at 3306).

### Tests and checks

```powershell
cd rental-app
.\mvnw.cmd test                 # 52 tests, H2 in-memory, no MySQL needed

cd frontend
npm run typecheck               # tsc --noEmit
npm run build                   # production build into backend static resources
```

---

## 15. Default admin and seed data

Created by `DataInitializer` on first startup **only if the admin does not exist**:

```
Email:    admin@rentaly.com
Password: Admin@123
```

Override with environment variables (see `.env.example`):
`RENTALY_ADMIN_EMAIL`, `RENTALY_ADMIN_PASSWORD`, `RENTALY_ADMIN_NAME`.
Existing admin passwords are never overwritten. Disable seeding with `RENTALY_INIT_ENABLED=false`.

When the `cars` table is empty it seeds **14 sample cars** (Swift, i20, Nexon, City, Sonet, Glanza,
Kwid, XUV300, Virtus, BMW 3 Series, Creta, Seltos, Fortuner, Thar) with local gallery images and
clearly labelled demo reviews. No sample customers are created.

---

## 16. Application URLs

| Page | URL |
|---|---|
| Landing page | http://localhost:8080/ |
| Login | http://localhost:8080/login |
| Register | http://localhost:8080/register |
| Browse cars | http://localhost:8080/cars |
| Customer dashboard | http://localhost:8080/user/dashboard |
| My bookings | http://localhost:8080/user/bookings |
| My profile | http://localhost:8080/user/profile |
| Admin dashboard | http://localhost:8080/admin/dashboard |
| Manage cars | http://localhost:8080/admin/cars |
| Manage bookings | http://localhost:8080/admin/bookings |
| Customers | http://localhost:8080/admin/customers |
| MySQL (from host) | localhost:3307 (user `rentaly`, db `rentaly_db`) |

---

## 17. Configuration

Key settings in `rental-app/src/main/resources/application.properties` (all overridable by env):

| Property | Default | Purpose |
|---|---|---|
| `server.port` | `8080` (`SERVER_PORT`) | HTTP port |
| `spring.datasource.url` | `jdbc:mysql://localhost:3306/rentaly_db` (`DB_URL`) | Database |
| `spring.datasource.username` / `password` | `rentaly` / `rentaly123` (`DB_USERNAME`/`DB_PASSWORD`) | DB credentials |
| `spring.jpa.hibernate.ddl-auto` | `update` | Schema management |
| `spring.jackson.time-zone` | `Asia/Kolkata` | User-facing schedule timezone |
| `rentaly.init.enabled` | `true` (`RENTALY_INIT_ENABLED`) | Seed admin/cars/reviews |
| `rentaly.admin.email` / `password` | `admin@rentaly.com` / `Admin@123` | Seed admin |
| `rentaly.upload.dir` | `uploads/users` (`RENTALY_UPLOAD_DIR`) | Driving-license files |
| `app.cors.allowed-origins` | `http://localhost:5173` (`APP_CORS_ALLOWED_ORIGINS`) | Dev CORS |

---

## 18. Common errors and solutions

| Problem | Solution |
|---|---|
| `Port 8080 already in use` | Stop whatever uses 8080, or run with `SERVER_PORT=8081`. |
| `Port 3306 already in use` | A local MySQL is running. The compose file maps MySQL to host **3307**, so it is fine. |
| Backend starts before DB is ready | The compose healthcheck handles this; if running manually, start MySQL first. |
| Frontend calls fail in dev | Make sure the backend is on `:8080` and Vite (`:5173`) is proxying `/api`. |
| Tests fail about MySQL | Tests use H2. Ensure `src/test/resources/application.properties` exists. |
| Database looks wrong after experiments | `docker compose down -v` deletes the MySQL volume and all data. |
| Admin account missing | Check `rentaly.init.enabled=true` and the app logs. |
| Images not loading | Galleries use local files under `static/images/cars/**`; ensure they were copied/built. |
| Review submit blocked | You need a `COMPLETED` booking for that car and one review per booking. |
| Payment rejected | Use a unique **12-digit numeric** UPI reference before the 5-minute session expires. |

---

## 19. Tests

Run `.\mvnw.cmd test` (H2, no MySQL). **52 tests across 9 classes**:

| Test class | Tests | Focus |
|---|---|---|
| `BookingServiceTest` | 15 | Pricing, overlap, transitions, ownership, concurrency |
| `SecurityIntegrationTest` | 9 | Login, roles, 401/403, CSRF |
| `ChatbotServiceTest` | 9 | Intents, availability, prices, bookings |
| `CarServiceTest` | 6 | Catalog, search, delete rules, recommendations |
| `PaymentServiceTest` | 4 | Mock QR session, expiry, submit, idempotency |
| `ReviewServiceTest` | 3 | Eligibility, summary, helpful |
| `FeatureIntegrationTest` | 3 | End-to-end feature flows |
| `UserServiceTest` | 2 | Registration, hashing |
| `PasswordEncoderTest` | 1 | BCrypt |

---

## 20. CI (GitHub Actions + Jenkins)

**GitHub Actions** (`.github/workflows/ci.yml`) runs two jobs:
- **backend** — JDK 17, `mvn -B clean test` in `rental-app/`.
- **frontend** — Node 20, `npm ci`, `npm run typecheck`, `npm run build` in `rental-app/frontend/`.

**Jenkins** (`rental-app/Jenkinsfile`) is a declarative pipeline with stages: Environment → Frontend →
Build → Test → Package → Docker Image (skippable). Point the job at this repo and set the script path
to `rental-app/Jenkinsfile`. It assumes a Linux agent (`sh`) with Java 17 and Node 20; Docker is only
needed for the image stage. Tests use H2, so no database container is required.

---

## 21. Notes on the version history

The project began as a React + JWT + PostgreSQL app, then had a Thymeleaf/MySQL rewrite (still present
at the repository root as legacy), and the **current** version is the `rental-app/` folder: a React
SPA + REST backend with session security, MySQL, hourly pricing, mock UPI payments, car galleries and
verified reviews. The old root-level `src/`, `pom.xml`, `Dockerfile`, `docker-compose.yml` and
`Jenkinsfile` are kept only for reference and are not the active build.
