# Rentaly — Project Architecture (Beginner Friendly)

This document explains how the whole application works, in plain language, using the real code in
this repository. Read it top to bottom and you will be able to explain the project in a review.

---

## 1. The big picture

Rentaly is **one Spring Boot backend** plus **one React single-page app (SPA)**.

In production the Spring Boot app does three jobs at once:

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

In development the React app runs separately on Vite (`:5173`) and proxies API calls to Spring Boot
(`:8080`), so the browser still sees everything as one origin and cookies work.

---

## 2. The layers (and why we use them)

```
controller/   -> handles HTTP requests, returns JSON (REST)
service/      -> business rules (pricing, overlap, status changes, chatbot)
repository/   -> talks to the database (Spring Data JPA)
entity/       -> Java classes mapped to database tables
dto/          -> request/response shapes (never expose entities with secrets)
config/       -> security rules, SPA fallback, startup data
frontend/src/ -> React components, pages, API client, auth context
```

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
3. **Spring Security** sees `/api/cars` is public and allows it.
4. `CarController.search(...)` calls `CarService.search(...)`.
5. `CarService` filters active cars by keyword, fuel type, and max hourly price.
6. `CarRepository.findByActiveTrue()` runs the query; Hibernate returns `Car` entities.
7. The controller serialises the list to JSON. React renders `CarCard`s.

```
GET /api/cars
  -> Security (public)
  -> CarController.search()
  -> CarService.search()
  -> CarRepository -> Hibernate -> MySQL
  <- List<Car> as JSON
  -> React renders cards
```

### Example B: creating a booking (`POST /api/bookings`)

1. React submits `{ carId, pickupDatetime, returnDatetime }` with the `X-XSRF-TOKEN` header.
2. **Spring Security** checks the session and the CSRF token. `/api/bookings/**` requires `ROLE_USER`.
3. `BookingController.create` loads the current `User` and calls `BookingService.createBooking`.
4. The service:
   - validates the date/time range,
   - **pessimistically locks** the car row (`CarRepository.lockById`),
   - re-checks for **overlapping** active bookings,
   - computes `billableHours = ceil(hours)` (minimum 1) and `totalPrice`,
   - saves a `Booking` with status `PENDING`.
5. The controller returns the booking as JSON. React shows a success message and refreshes the
   calendar.

---

## 4. The frontend (React + TypeScript)

Key pieces under `frontend/src`:

| File / folder | Job |
|---|---|
| `api/client.ts` | `fetch` wrapper: sends cookies, attaches `X-XSRF-TOKEN`, parses errors |
| `context/AuthContext.tsx` | Loads the current user, exposes `login`, `register`, `logout` |
| `components/BookingCalendar.tsx` | Colour-coded availability calendar (green/amber/red/grey) |
| `components/Chatbot.tsx` | Floating RentBot with typing animation |
| `layouts/SiteLayout.tsx` | Public navbar + footer + chatbot |
| `layouts/DashboardLayout.tsx` | Role-aware sidebar for customer/admin |
| `pages/*` | Landing, Browse, Details, Login, Register, Customer, Admin, Legal, 404 |

### The API client and CSRF

Session auth + CSRF means every mutation needs a token. `client.ts`:

1. Reads the `XSRF-TOKEN` cookie.
2. If missing, calls `GET /api/csrf-token` to obtain one.
3. Sends it as `X-XSRF-TOKEN` on POST/PUT/DELETE.
4. Always uses `credentials: 'include'`.

This is why login, booking, cancelling, and admin actions all work with cookies.

### Routing

React Router handles `/`, `/cars`, `/cars/:id`, `/login`, `/register`, `/user/*`, `/admin/*`, and
legal pages. `ProtectedRoute` checks the role from `AuthContext` and redirects unauthenticated or
wrong-role users.

---

## 5. The backend entities

### `User`
Maps to `users`. `password` is a BCrypt hash and is annotated `@JsonIgnore` so it can never leak
through an API response. `@PrePersist` sets `createdAt`.

### `Car`
Maps to `cars`. `pricePerHour` is the hourly price; `active` marks whether the car is bookable.

### `Booking`
Maps to `bookings`. It stores both the **actual** duration (`totalHours`) and the **billable**
duration (`billableHours`), plus a **price snapshot** (`pricePerHourSnapshot`) so later price changes
never alter historical bookings.

Relationships (unidirectional, simple):

```java
@ManyToOne(optional = false)
@JoinColumn(name = "user_id", nullable = false)
private User user;

@ManyToOne(optional = false)
@JoinColumn(name = "car_id", nullable = false)
private Car car;
```

- One user → many bookings.
- One car → many bookings.
- Each booking belongs to exactly one user and one car.

---

## 6. Security in detail

### Session authentication
`SecurityConfig` uses Spring Security form login at `POST /api/auth/login` with parameters
`email` and `password`. On success it writes a JSON `AuthResponse` (message + safe user profile).
The session is stored server-side; the browser keeps an **HttpOnly** `JSESSIONID` cookie.

### CSRF
CSRF stays **ON**. `CookieCsrfTokenRepository.withHttpOnlyFalse()` writes a readable `XSRF-TOKEN`
cookie. The React client echoes it in the `X-XSRF-TOKEN` header. `CsrfTokenRequestAttributeHandler`
(plain, not XOR-masked) makes the cookie value directly usable as the header value.

### Roles
- `/api/admin/**` → `ROLE_ADMIN`
- `/api/bookings/**` → `ROLE_USER`
- Public: `/api/cars/**`, `/api/auth/register`, `/api/csrf-token`, `/api/chatbot/**`
- Everything else requires authentication.

Unauthenticated API calls get **401 JSON**; wrong-role calls get **403 JSON** (no HTML redirects).

### Why sessions, not JWT?
For a same-origin SPA served by Spring Boot, sessions are simpler and safer by default: one cookie,
server-side revocation, and built-in CSRF support. No token refresh logic is needed.

### Two levels of access control
1. **URL rules** in `SecurityConfig` + `@PreAuthorize("hasRole('ADMIN')")` on `AdminController`.
2. **Ownership checks** in the service: `BookingService.getBookingForUser(...)` uses
   `findByIdAndUserId`, so a customer cannot read another customer's booking even by changing the id.

---

## 7. Hourly pricing and overlap safety

All rules live in `BookingService`:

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

Two intervals overlap when each starts before the other ends. Adjacent intervals
(`end == start`) do **not** overlap.

### Concurrency
Before the overlap check, the service calls `carRepository.lockById(carId)`, which is annotated
`@Lock(LockModeType.PESSIMISTIC_WRITE)`. This serialises competing bookings for the same car so two
requests cannot both pass the check and save.

---

## 8. The chatbot (RentBot)

`ChatbotService` is a **rule-based** assistant. It inspects the message for intents and answers using
**live database queries**:

- availability (today / tomorrow / a custom time window like `10 AM to 2 PM`),
- price of a named car,
- cars under a budget (`under ₹80 per hour`),
- automatic vs manual cars,
- how to book, my bookings, and cancellation help,
- greetings and a helpful fallback.

`ChatbotController` passes the authenticated user's email to the service (so “my bookings” works)
and never trusts an email supplied by the client.

---

## 9. SPA routing in production

Because React Router owns paths like `/cars` and `/admin/dashboard`, a hard refresh would normally
return a 404 from Spring Boot. `SpaFallbackFilter` forwards any non-API, non-static, non-file request
to `/index.html`, letting React Router take over. API paths, `/error`, and real static files pass
through unchanged.

---

## 10. Docker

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

## 11. Startup data

`DataInitializer` runs once at startup:

- Creates the admin (`admin@rentaly.com` / `Admin@123` by default) **only if missing**. Existing
  admin passwords are never overwritten.
- Seeds ten affordable sample cars **only if the `cars` table is empty**.
- Can be disabled with `RENTALY_INIT_ENABLED=false`.

---

## 12. How to run and test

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

Open http://localhost:8080 (Docker) or http://localhost:5173 (dev).

---

## 13. Glossary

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
