# Pet Grooming Appointment Booking

Full-stack booking management MVP for a pet service shop. Customers manage pets and appointments; staff and admins operate the booking workflow with server-side role checks.

> **Status:** Portfolio-ready MVP — Spring Boot 3 + PostgreSQL + React/TypeScript, with Flyway migrations, JWT RBAC, Testcontainers integration tests and Docker deployment files.

Core MVP journey:

1. Customer creates an account or logs in.
2. Customer adds a pet profile.
3. Customer chooses a grooming service and appointment time.
4. Customer submits the booking.
5. Shop staff/admin review, assign, update, or cancel appointments as needed.

## Stack

- Frontend: React, TypeScript, Vite, React Router, Axios, TanStack Query, React Hook Form, Zod, TailwindCSS
- Backend: Java 21, Spring Boot 3, Spring Web, Spring Data JPA, Spring Security, PostgreSQL, Lombok, Validation, Flyway
- Database: PostgreSQL via Docker Compose, Flyway migrations

## Project Structure

```text
pet-service-booking/
  backend/
    src/main/java/com/example/petservice/
      config/
      auth/
      user/
      pet/
      servicecatalog/
      booking/
      common/
    src/main/resources/db/migration/
    src/main/resources/application.yml
    pom.xml
  frontend/
    src/
      app/
      routes/
      features/
      shared/
    package.json
  docs/
    diagrams/
      booking-erd.puml
  docker-compose.yml
  README.md
```

## Setup

### 1. Start PostgreSQL

```bash
cp .env.example .env
docker compose up -d postgres
```

PostgreSQL is exposed on `localhost:5433`.

### 2. Run Backend

```bash
cd backend
mvn spring-boot:run
```

The API runs at `http://localhost:8080`.

### 3. Run Frontend

```bash
cd frontend
cp .env.example .env
npm install
npm run dev
```

The app runs at `http://localhost:5173` (or `http://localhost:8081` when using the Docker setup below).

### 4. Full Docker Compose

```bash
cp .env.example .env
docker compose up --build
```

The `frontend` service is served by Nginx at `http://localhost:8081`; `/api` and `/uploads` are proxied to Spring Boot. PostgreSQL is not exposed publicly in this setup.

### 5. Run Checks

```bash
cd backend && mvn test
cd frontend && npm run build
```

`mvn test` runs unit tests and PostgreSQL Testcontainers integration tests. Docker must be running for integration tests.

## Sample Accounts

All sample accounts use password `Password123!`.

| Role | Email |
| --- | --- |
| CUSTOMER | `customer@example.com` |
| STAFF | `staff@example.com` |
| ADMIN | `admin@example.com` |

Additional sample staff and customer accounts are seeded by Flyway migrations. They also use `Password123!`.

## API Overview

Core customer booking APIs:

Auth:

- `POST /api/auth/register`
- `POST /api/auth/login`
- `GET /api/auth/me`

Pets:

- `POST /api/pets`
- `GET /api/pets`
- `PUT /api/pets/{id}`
- `DELETE /api/pets/{id}`

Services:

- `GET /api/services`

Bookings:

- `POST /api/bookings`
- `GET /api/bookings`
- `GET /api/bookings/{id}`
- `DELETE /api/bookings/{id}`

Shop operations APIs:

- `PATCH /api/bookings/{id}/assign`
- `PATCH /api/bookings/{id}/status`
- `GET /api/staff`

Extended admin APIs:

- `GET /api/admin/users?role=CUSTOMER`
- `GET /api/admin/users?role=STAFF`
- `POST /api/admin/users`
- `PUT /api/admin/users/{id}`
- `DELETE /api/admin/users/{id}`
- `GET /api/admin/users/deleted`
- `PATCH /api/admin/users/{id}/restore`

Optional pet media API:

- `POST /api/pets/{id}/photo`

## Authorization Rules

- `CUSTOMER` users can manage their own pets, create grooming appointments for their own pets, view their own appointments, and cancel their own active appointments.
- `STAFF` users can view bookings assigned to them and mark assigned bookings as `COMPLETED` or `CANCELLED`.
- `ADMIN` users can view all bookings, assign staff, and manage customer/staff accounts.
- `ADMIN` users can list deleted customer/staff accounts and restore them.
- `ADMIN` accounts cannot be created through public registration and cannot be deleted through normal admin user CRUD.
- Role restrictions are enforced server-side. Frontend route guards only improve UX.

## Booking Lifecycle

The MVP booking lifecycle is intentionally simple:

1. A customer creates a `PENDING` grooming appointment.
2. Shop staff/admin review the request.
3. Admin may assign a staff member, moving the appointment to `ASSIGNED`.
4. Staff/admin complete or cancel the appointment.
5. Customers may cancel their own active appointments.

The system does not automatically calculate staff availability or perform automated assignment.

## Delete Behavior

The system uses soft delete for important business records.

- `deleted_at IS NULL` means active.
- `deleted_at IS NOT NULL` means soft deleted.
- Normal list/get APIs exclude soft-deleted rows.
- Accessing a soft-deleted record by ID returns `404`.
- Soft-deleted users cannot login.
- Restored users can login again with their existing password.

Rules:

- Users are always soft-deleted in normal API flows.
- Staff cannot be deleted while they have active `PENDING` or `ASSIGNED` bookings.
- Bookings are always soft-deleted.
- Pets with booking history are soft-deleted.
- Pets without booking history are hard-deleted.
- Pet photo files are physically deleted when a pet is deleted or a photo is replaced. File cleanup is best-effort and does not rollback database changes.

## Postman

Import `postman_collection.json` to test the API.

Recommended flow:

1. Run `Auth > Login - Admin`, `Login - Customer`, or `Login - Staff` to set the collection bearer token.
2. Use the `Pets`, `Bookings`, `Staff`, and `Admin Users` folders.
3. For pet photo upload, choose a local image file in the `file` form-data field.

## Diagrams

PlantUML diagram sources live in `docs/diagrams`.

- Appointment database ERD: `docs/diagrams/booking-erd.puml`
- Customer booking flow: `docs/diagrams/booking-service/`
- Diagram usage notes: `docs/diagrams/README.md`

## Test & Verification

- Backend: `mvn test` — 16 unit tests + 5 PostgreSQL Testcontainers integration tests (`*IT`) pass.
- Frontend: `npm run build` — TypeScript + Vite production build pass.
- Database schema: 7 Flyway migrations (`V1` → `V7`), validated by Hibernate `ddl-auto: validate`.
- Booking protection: partial unique indexes prevent duplicate pet/service/staff slots; service concurrency test runs two creates in parallel.
- CI: `.github/workflows/ci.yml` runs backend tests and frontend build on push/PR.

## Screenshots

| Login | Customer bookings |
| --- | --- |
| ![Login](docs/screenshots/login.png) | ![Bookings](docs/screenshots/bookings.png) |

| Customer pets | Admin booking operations |
| --- | --- |
| ![Pets](docs/screenshots/pets.png) | ![Admin bookings](docs/screenshots/admin-bookings.png) |

## Implemented

- JWT authentication with Spring Security
- Layered backend packages with controllers, services, repositories, DTOs, mappers, and entities
- Flyway migrations for schema and sample data
- Soft delete for users, pets, and bookings
- Customer pet CRUD
- Customer grooming appointment booking
- Shop appointment assignment and status updates
- Optional pet photo upload
- Admin customer and staff CRUD
- Global exception handling with clean JSON errors
- React route protection and role guards
- Axios auth interceptor
- TanStack Query data fetching
- React Hook Form and Zod validation
- Dashboard-style pages for customer booking and shop operations

## Intentionally Excluded

- Payments
- Chat
- Notifications
- Maps or routing
- WebSockets
- Redis, Kafka, Kubernetes, or microservices
- Full staff scheduling and availability logic
- Automated staff assignment
- Multi-branch shop support
- Loyalty, membership, reviews, or ratings
- Production secret management beyond environment variable hooks

## Useful Environment Variables

Copy `.env.example` to `.env` for Compose. Backend (direct runs):

- `DB_URL`, `DB_USERNAME`, `DB_PASSWORD`
- `JWT_SECRET`, `JWT_EXPIRATION_MINUTES`
- `CORS_ALLOWED_ORIGINS`, `PET_PHOTOS_DIR`

Frontend:
- `VITE_API_URL`, defaults to `http://localhost:8080/api`
