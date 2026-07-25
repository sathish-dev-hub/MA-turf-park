# 02 — Overall Architecture

> Verified against `backend/` (`in.maturfpark`) and `frontend/` source. This document analyses **which architecture styles actually apply** to MA Turf Park, explains **why** each was chosen for this specific project, and frames the reasoning **from an interview perspective**.

---

## 1. Architecture Styles — What Applies and Why

MA Turf Park is **not a single "style"**; it combines several complementary patterns. Each row was confirmed in code.

| Style | Applies? | Evidence in this project |
|-------|:--------:|--------------------------|
| **Layered (N-tier)** | ✅ Yes | Strict `Controller → Service → Repository → Entity/DB` separation. Controllers hold no business logic (e.g. `BookingController` just calls `bookingService.createBooking(...)`); all rules live in services (`service/BookingService.java`). |
| **MVC (Spring MVC)** | ✅ Yes (as REST) | `@RestController` + `@RequestMapping` map HTTP to handler methods; DTOs are the "model"; JSON is the view. There is **no server-side HTML view** (no Thymeleaf/JSP). |
| **REST API** | ✅ Yes | Versioned resource URLs under `/api/v1`, correct HTTP verbs (`GET/POST/PUT/PATCH/DELETE`), status codes (`@ResponseStatus(HttpStatus.CREATED)`), RFC 7807 `ProblemDetail` errors (`exception/GlobalExceptionHandler.java`). |
| **Client–Server** | ✅ Yes | Decoupled React SPA (`frontend/`) ↔ stateless JSON backend. The client keeps no server session; auth is a bearer JWT in `localStorage` (`frontend/src/lib/api.js`, `context/AuthContext.jsx`). |
| **Monolith** | ✅ Yes | One deployable Spring Boot artifact (`finalName=maturf`) containing all modules **and** the built SPA (`frontend-maven-plugin` builds `dist/`, `maven-resources-plugin` copies it into `/static`; `SpaForwardingController` forwards client routes to `index.html`). |
| **Microservices** | ❌ No | There is a single service, single database, single process. No service registry, API gateway, or inter-service calls exist. This is a deliberate, appropriate choice (see §3). |
| **Stateless security architecture** | ✅ Yes | `SessionCreationPolicy.STATELESS`, custom `JwtAuthFilter` (`OncePerRequestFilter`) added before `UsernamePasswordAuthenticationFilter` (`config/SecurityConfig.java`). |
| **Scheduled / batch** | ✅ Yes (light) | `@EnableScheduling` + a single cron job (`scheduler/EventLifecycleScheduler.java`). Not an event-driven or message-queue architecture. |

**Summary:** MA Turf Park is a **layered, REST-based, client–server monolith** built on Spring MVC with stateless JWT security and a lightweight scheduler.

---

## 2. Architecture Diagram

```mermaid
flowchart LR
    subgraph Client["Client Tier — Browser"]
        UI["React 18 SPA<br/>React Router · Context API<br/>Tailwind · recharts · lucide-react"]
        FETCH["lib/api.js<br/>native fetch wrapper<br/>Bearer JWT + RFC7807 parsing"]
        UI --> FETCH
    end

    subgraph Server["Application Tier — Spring Boot 3.3 (single JVM)"]
        direction TB
        CORS["CORS filter"]
        JWT["JwtAuthFilter<br/>(stateless, ADMIN vs USER token type)"]
        AUTHZ["authorizeHttpRequests<br/>/admin/** = ROLE_ADMIN<br/>/user/** = ROLE_USER<br/>GET /api/v1/** = public"]

        subgraph CTRL["@RestController layer"]
            C1["publicapi.*"]
            C2["user.*"]
            C3["admin.*"]
        end

        subgraph SVC["@Service layer (business + @Transactional)"]
            S1["BookingService / AvailabilityService<br/>SlotReservationCoordinator / PricingService"]
            S2["UserAuthService / AdminAuthService<br/>OtpService / NotificationService"]
            S3["EventService / GalleryService / MediaService<br/>DashboardService / ContactService / AuditService"]
        end

        subgraph REPO["Spring Data JPA repositories"]
            R1["BookingRepository, SlotReservationRepository,<br/>UserRepository, EventRepository, …"]
        end

        SCHED["EventLifecycleScheduler<br/>@Scheduled cron 00:05 IST"]
    end

    DB[("PostgreSQL 16<br/>Flyway V1..V25<br/>Hibernate ddl-auto=validate")]
    WA["WhatsApp Cloud API"]
    GOOG["Google Places API"]

    FETCH -->|"JSON /api/v1/**"| CORS --> JWT --> AUTHZ --> CTRL
    CTRL --> SVC
    SVC --> REPO
    REPO -->|"JDBC (HikariCP)"| DB
    SCHED --> SVC
    S2 -.-> WA
    S3 -.-> GOOG
```

### Request lifecycle (sequence)

```mermaid
sequenceDiagram
    participant B as Browser (React)
    participant F as JwtAuthFilter
    participant C as Controller
    participant S as Service (@Transactional)
    participant R as JPA Repository
    participant P as PostgreSQL

    B->>F: POST /api/v1/bookings (+Bearer JWT)
    F->>F: Parse & verify JWT, set SecurityContext
    F->>C: forward if authorized
    C->>C: @Valid CreateBookingRequest
    C->>S: bookingService.createBooking(req, WEB)
    S->>S: validate window + assertRangeAvailable
    S->>R: save Booking + SlotReservations
    R->>P: INSERT (optimistic @Version)
    S->>S: record history + audit + WhatsApp deep link
    S-->>C: BookingResponse
    C-->>B: 201 Created (JSON)
```

---

## 3. Why This Architecture for THIS Project

### 3.1 Why a monolith (not microservices)

- **Single bounded context, single team.** The whole domain (turfs, slots, bookings, users, events, gallery) revolves around one arena. Splitting it into services would add network hops, distributed transactions, and deployment complexity with **zero business benefit** at this scale.
- **Strong transactional consistency is central.** Preventing double-booking needs an ACID transaction spanning `bookings` + `slot_reservations` with an optimistic `@Version` lock (`domain/entity/Booking.java`, `service/BookingService.java`). This is trivial in one database, painful across microservices.
- **Simplest possible operations.** One artifact (`maturf.jar`) serves both API and SPA; a single `docker-compose` (db + backend + frontend) runs the whole system. Confirmed in `pom.xml` (frontend-maven-plugin + resources copy) and `docker/docker-compose.yml`.

### 3.2 Why layered

- Enforces **separation of concerns** and testability: services are unit-tested independently (`src/test/.../service/*Test.java`), repositories against **Testcontainers PostgreSQL** (`pom.xml` testcontainers deps), controllers with `@WebMvcTest`-style tests (`controller/**/*ControllerTest.java`).
- Keeps controllers thin and swappable — the same services could later back a different transport without rewriting business logic.

### 3.3 Why REST + stateless JWT

- The frontend is a **decoupled SPA**; REST + JSON is the natural contract. Statelessness (`SessionCreationPolicy.STATELESS`) means **no server-side session store**, enabling horizontal scaling and matching the SPA's `localStorage` token model.
- A single `JwtAuthFilter` handles **two principal types** — a `type` claim distinguishes `ADMIN` vs `USER` tokens and grants `ROLE_ADMIN` / `ROLE_USER` accordingly (`security/JwtAuthFilter.java`, `security/JwtTokenProvider.java`).

### 3.4 Why Spring MVC (blocking) + virtual threads

- The workload is **classic CRUD over JDBC** — a blocking programming model is simplest and most readable. To still get high concurrency cheaply, the project enables **Java 21 virtual threads** (`spring.threads.virtual.enabled: true` in `application.yml`) instead of adopting reactive WebFlux. This is a pragmatic, modern choice.

### 3.5 Why Flyway + `ddl-auto=validate`

- Schema is **versioned and reviewable** (`db/migration/V1..V25`), and Hibernate only **validates** the mapping against the migrated schema (`application.yml` `jpa.hibernate.ddl-auto: validate`) — Hibernate never mutates production schema. This is the safe, auditable production pattern.

---

## 4. Deployment Topologies (both exist in the repo)

```mermaid
flowchart TB
    subgraph Unified["Topology A — Unified JAR (default build)"]
        J["maturf.jar (Spring Boot)<br/>serves /api/v1 + bundled SPA in /static"]
        J --> DBA[("PostgreSQL")]
    end

    subgraph Split["Topology B — Docker Compose (docker/docker-compose.yml)"]
        NG["frontend: nginx:1.27<br/>(Dockerfile.frontend)"]
        BE["backend: Spring Boot<br/>(Dockerfile.backend, profile=prod)"]
        PG[("db: postgres:16-alpine")]
        NG -->|"/api proxy"| BE --> PG
    end
```

| Concern | Unified (Topology A) | Split (Topology B) |
|---------|----------------------|--------------------|
| Build wiring | `frontend-maven-plugin` builds SPA, `maven-resources-plugin` copies `dist/`→`/static` (`pom.xml`) | Separate `Dockerfile.backend` + `Dockerfile.frontend` + nginx |
| Ports | Single `8080` | `8081` (nginx) → `8080` (backend) → `5432` (db) |
| Profile | `dev` default | `SPRING_PROFILES_ACTIVE=prod` |

> ⚠️ **Notable finding:** `pom.xml` targets **Java 21** (`<java.version>21</java.version>`) but `docker/Dockerfile.backend` builds and runs on **eclipse-temurin 17** (`maven:3.9-eclipse-temurin-17`, `eclipse-temurin:17-jre-alpine`). A Java 21 build will **not compile on JDK 17**, so the Docker backend image is inconsistent with the Maven target and would need bumping to 21. Flagged for correction; not a documentation assumption.

---

## 5. Cross-Cutting Concerns

| Concern | Implementation | Source |
|---------|----------------|--------|
| Security | Stateless JWT, BCrypt password hashing, `@EnableMethodSecurity`, CORS origin patterns | `config/SecurityConfig.java`, `security/*` |
| Error handling | Centralised `@RestControllerAdvice` → RFC 7807 `ProblemDetail` (`VALIDATION_ERROR`, `DATA_CONFLICT`, `CONCURRENT_UPDATE`, …) | `exception/GlobalExceptionHandler.java` |
| Validation | Jakarta Bean Validation `@Valid` on request DTOs | all controllers |
| Concurrency safety | Optimistic locking `@Version`, per-hour `SlotReservation` rows, `ObjectOptimisticLockingFailureException` → 409 | `domain/entity/Booking.java`, `GlobalExceptionHandler` |
| Transactions | `@Transactional` on service methods (`readOnly` for queries) | `service/*` |
| Config & profiles | `application.yml` + `application-dev.yml` / `-prod.yml` / `-test.yml`, all secrets env-driven | `src/main/resources` |
| Observability | Spring Boot Actuator (`/actuator/health` permitted) | `pom.xml`, `SecurityConfig` |
| Scheduling | `@EnableScheduling` + cron | `MaTurfParkApplication`, `EventLifecycleScheduler` |

---

## 6. Interview-Perspective Talking Points

- *"How do you prevent double-booking?"* → ACID transaction spanning booking + slot reservations, per-hour reservation rows, optimistic `@Version` lock, and a re-check (`assertRangeAvailable`) inside the transaction; conflicts surface as HTTP 409 via `ObjectOptimisticLockingFailureException`.
- *"Why a monolith and not microservices?"* → One bounded context, one team, strong transactional consistency needs, and drastically simpler ops — microservices would add cost with no benefit at this scale. It stays modular internally (clean layers) so it *could* be split later.
- *"How is auth stateless yet supports two audiences?"* → One `JwtAuthFilter` reads a `type` claim (`ADMIN`/`USER`) and assigns roles; `SecurityConfig` maps URL prefixes to roles. No server session.
- *"How do you get concurrency without going reactive?"* → Java 21 virtual threads (`spring.threads.virtual.enabled=true`) keep the simple blocking model while scaling I/O-bound request handling.
- *"How is the schema managed safely?"* → Flyway migrations `V1..V25` own the schema; Hibernate runs in `validate` mode and never alters production tables.
- *"How are errors returned to clients?"* → A single `@RestControllerAdvice` produces RFC 7807 `ProblemDetail` JSON, which the frontend `apiFetch` reads via `detail`/`title`/`code`.
