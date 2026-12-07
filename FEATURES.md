# Rentaly — Feature Checklist

A complete, verified inventory of what the **current** application does. Every item below is
implemented and wired to the backend (no fake or hardcoded data in the UI, except the clearly
labelled demo payment mock and demo sample reviews).

> The active code lives in **`rental-app/`** (React SPA + Spring Boot REST). The root-level `src/`
> is the older Thymeleaf version and is not covered here.

Legend: **Done** = implemented and working.

---

## 1. Public / guest

| Feature | Status | Where |
|---|---|---|
| Landing page with hero, search, stats, featured cars, how-it-works, about, CTA | Done | `pages/Landing.tsx` |
| Hero search navigates to filtered car list | Done | `Landing.tsx` |
| Browse all cars | Done | `pages/BrowseCars.tsx` |
| Search by keyword (name/brand/model/category) | Done | `GET /api/cars?keyword=` |
| Filter by fuel type | Done | `GET /api/cars?fuelType=` |
| Filter by max hourly price | Done | `GET /api/cars?maxPrice=` |
| Reset filters | Done | `BrowseCars.tsx` |
| Car details page | Done | `pages/CarDetails.tsx` |
| Multi-image gallery with view types + attribution | Done | `components/VehicleGallery.tsx`, `GET /api/cars/{id}/images` |
| Colour-coded availability calendar (green/amber/red/grey + legend) | Done | `components/BookingCalendar.tsx` |
| Upcoming occupied slots on car page (privacy-safe, times only) | Done | `GET /api/cars/{id}/booked-slots` |
| Recommended / similar cars | Done | `components/RecommendedCars.tsx`, `GET /api/cars/{id}/recommendations` |
| Live price estimate while choosing times | Done | `CarDetails.tsx` |
| Car reviews + rating summary + star distribution | Done | `components/CarReviewsSection.tsx`, `GET /api/cars/{id}/reviews` |
| Terms & Conditions page | Done | `pages/Legal.tsx` (`/terms`) |
| Privacy Policy page | Done | `pages/Legal.tsx` (`/privacy`) |
| Custom 404 page | Done | `pages/NotFound.tsx` |

---

## 2. Authentication

| Feature | Status | Notes |
|---|---|---|
| Register a customer | Done | `POST /api/auth/register` (JSON or multipart) |
| Optional driving-license upload at registration | Done | multipart form field `drivingLicense` |
| Client-side password/phone validation | Done | `pages/Register.tsx` |
| Server-side validation (`@Valid`) | Done | `RegistrationDto` |
| Password confirmation match | Done | `UserService.register` |
| Duplicate email rejection | Done | `UserService.register` |
| BCrypt password hashing | Done | `BCryptPasswordEncoder` |
| Session login (form-urlencoded) | Done | `POST /api/auth/login` |
| JSON success/failure responses | Done | `SecurityConfig` handlers |
| Logout | Done | `POST /api/auth/logout` |
| Current user endpoint | Done | `GET /api/auth/user` |
| Role-aware redirect after login | Done | `Login.tsx`, `/dashboard` |
| Passwords never exposed in JSON | Done | `@JsonIgnore` on `User.password` |

---

## 3. Customer

| Feature | Status | Notes |
|---|---|---|
| Customer dashboard with stats | Done | `pages/CustomerDashboard.tsx` |
| Upcoming rentals preview | Done | `CustomerDashboard.tsx` |
| Quick actions | Done | `CustomerDashboard.tsx` |
| My bookings list (with payment status) | Done | `pages/CustomerBookings.tsx` |
| Filter bookings by status | Done | All / Pending / Confirmed / Completed / Cancelled |
| Cancel eligible bookings | Done | `POST /api/bookings/{id}/cancel` |
| Booking ownership enforced | Done | `findByIdAndUserId` |
| My profile (read-only) with license verification state | Done | `pages/Profile.tsx` |
| Create booking with date + time | Done | `POST /api/payments/initiate` |
| Minimum 1 billable hour | Done | `BookingService` |
| Ceil-to-hour billing | Done | `BookingService` |
| Price snapshot stored per booking | Done | `pricePerHourSnapshot` |
| Retry payment for an unpaid booking | Done | `POST /api/payments/retry/{bookingId}` |
| Cancel a pending payment session | Done | `POST /api/payments/{id}/cancel` |

---

## 4. Payments (simulated)

| Feature | Status | Notes |
|---|---|---|
| Create booking + mock UPI QR session | Done | `POST /api/payments/initiate` |
| Mock QR payment modal | Done | `components/MockQrPaymentModal.tsx` |
| 5-minute session expiry | Done | `PaymentService`, scheduled sweep every 30s |
| Unique 12-digit UPI reference validation | Done | `PaymentService.submitPayment` |
| Duplicate reference rejected | Done | `existsByUpiReferenceId` |
| Duplicate submission rejected | Done | `PaymentService.submitPayment` |
| Server-side amount verification | Done | recomputed from `pricePerHour × billableHours` |
| Availability re-check before confirming | Done | pessimistic lock + overlap query |
| Payment success confirms the booking | Done | payment `SUCCESS` → booking `CONFIRMED` |
| Expiry/cancel releases the slot | Done | unpaid `PENDING` booking → `CANCELLED` |
| Explicit demo notice (no real money) | Done | `DEMO_NOTICE` in every response |
| Payment statuses | Done | PENDING / SUCCESS / FAILED / EXPIRED / CANCELLED |

---

## 5. Reviews & ratings

| Feature | Status | Notes |
|---|---|---|
| Rating summary (average, satisfaction %) | Done | `ReviewService.buildSummary` |
| 5→1 star distribution buckets | Done | `ReviewService` |
| Top pros / cons tags | Done | `topTags` |
| Verified-booking review eligibility | Done | `checkEligibility`, completed booking required |
| One review per booking | Done | unique `booking_id` |
| Submit a review | Done | `POST /api/cars/{carId}/reviews` |
| Mark review helpful | Done | `POST /api/reviews/{reviewId}/helpful` |
| Sorting (relevant/recent/highest/lowest) + star filter | Done | `GET /api/cars/{id}/reviews` |
| Car average rating + review count enrichment | Done | `CarService.enrichRatings` |
| Clearly labelled demo sample reviews | Done | `is_demo`, “Sample Profile … (Demo)” names |

---

## 6. Admin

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
| View a customer's bookings | Done | `GET /api/admin/customers/{id}/bookings` |
| Preview a driving license | Done | `GET /api/admin/customers/{id}/driving-license` |
| Verify a driving license | Done | `POST /api/admin/customers/{id}/verify-driving-license` |
| Revenue endpoint | Done | `GET /api/admin/revenue` |

---

## 7. Booking engine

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
| Payment submission re-validates lock, overlap and price | Done |

---

## 8. Chatbot (RentBot)

| Capability | Status | Example input |
|---|---|---|
| Floating button + chat window | Done | — |
| Typing animation for replies | Done | — |
| Quick suggestion chips | Done | — |
| Availability today/tomorrow | Done | “available cars tomorrow” |
| Availability for a time window | Done | “available 10 AM to 2 PM” |
| Price of a named car | Done | “price of swift” |
| Budget search | Done | “cars under ₹80/hour” |
| Transmission / fuel / seats filters | Done | “automatic cars”, “7 seats” |
| Fleet size | Done | “how many cars” |
| How to book | Done | “how do I book?” |
| My bookings (with payment status) | Done | “my bookings” (logged in) |
| Cancel help | Done | “cancel booking” |
| Greeting / help / fallback | Done | “hi” |

Backed by live DB queries in `ChatbotService`; no external AI key required.

---

## 9. Security & correctness

| Item | Status |
|---|---|
| Session authentication | Done |
| CSRF protection with cookie + header | Done |
| CORS for the Vite dev origin | Done |
| Role rules for `/api/admin/**`, `/api/bookings/**`, `/api/payments/**`, reviews | Done |
| 401 JSON for unauthenticated API calls | Done |
| 403 JSON for wrong-role API calls | Done |
| SPA fallback for client-side routes | Done |
| Password hashes excluded from JSON | Done |
| Booked-slots endpoint exposes no customer data | Done |
| Concurrent booking protection | Done |
| Customer ownership checks on bookings/payments | Done |

---

## 10. Frontend UX

| Item | Status |
|---|---|
| Responsive layout (mobile menu, collapsible sidebar) | Done |
| Loading skeletons | Done |
| Empty states with next actions | Done |
| Inline success/error messages | Done |
| Status badges with consistent colours | Done |
| Sticky booking panel on car details | Done |
| Vehicle gallery with thumbnails | Done |
| Mock QR payment modal | Done |
| Accessible labels and aria attributes on key controls | Done |

---

## 11. Delivery & ops

| Item | Status |
|---|---|
| Dockerfile: React build → Maven jar → JRE runtime | Done |
| docker-compose: MySQL + backend (healthcheck) | Done |
| MySQL on host port 3307 (no clash with local 3306) | Done |
| Timezone `Asia/Kolkata` (JVM + Jackson) | Done |
| Startup admin + 14 sample cars + galleries + demo reviews seeding | Done |
| Driving-license upload directory config | Done |
| H2-based test suite (52 tests, 9 classes) | Done |
| GitHub Actions CI (backend + frontend) | Done |
| Jenkins pipeline (frontend/build/test/package/docker) | Done |
| README, PROJECT_ARCHITECTURE, FEATURES docs | Done |

---

## 12. Known limitations

| Item | Status | Detail |
|---|---|---|
| Payments | Demo only | Mock UPI QR flow; no real gateway or money transfer. |
| Schema management | Dev-only | `ddl-auto=update`; production would use migrations (e.g. Flyway). |
| Reviews | Seeded demo data | Some reviews are labelled demo samples; real reviews require a completed booking. |
| Legacy code | Present | Root-level Thymeleaf version remains in the repo and is not the active app. |
