# MA Turf Park — Backend (Phase 1)

Production backend for MA Turf Park: turf catalog, availability, bookings, admin dashboard,
manual slot blocking, booking approve/reject, and WhatsApp notification logging.

## Tech Stack

- Java 17
- Spring Boot 3 (Web, Data JPA, Validation, Security)
- PostgreSQL + Flyway
- Lombok
- Maven
- JWT auth (jjwt)

## Prerequisites

- JDK 17
- Maven 3.9+
- PostgreSQL 15+

## Database Setup

```sql
CREATE DATABASE maturfpark;
CREATE USER maturfpark WITH PASSWORD 'maturfpark';
GRANT ALL PRIVILEGES ON DATABASE maturfpark TO maturfpark;
```

Flyway runs all migrations (`V1`–`V14`) automatically on startup and seeds arena settings,
3 turfs, global pricing (₹800 weekday / ₹1000 weekend), and facilities.

## Configuration

Configuration lives in `src/main/resources/application.yml` and is overridable via env vars:

| Variable | Default | Purpose |
|----------|---------|---------|
| `DB_URL` | `jdbc:postgresql://localhost:5432/maturfpark` | JDBC URL |
| `DB_USERNAME` | `maturfpark` | DB user |
| `DB_PASSWORD` | `maturfpark` | DB password |
| `SERVER_PORT` | `8080` | HTTP port |
| `CORS_ORIGINS` | `http://localhost:5173` | Allowed frontend origin(s), comma-separated |
| `JWT_SECRET` | (dev default) | Base64-encoded 256-bit+ signing key — **set in prod** |
| `JWT_EXPIRATION_SECONDS` | `28800` | Token lifetime (8h) |
| `app.admin.default-username` | `admin` | Seeded admin username |
| `app.admin.default-password` | `admin123` | Seeded admin password — **change in prod** |

A default `SUPER_ADMIN` (`admin` / `admin123`) is created on first startup if none exists.

## Run

```bash
# from the backend/ directory
mvn spring-boot:run

# or build a jar
mvn clean package
java -jar target/maturf.jar
```

App starts on `http://localhost:8080`.

## Unified Project (frontend + backend, single Maven build)

This `backend/` module is the **single Maven project** ("MAturf"). A normal Maven build also
builds the React/Vite frontend (in the repo root) and bundles it into the jar, so
`java -jar target/maturf.jar` serves **both** the API and the website on one port.

What the build does (via `frontend-maven-plugin` + `maven-resources-plugin`):

1. Installs a local Node (into `../node/`, git-ignored) — first run only.
2. Runs `npm install` and `npm run build` in the repo root.
3. Copies the built `../dist/` into `target/classes/static/`.
4. The React app calls the API at the relative path `/api/v1` (same origin).

Spring forwards client-side routes (`/`, `/booking`, `/gallery`, `/contact`, `/admin`, `/turf/**`)
to `index.html` via `SpaForwardingController`.

```bash
# from backend/ — full build (frontend + backend) into one jar
mvn clean package
java -jar target/maturf.jar     # open http://localhost:8080

# backend-only build, re-using an already-built ../dist (skips node/npm)
mvn clean package -Dfrontend.skip=true
```

### Import into Eclipse

1. **Install Lombok** (one-time): run `java -jar <path-to>/lombok-*.jar` from the Maven repo
   (`~/.m2/repository/org/projectlombok/lombok/.../lombok-*.jar`), point it at your Eclipse
   install, click *Install / Update*, then restart Eclipse.
2. *File → Import → Maven → Existing Maven Projects*.
3. Select the **`backend`** folder (the one containing `pom.xml`). Eclipse imports it as project **MAturf**.
4. Right-click project → *Maven → Update Project* (Alt+F5).
5. Run: right-click `MaTurfParkApplication` → *Run As → Java Application* (dev, API only), or
   *Run As → Maven build…* with goal `clean package` for the full unified jar.

### Split dev mode (optional, faster frontend reloads)

Run backend and Vite separately during development:

```bash
# terminal 1 — backend
cd backend && mvn spring-boot:run          # http://localhost:8080

# terminal 2 — frontend (repo root)
npm run dev                                # http://localhost:5173
```

For split mode the frontend uses `.env` (`VITE_API_BASE_URL=http://localhost:8080/api/v1`) and the
backend already allows the `http://localhost:5173` CORS origin.

## API Overview

Base path: `/api/v1`. Errors follow RFC 7807 (Problem Details).

### Public

| Method | Path | Description |
|--------|------|-------------|
| GET | `/turfs` | List active turfs |
| GET | `/turfs/{slug}` | Turf detail |
| GET | `/turfs/{slug}/availability?date=YYYY-MM-DD` | Booked slots + available starts (1–4h) |
| GET | `/config/slots` | Slot definitions + arena settings |
| GET | `/facilities` | Facilities list |
| POST | `/bookings` | Create booking → returns `whatsappUrl` |
| GET | `/bookings/{bookingCode}` | Lookup by code |
| POST | `/contact` | Submit contact inquiry |

### Admin (JWT — `Authorization: Bearer <token>`)

| Method | Path | Description |
|--------|------|-------------|
| POST | `/admin/auth/login` | Login → JWT |
| GET | `/admin/dashboard/stats` | Today + weekly revenue stats |
| GET | `/admin/bookings` | Paginated search (`turfId`,`status`,`q`,`dateFrom`,`dateTo`,`page`,`size`) |
| GET | `/admin/bookings/{id}` | Booking detail + status history |
| PATCH | `/admin/bookings/{id}/status` | Update status |
| POST | `/admin/bookings/{id}/approve` | Approve (→ CONFIRMED) |
| POST | `/admin/bookings/{id}/reject` | Reject (→ CANCELLED) |
| DELETE | `/admin/bookings/{id}` | Delete booking |
| GET/POST/DELETE | `/admin/slot-blocks` | Manual slot blocking |
| GET | `/admin/turfs` | All turfs (incl. inactive) |
| GET | `/admin/notifications` | Notification log |
| GET | `/admin/contact-inquiries` | Contact submissions |

### Example: create a booking

```bash
curl -X POST http://localhost:8080/api/v1/bookings \
  -H "Content-Type: application/json" \
  -d '{"turfId":"football-5s","date":"2026-07-02","startSlotIndex":13,"hours":2,"name":"Arun Kumar","mobile":"9514939993"}'
```

### Example: admin login

```bash
curl -X POST http://localhost:8080/api/v1/admin/auth/login \
  -H "Content-Type: application/json" \
  -d '{"username":"admin","password":"admin123"}'
```

## Domain Notes

- **Slot indices**: `0` = 06:00 AM … `15` = 09:00 PM start (arena open 6 AM–10 PM). Max 4 hours.
- **`slot_reservations`** is the single source of truth for occupancy (bookings + manual blocks),
  guarded by a partial unique index → conflicting inserts return `409 SLOT_UNAVAILABLE`.
- **Pricing** is snapshotted onto each booking at creation time.
- **Revenue** counts `PENDING` + `CONFIRMED` (cancelled excluded), matching the demo.
- Phase-2 features (payments, memberships, tournaments, reports) are intentionally not implemented;
  the schema already reserves extension points.

## Project Structure

```
src/main/java/in/maturfpark/
├── config/         # security, CORS, JWT props, admin seeder
├── controller/     # publicapi + admin REST controllers
├── domain/         # entity, enums, repository
├── dto/            # request, response, mapper
├── exception/      # ErrorCode, ApiException, global handler
├── security/       # JWT provider, filter, principal
├── service/        # business logic
└── util/           # slot/date/booking-code helpers
src/main/resources/
├── application.yml
└── db/migration/   # Flyway V1–V14
```
