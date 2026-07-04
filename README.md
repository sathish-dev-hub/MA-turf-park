# MA Turf Park

Production monorepo for the **MA Turf Park** turf-booking platform (public site + admin console + REST API).

## Repository Structure

```
ma-turf-park
├── frontend        # React + Vite single-page application
├── backend         # Spring Boot 3 REST API (Java 17, package in.maturfpark)
├── docs            # Architecture & design documentation
├── docker          # Dockerfiles + docker-compose orchestration
└── README.md
```

### Backend layout (`backend/src/main/java/in/maturfpark`)

```
MaTurfParkApplication.java
config/        # SecurityConfig, JwtProperties, AdminSeeder
controller/
  ├── publicapi/   # TurfController, BookingController, ConfigController, ContactController
  ├── admin/       # AdminAuth/Booking/Contact/Dashboard/Notification/SlotBlock/Turf controllers
  └── SpaForwardingController.java
domain/
  ├── entity/      # Turf, Booking, SlotReservation, SlotBlock, AdminUser, ... (13 entities)
  ├── enums/       # BookingStatus, ReservationSourceType, PaymentStatus, ... 
  └── repository/  # Spring Data JPA interfaces
dto/
  ├── request/     # CreateBookingRequest, AdminLoginRequest, ...
  ├── response/    # BookingResponse, TurfResponse, PagedResponse, ...
  └── mapper/      # BookingMapper, TurfMapper
service/       # BookingService, AvailabilityService, PricingService, DashboardService, ...
security/      # JwtTokenProvider, JwtAuthFilter, AdminPrincipal, SecurityUtil
exception/     # ApiException, ErrorCode, GlobalExceptionHandler
util/          # BookingCodeGenerator, DateTimeUtil, SlotTimeUtil
```

> Note: entities, enums, and repositories live under `domain/` (not flat `entity/`/`repository/`).

Resources: `src/main/resources/db/migration` (Flyway `V1__create_turfs.sql` … `V14__seed_reference_data.sql`), `application.yml` (base, `spring.profiles.active` defaults to `dev`), `application-dev.yml`, `application-prod.yml`.

> The backend build is verified: `mvn clean package -Dfrontend.skip=true` → **BUILD SUCCESS** (98 sources, `target/maturf.jar`). A full `mvn clean package` will download a local Node into `frontend/` via the frontend-maven-plugin and bundle the SPA into the JAR.

### Frontend layout (`frontend/src`)

```
components  pages  services  context  hooks  lib  data  utils  constants  assets
```

## Tech Stack

| Layer     | Technology                                              |
|-----------|---------------------------------------------------------|
| Frontend  | React 18, Vite 5, React Router 6, Tailwind CSS, lucide  |
| Backend   | Java 17, Spring Boot 3.3, Spring Data JPA, Spring Security, JWT (jjwt), Flyway |
| Database  | PostgreSQL                                              |
| Infra     | Docker, Docker Compose, Nginx                           |

## Prerequisites

- Node.js >= 18 and Java 17 (JDK) + Maven 3.9+ for local dev
- PostgreSQL 15+ (or run via Docker)
- Docker & Docker Compose (optional, containerized run)

## Getting Started (local)

### Backend

```bash
cd backend
mvn spring-boot:run "-Dspring-boot.run.profiles=dev"
```

API base path: `http://localhost:8080/api/v1` (e.g. `GET /api/v1/turfs`, admin auth at `POST /api/v1/admin/auth`).

### Frontend

```bash
cd frontend
npm install
npm run dev
```

App runs at `http://localhost:5173`. Set `VITE_API_BASE_URL` in `frontend/.env` (see `.env.example`).

## Integrated build (single JAR)

The backend `pom.xml` builds the frontend (`frontend/`) and copies `dist/` into the Spring Boot static resources, producing one deployable JAR that serves both API and SPA:

```bash
cd backend
mvn clean package                 # builds frontend + backend
# skip the frontend step and reuse an existing dist/:
mvn clean package -Dfrontend.skip=true
```

## Docker (full stack)

```bash
cd docker
docker compose up --build
```

- Frontend (Nginx) → `http://localhost:8081`
- Backend API → `http://localhost:8080/api/v1`
- PostgreSQL → `localhost:5432`

## Configuration

Key environment variables (see `docker/docker-compose.yml` and `application-*.yml`):

| Variable              | Description                              |
|-----------------------|------------------------------------------|
| `SPRING_PROFILES_ACTIVE` | `dev` (default) or `prod`             |
| `DB_URL` / `DB_USERNAME` / `DB_PASSWORD` | PostgreSQL connection     |
| `CORS_ORIGINS`        | Allowed frontend origin(s)               |
| `JWT_SECRET`          | Base64 256-bit JWT signing key (**override in prod**) |

## Documentation

See [`docs/architecture/BACKEND_ARCHITECTURE.md`](./docs/architecture/BACKEND_ARCHITECTURE.md).

## License

Proprietary — MA Turf Park.
