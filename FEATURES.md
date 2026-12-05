# Rentaly — Feature Checklist

A complete, verified inventory of what the application does. Every item below is implemented and
wired to the backend (no fake or hardcoded data in the UI).

Legend: **Done** = implemented and working.

---

## 1. Public / guest

| Feature | Status | Where |
|---|---|---|
| Landing page with hero, search, stats, how-it-works, featured cars, about, CTA | Done | `pages/Landing.tsx` |
| Hero search navigates to filtered car list | Done | `Landing.tsx` |
| Browse all cars | Done | `pages/BrowseCars.tsx` |
| Search by keyword (name/brand) | Done | `GET /api/cars?keyword=` |
| Filter by fuel type | Done | `GET /api/cars?fuelType=` |
| Filter by max hourly price | Done | `GET /api/cars?maxPrice=` |
| Reset filters | Done | `BrowseCars.tsx` |
| Car details page | Done | `pages/CarDetails.tsx` |
| Colour-coded availability calendar (green/amber/red/grey + legend) | Done | `components/BookingCalendar.tsx` |
| Upcoming occupied slots on car page (privacy-safe, times only) | Done | `GET /api/cars/{id}/booked-slots` |
| Live price estimate while choosing times | Done | `CarDetails.tsx` |
| Terms & Conditions page | Done | `pages/Legal.tsx` (`/terms`) |
| Privacy Policy page | Done | `pages/Legal.tsx` (`/privacy`) |
| Custom 404 page | Done | `pages/NotFound.tsx` |

---

## 2. Authentication

| Feature | Status | Notes |
|---|---|---|
| Register a customer | Done | `POST /api/auth/register` (JSON), always `ROLE_USER` |
| Client-side password/phone validation | Done | `pages/Register.tsx` |
| Server-side validation (`@Valid`) | Done | `RegistrationDto` |
| Duplicate email rejection | Done | `UserService.register` |
| BCrypt password hashing | Done | `BCryptPasswordEncoder` |
| Session login (form-urlencoded) | Done | `POST /api/auth/login` |
| JSON success/failure responses | Done | `SecurityConfig` handlers |
| Logout | Done | `POST /api/auth/logout` |
| Current user endpoint | Done | `GET /api/auth/user` |
| Role-aware redirect after login | Done | `Login.tsx` |
| Passwords never exposed in JSON | Done | `@JsonIgnore` on `User.password` |

---

## 3. Customer

| Feature | Status | Notes |
|---|---|---|
| Customer dashboard with stats | Done | `pages/CustomerDashboard.tsx` |
| Upcoming rentals preview | Done | `CustomerDashboard.tsx` |
| Quick actions | Done | `CustomerDashboard.tsx` |
| My bookings list | Done | `pages/CustomerBookings.tsx` |
| Filter bookings by status | Done | All / Pending / Confirmed / Completed / Cancelled |
| Cancel eligible bookings | Done | `POST /api/bookings/{id}/cancel` |
| Booking ownership enforced | Done | `findByIdAndUserId` |
| My profile (read-only) | Done | `pages/Profile.tsx` |
| Create booking with date + time | Done | `POST /api/bookings` |
| Minimum 1 billable hour | Done | `BookingService` |
| Ceil-to-hour billing | Done | `BookingService` |
| Price snapshot stored per booking | Done | `pricePerHourSnapshot` |

---

## 4. Admin

| Feature | Status | Notes |
|---|---|---|
| Admin dashboard | Done | `pages/AdminDashboard.tsx` |
| Live stats (cars, available, customers, bookings by status) | Done | `GET /api/admin/dashboard` |
| Completed revenue figure | Done | `sumTotalPriceByStatus(COMPLETED)` |
| Recent bookings with inline actions | Done | `AdminDashboard.tsx` |
| Manage cars table | Done | `pages/AdminCars.tsx` |
| Add car (modal form) | Done | `POST /api/admin/cars` |
| Edit car (modal form) | Done | `PUT /api/admin/cars/{id}` |
| Delete car | Done | `DELETE /api/admin/cars/{id}` |
| Cannot delete a car with active bookings | Done | `CarService.delete` |
| Toggle car active/inactive | Done | via edit form |
| All bookings table | Done | `pages/AdminBookings.tsx` |
| Filter bookings by status | Done | `AdminBookings.tsx` |
| Confirm booking | Done | `POST /api/admin/bookings/{id}/confirm` |
| Reject booking | Done | `POST /api/admin/bookings/{id}/reject` |
| Complete booking | Done | `POST /api/admin/bookings/{id}/complete` |
| Customers table | Done | `pages/AdminCustomers.tsx` |
| View a customer's bookings (modal) | Done | `GET /api/admin/customers/{id}/bookings` |

---

## 5. Booking engine

| Rule | Status |
|---|---|
| Pickup cannot be in the past | Done |
| Return must be after pickup | Done |
| `billableHours = ceil(hours)`, minimum 1 | Done |
| `totalPrice = billableHours × pricePerHour` | Done |
| Overlap rule `existingStart < requestedEnd && existingEnd > requestedStart` | Done |
| Adjacent bookings allowed | Done |
| Only `PENDING`/`CONFIRMED` block a car | Done |
| Pessimistic car lock before overlap re-check | Done |
| Status transitions validated | Done |
| Customer cancel only before start | Done |
| Complete only after return time | Done |

---

## 6. Chatbot (RentBot)

| Capability | Status | Example input |
|---|---|---|
| Floating button (bottom-left) + chat window | Done | — |
| Typing animation for replies | Done | — |
| Quick suggestion chips | Done | — |
| Availability today/tomorrow | Done | “available cars tomorrow” |
| Availability for a time window | Done | “available 10 AM to 2 PM” |
| Price of a named car | Done | “price of swift” |
| Budget search | Done | “cars under ₹80/hour” |
| Automatic vs manual | Done | “automatic cars” |
| How to book | Done | “how do I book?” |
| My bookings | Done | “my bookings” (logged in) |
| Cancel help | Done | “cancel booking” |
| Greeting / fallback | Done | “hi” |

Backed by live DB queries in `ChatbotService`; no external AI key required.

---

## 7. Security & correctness

| Item | Status |
|---|---|
| Session authentication | Done |
| CSRF protection with cookie + header | Done |
| CORS for Vite dev origin | Done |
| Role rules for `/api/admin/**` and `/api/bookings/**` | Done |
| 401 JSON for unauthenticated API calls | Done |
| 403 JSON for wrong-role API calls | Done |
| SPA fallback for client-side routes | Done |
| Password hashes excluded from JSON | Done |
| Booked-slots endpoint exposes no customer data | Done |
| Concurrent booking protection | Done |

---

## 8. Frontend UX

| Item | Status |
|---|---|
| Responsive layout (mobile menu, collapsible sidebar) | Done |
| Loading skeletons | Done |
| Empty states with next actions | Done |
| Inline success/error messages | Done |
| Status badges with consistent colours | Done |
| Sticky booking panel on car details | Done |
| Accessible labels and aria attributes on key controls | Done |

---

## 9. Delivery & ops

| Item | Status |
|---|---|
| Dockerfile: React build → Maven jar → JRE runtime | Done |
| docker-compose: MySQL + backend (healthcheck) | Done |
| MySQL on host port 3307 (no clash with local 3306) | Done |
| Timezone `Asia/Kolkata` (JVM + Jackson) | Done |
| Startup admin + sample cars seeding | Done |
| H2-based test suite (33 tests) | Done |
| GitHub Actions CI (backend + frontend) | Done |
| Jenkins pipeline | Done |
| README, PROJECT_ARCHITECTURE, FEATURES docs | Done |

---

## 10. Known limitation

| Item | Status | Detail |
|---|---|---|
| OriginKit `hero-17` CLI generation | **Blocked** | No `ORIGINKIT_API_KEY` / login in this environment. The CLI exits with “You're not signed in to Originkit.” A handcrafted hero is delivered instead in `Landing.tsx`. Authenticate and re-run the CLI to replace it. |
