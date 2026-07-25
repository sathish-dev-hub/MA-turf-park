# 04 · Project Structure

> **Scope:** This document walks the *actual* folder structure of the **MA Turf Park** repository — a Spring Boot backend (`backend/`) and a React + Vite frontend (`frontend/`). Every package, folder and responsibility below was verified directly against the source tree.

---

## 1. Repository Layout (Top Level)

```
MA-turf-park/
├── backend/                 # Spring Boot 3.3.4 API + serves the built SPA
│   ├── pom.xml              # Maven build (also builds & bundles the frontend)
│   └── src/
│       ├── main/
│       │   ├── java/in/maturfpark/...   # Application code (170 classes)
│       │   └── resources/
│       │       ├── application.yml       # Base config (+ -dev / -prod / -test)
│       │       ├── db/migration/         # Flyway migrations V1..V25
│       │       └── static/               # (build-time) bundled frontend dist/
│       └── test/
├── frontend/                # React 18 + Vite 5 SPA
│   ├── package.json
│   ├── vite.config.js / tailwind.config.js / postcss.config.js
│   ├── index.html
│   └── src/                 # Application code (pages, components, services…)
└── docs/
    └── architecture-documentation/   # ← you are here
```

### Build/Runtime relationship

The Maven `frontend-maven-plugin` runs `npm install` + `npm run build` during the backend build, then `maven-resources-plugin` copies `frontend/dist/` into `backend/.../classes/static/`. At runtime the Spring Boot app serves both the JSON API (`/api/**`) **and** the compiled SPA (`index.html` + assets). `SpaForwardingController` forwards client-side routes back to `index.html` so React Router owns navigation.

---

## 2. Technology Stack (verified from `pom.xml` / `package.json` / `application.yml`)

| Layer | Technology | Notes |
|-------|-----------|-------|
| Language (backend) | **Java 21** | `<java.version>21</java.version>` |
| Framework | **Spring Boot 3.3.4** | web, data-jpa, validation, security, actuator |
| Persistence | **Spring Data JPA / Hibernate** on **PostgreSQL** | `ddl-auto: validate`, `open-in-view: false` |
| Migrations | **Flyway** (`flyway-core` + `flyway-database-postgresql`) | `V1..V25` under `db/migration` |
| Auth | **JWT** (`io.jsonwebtoken` jjwt 0.12.6) + BCrypt | Stateless, dual token types (USER / ADMIN) |
| Concurrency | **Virtual threads enabled** | `spring.threads.virtual.enabled: true` |
| Testing | JUnit + Spring Security Test + **Testcontainers (PostgreSQL)** | Real Postgres for repo/integration tests |
| Language (frontend) | **JavaScript (JSX, ES modules)** | React 18.3 |
| Build (frontend) | **Vite 5.4** + `@vitejs/plugin-react` | |
| Routing | **react-router-dom 6.27** | |
| Styling | **Tailwind CSS 3.4** + PostCSS + Autoprefixer | |
| Icons / Charts | **lucide-react**, **recharts** | recharts powers the admin dashboard |

---

## 3. Backend Package Structure

**Base package:** `in.maturfpark`
**Root class:** `MaTurfParkApplication` (`@SpringBootApplication`, `@EnableScheduling`)

### 3.1 Package responsibility map

| Package | # Classes | Responsibility |
|---------|:---------:|----------------|
| `in.maturfpark` (root) | 1 | Spring Boot bootstrap (`MaTurfParkApplication`). |
| `controller` (root) | 3 | Cross-cutting HTTP endpoints: media serving/upload, Google reviews, SPA forwarding. |
| `controller.publicapi` | 7 | Public, mostly unauthenticated REST endpoints (turfs, availability, bookings, events, gallery, config, contact, auth). |
| `controller.user` | 2 | Authenticated **customer** endpoints (`ROLE_USER`): profile + own bookings. |
| `controller.admin` | 11 | Authenticated **admin** endpoints (`ROLE_ADMIN`): bookings, turfs, slot-blocks, events, gallery, users, notifications, contact inquiries, settings, dashboard, auth. |
| `service` | 24 | **All business logic** — orchestration, validation, transaction boundaries, calls into repositories & external clients. |
| `domain.entity` | 18 | JPA `@Entity` classes mapped to Postgres tables. |
| `domain.enums` | 15 | Domain enumerations persisted as `EnumType.STRING`. |
| `domain.repository` | 18 | Spring Data JPA repositories (data access only). |
| `dto.request` | 18 | Inbound request payloads (Java `record`s with Jakarta Validation). |
| `dto.response` | 25 | Outbound response payloads (Java `record`s, mostly `@Builder`). |
| `dto.mapper` | 3 | Static entity → response mappers (`UserMapper`, `BookingMapper`, `TurfMapper`). |
| `config` | 10 | Spring configuration + `@ConfigurationProperties` beans + admin seeder + request logging. |
| `security` | 7 | JWT provider/filter, principals, security context helper, REST auth error handlers. |
| `exception` | 4 | Error-code catalogue, custom exception, global handler, RFC-7807 `ProblemDetail` factory. |
| `scheduler` | 1 | Scheduled event lifecycle expiry. |
| `util` | 3 | Stateless helpers (slot-time math, date/timezone, booking-code generation). |
| **Total** | **170** | |

### 3.2 Backend layered architecture (Mermaid)

```mermaid
flowchart TD
    subgraph Client
        SPA[React SPA / external caller]
    end

    subgraph Web["Controller Layer (controller / .publicapi / .user / .admin)"]
        C[REST Controllers]
    end

    subgraph Security["security + config"]
        JWT[JwtAuthFilter → JwtTokenProvider]
        SEC[SecurityConfig / EntryPoint / AccessDenied]
    end

    subgraph Biz["Service Layer (service)"]
        S[Business Services]
    end

    subgraph Data["domain.repository"]
        R[Spring Data JPA Repositories]
    end

    subgraph Domain["domain.entity + domain.enums"]
        E[JPA Entities]
    end

    subgraph Ext["External integrations"]
        WA[WhatsApp Cloud API]
        GP[Google Places API]
    end

    DTO[dto.request / dto.response / dto.mapper]
    EX[exception: GlobalExceptionHandler / ApiException / ErrorCode]

    SPA -->|HTTP JSON| C
    C --> JWT
    JWT --> SEC
    C -->|DTO in| S
    S -->|DTO out| C
    S --> R
    R --> E
    S --> WA
    S --> GP
    C -.uses.- DTO
    S -.uses.- DTO
    C -.errors.- EX
    S -.throws ApiException.- EX
```

### 3.3 Backend folder tree (Mermaid)

```mermaid
graph TD
    ROOT["in.maturfpark"]
    ROOT --> APP["MaTurfParkApplication"]
    ROOT --> CTRL["controller"]
    ROOT --> SVC["service (24)"]
    ROOT --> DOM["domain"]
    ROOT --> DTO["dto"]
    ROOT --> CFG["config (10)"]
    ROOT --> SECP["security (7)"]
    ROOT --> EXC["exception (4)"]
    ROOT --> SCH["scheduler (1)"]
    ROOT --> UTL["util (3)"]

    CTRL --> CROOT["(root) Media / GooglePlaces / SpaForwarding"]
    CTRL --> CPUB["publicapi (7)"]
    CTRL --> CUSR["user (2)"]
    CTRL --> CADM["admin (11)"]

    DOM --> DENT["entity (18)"]
    DOM --> DENU["enums (15)"]
    DOM --> DREP["repository (18)"]

    DTO --> DREQ["request (18)"]
    DTO --> DRES["response (25)"]
    DTO --> DMAP["mapper (3)"]
```

### 3.4 Controller sub-package detail

| Sub-package | Classes |
|-------------|---------|
| `controller` (root) | `MediaController`, `GooglePlacesController`, `SpaForwardingController` |
| `controller.publicapi` | `AuthController`, `BookingController`, `ConfigController`, `ContactController`, `TurfController`, `EventController`, `GalleryController` |
| `controller.user` | `UserProfileController`, `UserBookingController` |
| `controller.admin` | `AdminAuthController`, `AdminDashboardController`, `AdminBookingController`, `AdminTurfController`, `AdminSlotBlockController`, `AdminEventController`, `AdminGalleryController`, `AdminNotificationController`, `AdminContactController`, `AdminUserController`, `AdminSettingsController` |

### 3.5 `resources` layout

| Path | Purpose |
|------|---------|
| `application.yml` | Base config: datasource, JPA (`validate`), Flyway, multipart limits, `app.*` custom props (cors, admin seed, jwt, otp, whatsapp, google). Profile defaults to `dev`. |
| `application-dev.yml` / `application-prod.yml` | Profile overrides. |
| `application-test.yml` | Test profile (Testcontainers). |
| `db/migration/V1..V25__*.sql` | Flyway schema migrations (turfs, images, settings, pricing, admin users, bookings, reservations, blocks, status history, notifications, contact inquiries, audit logs, facilities, users, OTP, media, events, gallery, profile image, mobile-change OTP purpose, etc.). |

---

## 4. Frontend Structure (`frontend/src`)

### 4.1 Folder responsibility map

| Folder | Responsibility |
|--------|----------------|
| `src/` (root files) | `main.jsx` (React entry — mounts providers + `BrowserRouter`), `App.jsx` (route table; splits public shell vs. admin shell), `index.css`. |
| `pages/` | Route-level screens for the **public site**: `Home`, `TurfDetail`, `Booking`, `Gallery`, `EventDetails`, `Contact`, `Auth`, `Profile`, `Dashboard`, `MyBookings`, `NotFound`. |
| `pages/admin/` | Route-level screens for the **admin panel**: `Dashboard`, `Bookings`, `BlockSlots`, `Tournaments`, `GalleryAdmin`, `Notifications`, `Users`, `Settings`, `AdminLogin`. |
| `components/` | Reusable presentational + layout components: `Navbar`, `Footer`, `Hero`, `TurfCard`, `FacilityCard`, `Counter`, `SectionHeading`, `Reveal`, `Modal`, `OtpInput`, `AuthLayout`, `EditProfileModal`, `EventAnnouncement`, `GoogleReviews`, `WhatsAppButton`, `ScrollToTop`, `ThemeToggle`, and the route guards `RequireAuth` / `RequireAdmin`. |
| `components/admin/` | Admin-only building blocks: `AdminLayout` (sidebar shell), `BlockSlotModal`, `TournamentModal`, `ImageUpload`. |
| `components/ui/` | Low-level UI primitives: `Table`, `Badge`, `Field`. |
| `context/` | React Context providers: `AuthContext` (customer JWT session), `ThemeContext` (dark/light), `ToastContext` (notifications), `BookingContext` (in-progress booking state). |
| `hooks/` | Custom hooks: `useActiveEvents` (fetches active events feed). |
| `services/` | API client modules — one per domain, all built on `lib/api.js`: `authService`, `profileService`, `bookingService`, `eventService`, `galleryService`, `reviewsService`, `contactService`, `adminService`. |
| `lib/` | Cross-cutting helpers: `api.js` (fetch wrapper: base URL, JSON, bearer auth, RFC-7807 error parsing, multipart upload, media URL) and `whatsapp.js`. |
| `data/` | Static/seed content used by the marketing pages: `site.js`, `turfs.js`, `facilities.js`. |

### 4.2 Frontend architecture (Mermaid)

```mermaid
flowchart TD
    MAIN["main.jsx"] --> PROV["Providers: Theme / Toast / Auth / Booking"]
    PROV --> APPX["App.jsx (Router)"]

    APPX --> PUB["Public shell: Navbar + pages/* + Footer + WhatsAppButton"]
    APPX --> ADM["Admin shell: RequireAdmin → AdminLayout → pages/admin/*"]

    PUB --> COMP["components/*, components/ui/*"]
    ADM --> ACOMP["components/admin/*, components/ui/*"]

    PUB --> SVC["services/*"]
    ADM --> SVC
    COMP --> CTX["context/*  &  hooks/*"]

    SVC --> API["lib/api.js (fetch wrapper)"]
    API -->|/api/v1/**| BE["Spring Boot backend"]
```

### 4.3 Frontend ↔ Backend mapping (selected)

| Frontend service | Backend controller(s) |
|------------------|-----------------------|
| `authService` | `AuthController` (`/api/v1/auth/**`) |
| `profileService` | `UserProfileController` (`/api/v1/user/profile`) |
| `bookingService` | `BookingController`, `UserBookingController` |
| `eventService` / `useActiveEvents` | `EventController` (`/api/v1/events/**`) |
| `galleryService` | `GalleryController` (`/api/v1/gallery`) |
| `reviewsService` | `GooglePlacesController` (`/api/public/google-reviews`) |
| `contactService` | `ContactController` (`/api/v1/contact`) |
| `adminService` | all `controller.admin.*` + `MediaController` (upload/delete) |

---

## 5. Request Lifecycle (end to end)

```mermaid
sequenceDiagram
    participant U as SPA (services/* → lib/api.js)
    participant F as JwtAuthFilter
    participant C as Controller
    participant S as Service
    participant R as Repository
    participant DB as PostgreSQL

    U->>F: HTTP request (+ Bearer JWT)
    F->>F: parse & validate token → set SecurityContext
    F->>C: forward (SecurityConfig authorizes by path/role)
    C->>S: call with validated @RequestBody DTO
    S->>R: query/persist entities (@Transactional)
    R->>DB: SQL
    DB-->>R: rows
    R-->>S: entities
    S-->>C: response DTO (via dto.mapper / builder)
    C-->>U: JSON (or RFC-7807 ProblemDetail on error)
```

---

*Next: see `05-Module-Wise-Class-Explanation.md` for a class-by-class breakdown of all 170 backend classes.*
