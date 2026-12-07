# Rentaly — Project Architecture (Beginner Friendly)

This document explains how the **current** application works, in plain language, using the real code
in this repository. Read it top to bottom and you will be able to explain the project in a review.

> The active application is the **[`rental-app/`](rental-app/)** folder. The repository root also has
> an older Thymeleaf version (`src/`, root `pom.xml`, root `Dockerfile`); that is legacy and is not
> described here.

---

## 1. The big picture

Rentaly is **one Spring Boot backend** plus **one React single-page app (SPA)**.

The Spring Boot app does three jobs at once:

1. Serves the **built React SPA** as static files.
2. Exposes a **REST API** under `/api/**`.
3. Talks to a **MySQL** database.

```
Browser (React SPA)
   │  fetch('/api/...', { credentials: 'include' })
   ▼
Spring Boot (Spring Security + REST controllers)
   │  JDBC / Hibernate
   ▼
MySQL 8
```

In development the React app runs separately on Vite (`:5173`) and proxies `/api` and `/csrf-token`
to Spring Boot (`:8080`), so the browser still sees everything as one origin and cookies work. In
production the React build is copied into `src/main/resources/static`, and one Spring Boot process
serves both the API and the UI on `:8080`.

---

## 2. The layers (and why we use them)

The backend uses **feature-based packages**. Each feature owns its own slice:

```
auth/        accounts, registration, driving license, current user
cars/        catalog, gallery images, search, recommendations, ratings enrichment
bookings/    create/cancel bookings, admin approval, pricing, overlap, ownership
payments/    simulated mock UPI QR sessions, expiry, confirmation
reviews/     car reviews, rating summary, verified-booking eligibility
chatbot/     rule-based RentBot backed by live queries
admin/       admin dashboard + management endpoints
shared/      security config, CSRF, SPA fallback, seeding, exceptions
```

Inside each feature:

```
controller/   -> handles HTTP requests, returns JSON (REST)
service/      -> business rules (pricing, overlap, status changes, payments, reviews)
repository/   -> talks to the database (Spring Data JPA)
entity/       -> Java classes mapped to database tables
dto/          -> request/response shapes (never expose entities with secrets)
```

The frontend mirrors this per page/component under `frontend/src`.

Restaurant analogy:

- **Controller** = waiter (takes the order, returns the dish)
- **Service** = kitchen (does the real work, follows the recipes/rules)
- **Repository** = pantry (gets and stores ingredients)
- **Entity** = ingredients
- **Database** = warehouse

The waiter does not cook, and the kitchen does not wait tables.

---

## 3. How a request travels

### Example A: browsing cars (`GET /api/cars`)

1. React calls `apiGet('/api/cars?keyword=swift')` (`frontend/src/api/client.ts`).
2. `fetch` sends the request with `credentials: 'include'` (session cookie).
3. **Spring Security** sees `GET /api/cars` is public and allows it.
4. `CarController.search(...)` calls `CarService.search(...)`.
5. `CarService` filters active cars by keyword/brand/model/category, fuel type and max hourly price,
   then enriches each car with its average rating and review count.
6. `CarRepository.findByActiveTrue()` runs the query; Hibernate returns `Car` entities.
7. The controller serialises the list to JSON. React renders `CarCard`s.

```
GET /api/cars
  -> Security (public)
  -> CarController.search()
  -> CarService.search()
  -> CarRepository -> Hibernate -> MySQL
  <- List<Car> as JSON (with rating fields)
  -> React renders cards
```

### Example B: booking a car with payment (`POST /api/payments/initiate`)

1. React submits `{ carId, pickupDatetime, returnDatetime }` with the `X-XSRF-TOKEN` header.
2. **Spring Security** checks the session and CSRF token. `/api/payments/**` requires `ROLE_USER`.
3. `PaymentController.initiate` loads the current `User` and calls `PaymentService.initiatePayment`.
4. The service calls `BookingService.createBooking`, which:
   - validates the date/time range,
   - **pessimistically locks** the car row (`CarRepository.lockById`),
   - re-checks for **overlapping** active bookings,
   - computes `billableHours = ceil(hours)` (minimum 1) and `totalPrice`,
   - saves a `Booking` with status `PENDING`.
5. The service then creates a **mock UPI QR payment session** (`Payment`, status `PENDING`,
   expires in 5 minutes) and returns it. React opens `MockQrPaymentModal`.
6. On submit, React posts the 12-digit UPI reference to `/api/payments/{id}/submit`. The service:
   - re-locks the car, re-checks availability and re-computes the authoritative amount,
   - validates the reference (12 digits, unique),
   - marks the payment `SUCCESS` and the booking `CONFIRMED`.
7. React shows the confirmed booking in My Bookings.

```
POST /api/payments/initiate
  -> Security (ROLE_USER + CSRF)
  -> PaymentController -> PaymentService
       -> BookingService.createBooking()  -> Booking PENDING
       -> create pending Payment (5-min expiry)
  <- PaymentResponse (amount, expiry, demo notice)
POST /api/payments/{id}/submit
  -> validate + lock + re-check price/overlap
  -> Payment SUCCESS + Booking CONFIRMED
```

### Example C: an admin action (`POST /api/admin/bookings/{id}/confirm`)

1. Security requires `ROLE_ADMIN` for `/api/admin/**`; `AdminController` is also annotated
   `@PreAuthorize("hasRole('ADMIN')")` (two levels of protection).
2. `AdminController.confirm` calls `BookingService.confirmBooking`.
3. The service checks the current status (`PENDING`) before setting `CONFIRMED`.
4. A `BusinessException` for an invalid transition is returned as `400` with a readable message.

---

## 4. The frontend (React + TypeScript)

Key pieces under `frontend/src`:

| File / folder | Job |
|---|---|
| `api/client.ts` | `fetch` wrapper: sends cookies, attaches `X-XSRF-TOKEN`, parses errors |
| `context/AuthContext.tsx` | Loads the current user, exposes `login`, `register`, `logout` |
| `components/Navbar.tsx`, `Footer.tsx` | Public chrome |
| `components/CarCard.tsx` | Car card with price + rating |
| `components/VehicleGallery.tsx` | Multi-image car gallery |
| `components/BookingCalendar.tsx` | Colour-coded availability calendar (green/amber/red/grey) |
| `components/MockQrPaymentModal.tsx` | Simulated UPI QR payment flow |
| `components/CarReviewsSection.tsx` | Rating summary, review list, submit + helpful |
| `components/RecommendedCars.tsx` | Similar/available car suggestions |
| `components/Chatbot.tsx` | Floating RentBot with typing animation |
| `components/ProtectedRoute.tsx` | Role gate for `/user/**` and `/admin/**` |
| `components/StatCard.tsx` | Dashboard metric tiles |
| `layouts/SiteLayout.tsx` | Public navbar + footer + chatbot |
| `layouts/DashboardLayout.tsx` | Role-aware sidebar for customer/admin |
| `pages/*` | Landing, BrowseCars, CarDetails, Login, Register, Customer*, Admin*, Legal, NotFound |
| `types.ts`, `utils/format.ts` | Shared types + formatting helpers |

### The API client and CSRF

Session auth + CSRF means every mutation needs a token. `client.ts`:

1. Reads the `XSRF-TOKEN` cookie.
2. If missing, calls `GET /api/csrf-token` to obtain one.
3. Sends it as `X-XSRF-TOKEN` on POST/PUT/DELETE.
4. Always uses `credentials: 'include'`.

This is why login, booking, payment, cancelling and admin actions all work with cookies.

### Routing

React Router (see `App.tsx`) handles:

- Public: `/`, `/cars`, `/cars/:id`, `/terms`, `/privacy`, `/login`, `/register`.
- Customer (protected, `USER`): `/user/dashboard`, `/user/bookings`, `/user/profile`.
- Admin (protected, `ADMIN`): `/admin/dashboard`, `/admin/cars`, `/admin/bookings`, `/admin/customers`.
- `/dashboard` redirects by role; `/login` redirects authenticated users.
- `*` renders the custom 404.

`ProtectedRoute` checks the role from `AuthContext` and redirects unauthenticated or wrong-role users.

---

## 5. The backend entities

### `User` (`users`)
`password` is a BCrypt hash annotated `@JsonIgnore`, so it can never leak through an API response.
Also stores `drivingLicensePath` and `drivingLicenseVerified`. `@PrePersist` sets `createdAt`.

### `Car` (`cars`)
`pricePerHour` is the hourly rate; `active` marks whether the car is bookable. Extra fields include
`category`, `manufacturingYear` and `mileage`. `averageRating` and `reviewCount` are `@Transient`
values filled from review aggregates (not stored on the car row).

### `CarImage` (`car_images`)
One gallery photo per row, with `viewType`, `displayOrder` and source/attribution metadata
(Wikimedia Commons links, credits, captions).

### `Booking` (`bookings`)
Stores the **actual** duration (`totalHours`) and the **billable** duration (`billableHours`), plus a
**price snapshot** (`pricePerHourSnapshot`) so later price changes never alter historical bookings.
`@PrePersist` computes the durations and defaults the status to `PENDING`.

### `Payment` (`payments`)
A simulated UPI QR session linked to a booking, user and car. Stores amount, `upiReferenceId`
(unique 12 digits), `transactionId` (unique mock id), method/mode, status, and the 5-minute
`expiresAt` / `completedAt` / `failureReason`. `@PrePersist` sets `createdAt`, `expiresAt`, `PENDING`.

### `Review` (`reviews`)
Car feedback with a 1–5 rating, title, comment, helpful count, pros/cons tags, and two flags:
`demo` (clearly labelled sample review) and `verifiedBooking` (posted after a completed rental).
`bookingId` is unique so each booking can be reviewed at most once.

Relationships (mostly unidirectional, simple):

```java
// Booking
@ManyToOne(optional = false) @JoinColumn(name = "user_id") private User user;
@ManyToOne(optional = false) @JoinColumn(name = "car_id")  private Car car;

// Payment
@ManyToOne @JoinColumn(name = "booking_id") private Booking booking;
@ManyToOne @JoinColumn(name = "user_id")    private User user;
@ManyToOne @JoinColumn(name = "car_id")     private Car car;

// Review
@ManyToOne @JoinColumn(name = "car_id")     private Car car;
@ManyToOne @JoinColumn(name = "user_id")    private User user;      // nullable for demo seeds
@ManyToOne @JoinColumn(name = "booking_id") private Booking booking; // nullable, unique
```

- One user → many bookings, payments, reviews.
- One car → many bookings, images, reviews.
- Each booking belongs to exactly one user and one car.

---

## 6. Security in detail

### Session authentication
`SecurityConfig` uses Spring Security form login at `POST /api/auth/login` with parameters `email`
and `password`. On success it writes a JSON `AuthResponse` (message + safe user profile). The session
is stored server-side; the browser keeps an **HttpOnly** `JSESSIONID` cookie.

### CSRF
CSRF stays **ON**. `CookieCsrfTokenRepository.withHttpOnlyFalse()` writes a readable `XSRF-TOKEN`
cookie. The React client echoes it in the `X-XSRF-TOKEN` header. `CsrfTokenRequestAttributeHandler`
(plain, not XOR-masked) makes the cookie value directly usable as the header value.
`GET /api/csrf-token` also returns the token as JSON.

### CORS
CORS allows the Vite dev origin `http://localhost:5173` (or `APP_CORS_ALLOWED_ORIGINS`, comma
separated) with credentials, so the separate dev server can call the API.

### Roles
- `/api/admin/**` → `ROLE_ADMIN` (also `@PreAuthorize` on `AdminController`).
- `/api/bookings/**`, `/api/payments/**`, `/api/reviews/**`, `POST /api/cars/*/reviews` → `ROLE_USER`.
- Public: `GET /api/cars/**`, `/api/chatbot/**`, `/api/csrf-token`, `/api/auth/register`,
  `/api/auth/login`, `/api/auth/logout`, `/error`.
- Everything else (the SPA, static assets, legal pages) is public.

Unauthenticated API calls get **401 JSON**; wrong-role calls get **403 JSON** (no HTML redirects).

### Why sessions, not JWT?
For a same-origin SPA served by Spring Boot, sessions are simpler and safer by default: one cookie,
server-side revocation, and built-in CSRF support. No token refresh logic is needed.

### Ownership and lock levels
1. **URL rules** + `@PreAuthorize("hasRole('ADMIN')")`.
2. **Ownership checks** in services: `BookingService.getBookingForUser(...)` uses
   `findByIdAndUserId`, and `PaymentService.loadOwnedPayment(...)` uses `findByIdAndUserId`, so a
   customer cannot read/pay another customer's record even by changing the id.
3. **Pessimistic row lock** on the car before overlap checks (see below).

---

## 7. Pricing, overlap and concurrency

All rental rules live in `BookingService`:

```java
int billableHours = Math.max(1, (int) Math.ceil(actualHours(pickup, ret)));
BigDecimal total = pricePerHour.multiply(BigDecimal.valueOf(billableHours));
```

Overlap query (`BookingRepository.findOverlapping`):

```sql
WHERE b.car.id = :carId
  AND b.bookingStatus IN :statuses      -- PENDING, CONFIRMED
  AND b.pickupDatetime < :end
  AND b.returnDatetime > :start
```

Two intervals overlap when each starts before the other ends. Adjacent intervals (`end == start`) do
**not** overlap.

### Concurrency
Before the overlap check, the service calls `carRepository.lockById(carId)`, annotated
`@Lock(LockModeType.PESSIMISTIC_WRITE)`. This serialises competing bookings for the same car so two
requests cannot both pass the check and save. `PaymentService.submitPayment` repeats the lock and
re-checks availability and the authoritative amount before confirming.

---

## 8. Payments (mock UPI QR)

`PaymentService` simulates a UPI QR payment. **No real money moves; it is a demo.**

- `initiatePayment` creates the booking (`PENDING`) and a payment session (`PENDING`, 5-minute expiry).
- `retryPayment` reuses an active session, or starts a fresh booking/session if the old one expired.
- `submitPayment` requires a **unique 12-digit numeric** `upiReferenceId`, re-locks the car, re-checks
  overlap, recalculates the amount from `car.pricePerHour × booking.billableHours`, then marks the
  payment `SUCCESS` and the booking `CONFIRMED`.
- `cancelPayment` / `expirePayment` / the scheduled `expireOverdueSessions` (every 30s) release the
  slot by cancelling an unpaid `PENDING` booking.
- Duplicate submissions and duplicate references are rejected.

`PaymentStatus`: `PENDING`, `SUCCESS`, `FAILED`, `EXPIRED`, `CANCELLED`.

> Note: admin “revenue” on the dashboard is the sum of **completed booking totals**
> (`sumTotalPriceByStatus(COMPLETED)`), i.e. recorded rental value, not real payment settlement.

---

## 9. Reviews, ratings and eligibility

`ReviewService`:

- Builds a **summary**: total reviews, demo vs real counts, average rating, satisfaction %
  (reviews ≥ 4★), a 5→1★ distribution, and the top pros/cons tags.
- **Eligibility**: only a customer with a `COMPLETED` booking for that car, with that booking not yet
  reviewed, may submit. `resolveEligibleBooking` enforces ownership, status and one-review-per-booking.
- **Sorting**: relevant (verified + helpful + recent), recent, highest, lowest; plus a star filter.
- `CarService.enrichRatings` uses `ReviewRepository.summarizeRatingsByCar()` to add `averageRating`
  and `reviewCount` to car responses.
- Seeded demo reviews are clearly labelled (`is_demo`, names like “Sample Profile … (Demo)”).

---

## 10. The chatbot (RentBot)

`ChatbotService` is a **rule-based** assistant. It inspects the message for intents and answers using
**live database queries** (cars, bookings, payments, users):

- availability (today / tomorrow / a custom window like `10 AM to 2 PM`),
- price of a named car,
- cars under a budget (`under ₹80 per hour`),
- automatic/manual, petrol/diesel/electric, seat filters,
- how to book, my bookings (with payment status), and cancellation help,
- greetings, help and a helpful fallback.

`ChatbotController` passes the authenticated user's email to the service (so “my bookings” works) and
never trusts an email supplied by the client.

---

## 11. SPA routing in production

Because React Router owns paths like `/cars` and `/admin/dashboard`, a hard refresh would normally
return a 404 from Spring Boot. `SpaFallbackFilter` forwards any non-API, non-static, non-file request
to `/index.html`, letting React Router take over. Paths starting with `/api/`, `/csrf-token`,
`/error`, `/static/`, or containing a dot pass through unchanged.

---

## 12. Docker

`docker-compose.yml` defines two services:

```yaml
services:
  db:          # mysql:8.0, host port 3307 -> container 3306, named volume
  backend-app: # built from the Dockerfile, port 8080, waits for db health
```

The `Dockerfile` has three stages:

1. **frontend** (`node:20-alpine`): `npm ci` + `npm run build` → static files.
2. **build** (`maven:3.9-eclipse-temurin-17`): copy source + built SPA, `mvn package` → jar.
3. **runtime** (`eclipse-temurin:17-jre`): copy only the jar, run it with `TZ=Asia/Kolkata`.

Why host port **3307** for MySQL? To avoid clashing with a local MySQL on 3306. Inside the Docker
network the backend still uses `db:3306`.

---

## 13. Startup data

`DataInitializer` runs once at startup:

- Creates the admin (`admin@rentaly.com` / `Admin@123` by default) **only if missing**. Existing admin
  passwords are never overwritten.
- Seeds **14 sample cars** **only if the `cars` table is empty** (and upgrades old placeholder images
  on existing seeded cars).
- Seeds gallery image metadata (`car_images`) and clearly labelled **demo reviews** when missing.
- Can be disabled with `RENTALY_INIT_ENABLED=false`.

---

## 14. How to run and test

```powershell
cd rental-app

# tests (H2 in-memory, no MySQL needed)
.\mvnw.cmd test

# full stack in Docker
docker compose up -d --build

# or local backend + Vite dev server
docker compose up -d db
$env:DB_URL="jdbc:mysql://localhost:3307/rentaly_db?useSSL=false&allowPublicKeyRetrieval=true&serverTimezone=UTC"
.\mvnw.cmd spring-boot:run
# second terminal:
cd frontend; npm install; npm run dev
```

Open http://localhost:8080 (Docker) or http://localhost:5173 (dev). The dev server proxies `/api` and
`/csrf-token` to `:8080`.

---

## 15. Glossary

- **Entity**: Java class mapped to a database table.
- **Repository**: Spring Data interface that performs database operations.
- **Service**: class with business rules.
- **DTO**: simple object used to carry data across the API boundary.
- **SPA**: single-page app; React Router changes views without full page reloads.
- **Session**: server-side login state referenced by a cookie.
- **CSRF**: protection against forged requests; a token is required on mutations.
- **BCrypt**: one-way password hashing.
- **JPA/Hibernate**: maps Java objects to SQL.
- **Pessimistic lock**: a database lock that blocks concurrent writers to the same row.
- **Healthcheck**: Docker check that decides when a container is ready.
- **Mock payment**: a simulated UPI QR flow for demonstration; no real money is transferred.
