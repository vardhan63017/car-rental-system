# Rentaly - Car Rental Management System

A simple, professional full-stack car rental application built with **Spring Boot + Thymeleaf + MySQL**.
It has two kinds of users (**ADMIN** and **CUSTOMER**), each with their own dashboard, and it is
designed to be easy for a beginner to understand and explain in a technical review.

> This project was simplified from an older React + JWT + PostgreSQL version. The new version
> renders HTML pages directly with Thymeleaf and uses session-based login with Spring Security.

---

## 1. Project overview

Rentaly lets customers browse available cars and request rentals, while administrators manage the
fleet, approve/reject/completion of bookings, and view registered customers.

There is no separate frontend server. Spring Boot renders the pages itself.

```
Browser  <->  Spring Boot (Thymeleaf + Spring Security)  <->  MySQL 8
```

---

## 2. Main features

### Customer
- Register and log in (session based)
- Browse available cars with search + filters (name/brand, fuel, price)
- View full car details
- Request a booking (pickup date, return date, live price preview)
- See only their own bookings
- Cancel pending or upcoming confirmed bookings

### Admin
- Dashboard with live statistics (cars, customers, bookings by status)
- Add / edit / delete cars
- Cannot delete a car that has active bookings
- View all bookings
- Confirm, reject or complete bookings (valid status transitions only)
- View all registered customers (passwords never exposed)

### Security
- BCrypt password hashing
- Role-based access (`ROLE_ADMIN`, `ROLE_USER`)
- CSRF protection enabled
- Customers cannot access other customers' bookings
- Friendly error pages (no stack traces shown to users)

---

## 3. Technology stack

| Layer | Technology |
|---|---|
| Language | Java 17 |
| Backend | Spring Boot 3.5 |
| Build tool | Maven (wrapper included) |
| View layer | Thymeleaf |
| UI | HTML, CSS, Bootstrap 5 |
| Database | MySQL 8 |
| ORM | Spring Data JPA / Hibernate |
| Authentication | Spring Security (session + form login) |
| Password hashing | BCrypt |
| Containerization | Docker + Docker Compose |
| Tests | JUnit 5, Mockito, MockMvc, H2 (in-memory) |

---

## 4. Project architecture

```
Browser
   |  HTTP request (e.g. GET /cars)
   v
Spring Security filter chain  ---> checks login + role
   |
   v
Controller (CarController)     ---> receives request, calls service
   |
   v
Service (CarService)           ---> business logic / validation
   |
   v
Repository (CarRepository)     ---> Spring Data JPA
   |
   v
Hibernate                      ---> SQL
   |
   v
MySQL database
```

The `service` layer holds the business rules. Controllers stay thin.

---

## 5. Folder structure

```
rentaly/
├── readme.md                     # this file
├── PROJECT_ARCHITECTURE.md       # beginner-friendly deep dive
└── rental-app/
    ├── pom.xml
    ├── mvnw / mvnw.cmd           # Maven wrapper (no Maven install required)
    ├── Dockerfile
    ├── docker-compose.yml
    ├── Jenkinsfile               # Jenkins CI pipeline
    ├── .github/workflows/ci.yml  # GitHub Actions CI
    ├── .env.example
    └── src/
        ├── main/
        │   ├── java/com/rentaly/
        │   │   ├── RentalyApplication.java
        │   │   ├── config/       # SecurityConfig, DataInitializer, success handler
        │   │   ├── controller/   # Home, Auth, Admin, Car, Booking
        │   │   ├── dto/          # RegistrationDto, BookingDto, CarDto
        │   │   ├── entity/       # User, Car, Booking, Role, BookingStatus
        │   │   ├── exception/    # BusinessException, ResourceNotFound, global handler
        │   │   ├── repository/   # UserRepository, CarRepository, BookingRepository
        │   │   └── service/      # UserService, CarService, BookingService, CustomUserDetailsService
        │   └── resources/
        │       ├── application.properties
        │       ├── static/css/style.css
        │       ├── static/js/script.js
        │       └── templates/
        │           ├── index.html
        │           ├── login.html
        │           ├── register.html
        │           ├── error.html
        │           ├── fragments/common.html
        │           ├── admin/  (dashboard, cars, add-car, edit-car, bookings, customers)
        │           └── user/   (dashboard, cars, car-details, my-bookings, profile)
        └── test/
            ├── java/com/rentaly/...   # unit + security tests
            └── resources/application.properties   # H2 config for tests
```

---

## 6. Database design

Three main tables. Hibernate creates them automatically (`spring.jpa.hibernate.ddl-auto=update`).

### `users`
| Column | Notes |
|---|---|
| id | primary key |
| full_name | customer/admin name |
| email | unique login name |
| password | BCrypt hash |
| phone | contact number |
| role | ADMIN or USER |
| created_at | timestamp |

### `cars`
| Column | Notes |
|---|---|
| id | primary key |
| car_name, brand, model | description |
| registration_number | unique |
| description | free text |
| price_per_day | decimal |
| image_url | external image link |
| seating_capacity | number |
| fuel_type, transmission | text |
| availability_status | true/false |
| created_at | timestamp |

### `bookings`
| Column | Notes |
|---|---|
| id | primary key |
| user_id | FK -> users.id |
| car_id | FK -> cars.id |
| pickup_date, return_date | dates |
| total_days | return - pickup |
| total_price | total_days * price_per_day |
| booking_status | PENDING / CONFIRMED / REJECTED / CANCELLED / COMPLETED |
| created_at | timestamp |

Relationships:
- One user -> many bookings
- One car -> many bookings
- Each booking belongs to exactly one user and one car

> `ddl-auto=update` is convenient for learning. In production you would use controlled
> migrations (e.g. Flyway) instead.

---

## 7. Roles and permissions

| Action | CUSTOMER | ADMIN |
|---|---|---|
| Browse cars | yes | yes |
| Create booking | yes | no |
| View own bookings | yes | no |
| Confirm / reject / complete bookings | no | yes |
| Manage cars | no | yes |
| View all customers | no | yes |

URL rules:
- `/admin/**` -> `ROLE_ADMIN`
- `/user/**`, `/bookings/**` -> `ROLE_USER`
- `/`, `/login`, `/register`, `/cars/**` -> public

---

## 8. Login and logout flow

1. Customer opens `/register`, fills the form.
2. Password is hashed with BCrypt and saved with role `USER`.
3. Customer logs in at `/login` with email + password.
4. Spring Security checks the password and creates a session.
5. `RoleBasedAuthSuccessHandler` redirects:
   - ADMIN -> `/admin/dashboard`
   - USER  -> `/user/dashboard`
6. Logout is a POST to `/logout`, which invalidates the session and redirects to `/login?logout=true`.

```mermaid
sequenceDiagram
    participant U as User
    participant B as Browser
    participant S as Spring Security
    participant DB as MySQL

    U->>B: Enter email + password
    B->>S: POST /login (with CSRF token)
    S->>DB: Load user by email
    DB-->>S: User + BCrypt hash
    S->>S: Compare password
    alt valid
        S-->>B: 302 redirect
        B->>B: /admin/dashboard or /user/dashboard
    else invalid
        S-->>B: 302 /login?error=true
    end
```

---

## 9. Booking workflow

```
Customer creates booking        -> PENDING
Admin confirms                  -> CONFIRMED
Admin rejects                   -> REJECTED
Customer cancels eligible one   -> CANCELLED
Admin completes finished rental -> COMPLETED
```

Rules enforced in `BookingService`:
- Pickup date cannot be in the past
- Return date must be after pickup date
- Total days = return - pickup
- Total price = total days * price per day
- A car cannot be double-booked for overlapping dates (PENDING and CONFIRMED block the dates)
- Only PENDING/CONFIRMED bookings can be cancelled, and only before the rental starts
- Only PENDING can be confirmed/rejected
- Only CONFIRMED can be completed, and only after the return date

---

## 10. Docker architecture

Two services only:

```
+--------------------+         +--------------------+
|  backend-app       |  --->   |  db (MySQL 8)      |
|  Spring Boot :8080 |         |  internal :3306    |
+--------------------+         +--------------------+
        |                               |
   host 8080                        host 3307
```

- The backend connects to `jdbc:mysql://db:3306/rentaly_db` (service name `db`).
- MySQL data is stored in the named volume `mysql_data` (persists across restarts).
- A healthcheck makes the backend wait until MySQL is ready.
- **Host port 3307** is used for MySQL to avoid clashing with a locally installed MySQL on 3306.
  Inside Docker the port is still 3306.

---

## 11. Installation for Windows

Prerequisites:
- Java 17+ (JDK)
- Docker Desktop (for the database / full stack)
- No Maven install needed (wrapper included)

> The included Maven wrapper was patched so it also works when your Windows user folder contains
> spaces (e.g. `C:\Users\John Doe`).

---

## 12. Running with Maven (local development)

You still need a MySQL database. The easiest option is to start only the database container:

```powershell
cd rental-app
docker compose up -d db
```

If the Docker backend is already running, stop it first so port 8080 is free:

```powershell
docker compose stop backend-app
```

The Docker database is exposed on host port **3307**, but the application defaults to
`localhost:3306`. So when running Maven locally, point the app at the Docker database:

```powershell
$env:DB_URL="jdbc:mysql://localhost:3307/rentaly_db?useSSL=false&allowPublicKeyRetrieval=true&serverTimezone=UTC"
$env:DB_USERNAME="rentaly"
$env:DB_PASSWORD="rentaly123"
.\mvnw.cmd spring-boot:run
```

> If you prefer your own MySQL on port 3306, create the database/user below and just run
> `.\mvnw.cmd spring-boot:run` (the defaults already point to 3306):
> - database: `rentaly_db`
> - user: `rentaly`
> - password: `rentaly123`

Open http://localhost:8080

To run the tests (uses in-memory H2, no MySQL required):

```powershell
.\mvnw.cmd test
```

---

## 13. Running with Docker Compose (recommended)

```powershell
cd rental-app
docker compose up -d --build
```

This builds the backend image, starts MySQL, waits for it to be healthy, then starts the app.

Useful commands:

```powershell
docker compose ps
docker compose logs -f backend-app
docker compose logs -f db
docker compose down            # stop, keeps data
```

Open http://localhost:8080

---

## 14. Default development admin credentials

Created automatically on first startup by `DataInitializer` **only if the admin does not exist**:

```
Email:    admin@rentaly.com
Password: Admin@123
```

Change them with environment variables (see `.env.example`):

```
RENTALY_ADMIN_EMAIL=you@example.com
RENTALY_ADMIN_PASSWORD=YourStrongPassword
```

The password is stored as a BCrypt hash. An existing admin password is never overwritten on restart.
The initializer can be disabled with `RENTALY_INIT_ENABLED=false`.

A few sample cars are added only when the `cars` table is empty. No sample customers are created.

---

## 15. Application URLs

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

## 16. Common errors and solutions

| Problem | Solution |
|---|---|
| `Port 8080 already in use` | Stop whatever uses 8080, or run with `SERVER_PORT=8081`. |
| `Port 3306 already in use` | A local MySQL is running. Our compose already maps MySQL to host **3307**, so it is fine. |
| Backend starts before DB is ready | The compose healthcheck handles this; if running manually, start MySQL first. |
| `mvnw.cmd` says a command is not recognized | Already fixed. If you re-copy the wrapper, re-apply the quote fix on the `"%__MVNW_CMD__%"` line. |
| Tests fail about MySQL | Tests use H2. Make sure `src/test/resources/application.properties` exists. |
| Database looks wrong after experiments | `docker compose down -v` deletes the MySQL volume and all data. Use it only when you want a clean DB. |
| Admin account missing | Check `rentaly.init.enabled` is `true` and the app logs. |
| Images not loading | Car images are external URLs; an internet connection may be required. |

---

## 17. Tests

Run:

```powershell
cd rental-app
.\mvnw.cmd test
```

Covered:
1. Customer registration + BCrypt hashing
2. Duplicate email rejection
3. Login authentication (correct + wrong password)
4. Role-based access (ADMIN vs USER)
5. Car creation
6. Booking price calculation
7. Invalid booking dates
8. Overlapping booking prevention
9. Booking ownership (can't cancel someone else's booking)
10. Booking cancellation rules
11. Admin booking approval / completion rules
12. Car deletion blocked while active bookings exist

---

## 18. Notes about the transition from the old version

Removed: React/TypeScript/Vite/Tailwind, JWT + refresh tokens, PostgreSQL, Flyway, MapStruct,
Redis, Prometheus, Grafana, Node Exporter, Swagger/OpenAPI, payment gateway stubs, file-upload
infrastructure.

Added: Thymeleaf UI, session-based Spring Security, MySQL, JPA entities/repositories/services,
Docker MySQL healthcheck, startup admin/car seeding, and a beginner-friendly test suite.

---

## 19. Jenkins CI (optional)

`rental-app/Jenkinsfile` is a declarative Jenkins pipeline. Jenkins does **not** replace Maven,
Docker or Spring Boot — it automates running them. The pipeline stages are:

| Stage | Command | Purpose |
|---|---|---|
| Environment | `java -version`, `./mvnw -v` | confirm Java 17 + Maven wrapper work |
| Build | `./mvnw -B clean compile` | compile the app |
| Test | `./mvnw -B test` | run the 25 tests (H2, no MySQL needed) |
| Package | `./mvnw -B -DskipTests package` + archive | build `target/*.jar` and keep it as an artifact |
| Docker Image | `docker build -t rentaly:<build> -t rentaly:latest .` | container image (skippable) |

### Set it up
1. Install Jenkins, or run it in Docker:
   ```powershell
   docker run -d --name jenkins -p 8090:8080 -p 50000:50000 -v jenkins_home:/var/jenkins_home jenkins/jenkins:lts
   ```
2. Install the **Pipeline** and **JUnit** plugins (usually preinstalled).
3. Ensure the agent has **Java 17** and, for the Docker stage, **Docker**.
4. Create a **Pipeline** job -> **Pipeline script from SCM** -> this Git repository.
5. Set **Script Path** to `rental-app/Jenkinsfile`.
6. Build. Uncheck the `BUILD_DOCKER` parameter if the agent has no Docker.

Notes:
- The pipeline uses `sh`, so it targets a **Linux** agent (or Jenkins running in a Linux container).
- Tests use H2, so Jenkins needs no database container.
- GitHub Actions (`.github/workflows/ci.yml`) remains the default CI; Jenkins is the self-hosted alternative.
