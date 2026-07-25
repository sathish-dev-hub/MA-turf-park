# 03 — Technology Stack

> Every technology below was **verified against `backend/pom.xml`, `frontend/package.json`, config files, and source**. Versions are exact where declared. A dedicated section at the end lists **template technologies that are NOT used** in this project (confirmed by reading the code).

---

## 0. Verified Version Matrix

| Technology | Version | Source of truth |
|-----------|---------|-----------------|
| Java | **21** | `pom.xml` `<java.version>21</java.version>` |
| Spring Boot (parent BOM) | **3.3.4** | `pom.xml` parent |
| Spring Web / MVC | via `spring-boot-starter-web` | `pom.xml` |
| Spring Security | via `spring-boot-starter-security` | `pom.xml` |
| Spring Data JPA | via `spring-boot-starter-data-jpa` | `pom.xml` |
| Hibernate | managed by Boot 3.3.4 BOM (Hibernate 6.x) | transitive |
| Bean Validation | `spring-boot-starter-validation` | `pom.xml` |
| Actuator | `spring-boot-starter-actuator` | `pom.xml` |
| Flyway | `flyway-core` + `flyway-database-postgresql` (Boot-managed) | `pom.xml` |
| PostgreSQL driver | `org.postgresql:postgresql` (runtime) | `pom.xml` |
| Lombok | **1.18.40** | `pom.xml` `<lombok.version>` |
| JJWT (JWT) | **0.12.6** (`jjwt-api`, `-impl`, `-jackson`) | `pom.xml` `<jjwt.version>` |
| Maven | build tool (+ Spring Boot & frontend plugins) | `pom.xml` |
| Testcontainers | JUnit Jupiter + PostgreSQL modules (Boot-managed) | `pom.xml` |
| Node (build) | **v20.17.0** | `pom.xml` `<node.version>` |
| React | **18.3.1** | `package.json` |
| React Router DOM | **6.27.0** | `package.json` |
| Vite | **5.4.11** | `package.json` |
| @vitejs/plugin-react | **4.3.3** | `package.json` |
| Tailwind CSS | **3.4.15** | `package.json` |
| PostCSS / Autoprefixer | **8.4.49 / 10.4.20** | `package.json` |
| recharts | **2.13.3** | `package.json` |
| lucide-react | **0.456.0** | `package.json` |
| jimp | **0.22.12** (dev) | `package.json` |
| Docker | Compose + 2 Dockerfiles + nginx 1.27 / postgres:16-alpine | `docker/` |
| Git | repo initialised (commit `0b2724b`) | `git log` |

---

## 1. Java 21

**Why used:** Modern LTS with the language/runtime features this project relies on, chosen deliberately over an older LTS.

**Advantages / features actually used:**
- **Virtual threads** — enabled via `spring.threads.virtual.enabled: true` (`application.yml`). Gives high request concurrency for the blocking JDBC model without reactive complexity.
- **Records** — request DTOs are Java records (accessor style e.g. `request.date()`, `request.turfId()`, `request.name()` in `service/BookingService.java`; `dto/request/*`).
- **Enhanced collections / `EnumMap` / `Map.of`** — e.g. `ALLOWED_TRANSITIONS` state machine in `BookingService`.
- Strong `java.time` usage (`LocalDate`, `OffsetDateTime`, `Asia/Kolkata` zone) throughout `service/*` and entities.

**Where in project:** entire `backend/` module (`in.maturfpark.*`).

**Interview Q&A:**
1. *What Java version and why 21?* — Java 21 LTS, primarily for virtual threads + records giving concise DTOs and cheap concurrency.
2. *How are virtual threads enabled?* — A single Spring Boot property (`spring.threads.virtual.enabled=true`); Boot 3.3 then runs the Tomcat request executor on virtual threads.
3. *Where are records used and why?* — Immutable request DTOs; they remove boilerplate and are ideal for validated, read-only input payloads.
4. *Why not reactive (WebFlux)?* — The workload is blocking CRUD/JDBC; virtual threads deliver scalability while keeping simple, debuggable imperative code.

---

## 2. Spring Boot 3.3.4

**Why used:** Opinionated auto-configuration, dependency BOM, embedded Tomcat, and production features (Actuator) — the fastest path to a consistent, testable backend.

**Advantages:** starter dependencies, version management via parent BOM, profile-based config, embedded server (no external Tomcat), first-class testing support.

**Where in project:** `MaTurfParkApplication` (`@SpringBootApplication`, `@EnableScheduling`); all starters in `pom.xml`; profile files `application-{dev,prod,test}.yml`.

**Interview Q&A:**
1. *What does `@SpringBootApplication` combine?* — `@Configuration` + `@EnableAutoConfiguration` + `@ComponentScan`.
2. *How are environments separated?* — Spring profiles: base `application.yml` + `-dev`/`-prod`/`-test`; `SPRING_PROFILES_ACTIVE` selects one (defaults to `dev`).
3. *How are secrets handled?* — Externalised env placeholders (`${JWT_SECRET}`, `${DB_*}`); prod has no defaults so startup fails fast if unset.
4. *Which Boot starters are used?* — web, data-jpa, validation, security, actuator, test (+ testcontainers).

---

## 3. Spring MVC (REST)

**Why used:** Maps HTTP requests to Java handlers and serializes DTOs to JSON — the backbone of the REST API consumed by the SPA.

**Advantages:** annotation-driven routing, content negotiation, argument binding/validation, `ResponseEntity` control, centralised exception advice.

**Where in project:** every `@RestController` under `controller/` (e.g. `TurfController`, `BookingController`, `AdminBookingController`); byte streaming with `ResponseEntity<byte[]>` + `CacheControl` in `MediaController`; SPA route forwarding in `SpaForwardingController`.

**Interview Q&A:**
1. *`@Controller` vs `@RestController`?* — `@RestController` = `@Controller` + `@ResponseBody` (returns serialized data, not view names). Note `SpaForwardingController` is a plain `@Controller` because it *forwards to a view* (`index.html`).
2. *How is input validated?* — `@Valid @RequestBody` triggers Bean Validation; failures become `MethodArgumentNotValidException` → 400 in `GlobalExceptionHandler`.
3. *How are path/query params bound?* — `@PathVariable`, `@RequestParam` (e.g. availability `date`, admin booking search filters/pagination).
4. *How are errors standardised?* — `@RestControllerAdvice` returns RFC 7807 `ProblemDetail`.

---

## 4. Spring Security + JWT (JJWT 0.12.6)

**Why used:** Authentication/authorization for two audiences (customers and admins) with a stateless token model suited to a decoupled SPA.

**Advantages:** filter-chain security, role-based URL authorization, method security, pluggable password encoding, clean separation of authN/authZ error handling.

**Where in project:**
- `config/SecurityConfig.java` — `SessionCreationPolicy.STATELESS`, CORS, `@EnableMethodSecurity`, URL rules (`/admin/**`→`ROLE_ADMIN`, `/user/**`→`ROLE_USER`, `GET /api/v1/**` public, `POST /bookings|/contact` public), BCrypt encoder.
- `security/JwtAuthFilter.java` — `OncePerRequestFilter`, parses bearer token, builds admin/user authentication by `type` claim.
- `security/JwtTokenProvider.java` — HS256 signing with a Base64 256-bit secret, `type`/`role`/`mobile` claims, issuer check.
- `security/RestAuthenticationEntryPoint` / `RestAccessDeniedHandler` — RFC 7807 401/403.

**Interview Q&A:**
1. *Why stateless JWT over sessions?* — No server session store, horizontally scalable, matches SPA `localStorage` token; the filter rebuilds the `SecurityContext` per request.
2. *How do admin vs user tokens differ?* — A `type` claim (`ADMIN`/`USER`); the filter grants `ROLE_ADMIN`(+role) or `ROLE_USER` accordingly.
3. *How are passwords stored?* — BCrypt via `PasswordEncoder` bean.
4. *Where is the JWT filter placed?* — Before `UsernamePasswordAuthenticationFilter` (`addFilterBefore`). Its `FilterRegistrationBean` is disabled so it isn't *also* registered as a plain servlet filter.
5. *How is the signing key configured?* — Base64-decoded 256-bit secret from `JWT_SECRET`; `JwtProperties` fails startup if blank.
6. *How are auth failures returned?* — Custom entry point/deny handler emit RFC 7807 problem JSON (401/403), not HTML.

---

## 5. Spring Data JPA + Hibernate

**Why used:** Declarative repositories, derived queries, and JPA Specifications remove boilerplate DAO code while keeping full SQL power when needed.

**Advantages:** `JpaRepository` CRUD/paging out of the box, derived query methods, `Specification` for dynamic filters, optimistic locking, lifecycle callbacks.

**Where in project:**
- Repositories in `domain/repository/*` (e.g. `BookingRepository`, `SlotReservationRepository`, `UserRepository`, `EventRepository`).
- Derived queries: `findByBookingCode`, `findByCustomerMobileOrderByBookingDateDescStartSlotIndexDesc`, `findByTurfIdAndSlotDateAndStatus`.
- **JPA Specifications** for dynamic admin booking search (`BookingService.buildSpec(...)`).
- **Pagination** via `Pageable`/`Page` (`AdminBookingController`, `NotificationQueryService`).
- Hibernate config: `ddl-auto=validate`, `open-in-view=false`, IST JDBC time zone (`application.yml`).
- Entities use `@Enumerated(EnumType.STRING)`, `@Version` optimistic lock, `@PrePersist/@PreUpdate` (`domain/entity/Booking.java`, `User.java`).

**Interview Q&A:**
1. *Derived query vs `@Query` vs Specification?* — Derived for simple finders; Specifications for dynamic multi-filter admin search; both used here.
2. *Why `ddl-auto=validate`?* — Flyway owns schema; Hibernate only validates mappings and never mutates production tables.
3. *Why `open-in-view=false`?* — Avoids lazy-loading in the view layer / keeps transaction boundaries explicit in services.
4. *How is concurrency handled at the entity level?* — `@Version` on `Booking` → optimistic locking; conflicts become `ObjectOptimisticLockingFailureException` (HTTP 409).

---

## 6. Bean Validation (Jakarta Validation)

**Why used:** Declarative request validation at the API boundary.

**Where in project:** `@Valid` on `@RequestBody` DTOs in all controllers; `@Min` on pagination params (`AdminNotificationController`, `AdminContactController`); violations handled in `GlobalExceptionHandler` (`MethodArgumentNotValidException`, `ConstraintViolationException`).

**Interview Q&A:**
1. *Where does validation run?* — At controller binding before service logic.
2. *How are messages returned?* — Aggregated field errors joined into the RFC 7807 `detail`.

---

## 7. Flyway (Database Migrations)

**Why used:** Versioned, repeatable, auditable schema evolution — safe for production.

**Advantages:** ordered `V__` scripts, checksum validation, works with Postgres-specific DDL that Hibernate auto-DDL can't express.

**Where in project:** `src/main/resources/db/migration/V1__…` through **`V25__add_mobile_change_otp_purpose.sql`** (25 migrations). `flyway-database-postgresql` supports Postgres-only features (partial unique index, `jsonb`, `TIMESTAMPTZ`, regex `CHECK` — noted in `pom.xml` comment). Config: `flyway.enabled=true`, `baseline-on-migrate` per profile.

**Interview Q&A:**
1. *Flyway vs Hibernate auto-DDL?* — Flyway = explicit, versioned, review-friendly; auto-DDL is unsafe for prod. Here Hibernate only validates.
2. *How do you add a schema change?* — Add the next `V26__*.sql`; it runs once and is checksum-tracked.
3. *What is `baseline-on-migrate`?* — Lets Flyway adopt a pre-existing DB as a baseline (enabled in dev, disabled in prod here).

---

## 8. PostgreSQL 16

**Why used:** Robust ACID RDBMS with rich types the schema depends on.

**Advantages:** transactions/constraints for booking integrity, `bytea` for media blobs, `jsonb`, partial unique indexes, `TIMESTAMPTZ`.

**Where in project:** datasource in `application.yml`; `postgres:16-alpine` in `docker-compose.yml`; media stored as `bytea` and served by `MediaController`; connection pool HikariCP tuned in `application-prod.yml`.

**Interview Q&A:**
1. *Why PostgreSQL over MySQL?* — Postgres-specific features used (partial unique index, `jsonb`, regex checks) per the pom comment and migrations.
2. *How is the pool sized?* — HikariCP `maximum-pool-size`/`minimum-idle` via env in prod profile.
3. *Where are images stored?* — As `bytea` rows (`media_assets`), streamed with cache headers — no filesystem/object store dependency.

---

## 9. Lombok 1.18.40

**Why used:** Removes boilerplate (getters/setters, builders, constructors, loggers).

**Where in project:** `@Getter/@Setter/@Builder/@NoArgsConstructor/@AllArgsConstructor` on entities (`Booking`, `User`); `@RequiredArgsConstructor` for constructor injection in controllers/services; `@Slf4j` loggers (`BookingService`, `EventLifecycleScheduler`). Excluded from the boot fat-jar (`spring-boot-maven-plugin` excludes lombok).

**Interview Q&A:**
1. *Is Lombok a runtime dependency?* — No, compile-time only (`<optional>true</optional>` + excluded from the jar).
2. *How is DI done without explicit constructors?* — `@RequiredArgsConstructor` generates a constructor over `final` fields (constructor injection).
3. *Which builder pattern is used for responses?* — `@Builder` on response DTOs, populated by manual mappers (e.g. `BookingMapper`).

---

## 10. Maven (+ build plugins)

**Why used:** Standard Java build/dependency management, plus it orchestrates the **frontend build** into the backend artifact.

**Where in project:** `pom.xml` — `spring-boot-maven-plugin`, **`frontend-maven-plugin` 1.15.1** (installs Node v20.17.0, runs `npm install` + `npm run build` with `VITE_API_BASE_URL=/api/v1`), and `maven-resources-plugin` (copies `frontend/dist` → `/static`). Skips controllable via `-Dfrontend.skip`/`-Dfrontend.copy.skip`.

**Interview Q&A:**
1. *How is the SPA bundled with the backend?* — frontend-maven-plugin builds `dist/`; resources plugin copies it into Boot static resources; served same-origin.
2. *Why inject `VITE_API_BASE_URL=/api/v1` at build?* — Bundled app is same-origin, so a relative API base avoids CORS.

---

## 11. Testing Stack (JUnit 5 + Spring Test + Testcontainers)

**Why used:** Repository/integration tests run against a **real PostgreSQL** because the schema uses Postgres-only features that H2 can't emulate.

**Where in project:** `spring-boot-starter-test`, `spring-security-test`, `spring-boot-testcontainers`, `testcontainers:junit-jupiter`, `testcontainers:postgresql` (`pom.xml`). Tests: `service/*Test.java`, `controller/**/*ControllerTest.java`, `domain/repository/*Test.java`, `security/JwtTokenProviderTest.java`. Test profile `application-test.yml`.

**Interview Q&A:**
1. *Why Testcontainers instead of H2?* — The schema needs real Postgres (partial unique index, `jsonb`, `TIMESTAMPTZ`, regex CHECK); H2 would give false confidence.
2. *What layers are tested?* — Services (unit), repositories (integration w/ Testcontainers), controllers (web slice).

---

## 12. React 18.3

**Why used:** Component-based SPA for both the public site and admin console.

**Advantages:** declarative UI, hooks, concurrent rendering, huge ecosystem.

**Where in project:** `frontend/src` — `main.jsx` mounts `<App/>` inside nested providers; pages in `pages/`, reusable UI in `components/`. **State via React Context** (`context/AuthContext.jsx`, `ThemeContext`, `ToastContext`, `BookingContext`) — no Redux. Custom hooks e.g. `hooks/useActiveEvents.js`.

**Interview Q&A:**
1. *How is global state managed?* — React Context providers (Auth/Theme/Toast/Booking); no external state library.
2. *How is auth state persisted?* — Token + user JSON in `localStorage`, rehydrated on load (`AuthContext`).
3. *JSX or TSX?* — Plain JSX/JS (no TypeScript in this project).

---

## 13. React Router DOM 6.27

**Why used:** Client-side routing for the SPA.

**Where in project:** `App.jsx` defines public routes and a separate `/admin/**` shell; guards `RequireAuth` / `RequireAdmin` protect private routes; `BrowserRouter` wraps the app in `main.jsx`. Server-side, `SpaForwardingController` forwards these paths to `index.html` so deep links work.

**Interview Q&A:**
1. *How are protected routes implemented?* — Wrapper components (`RequireAuth`, `RequireAdmin`) that redirect unauthenticated/unauthorized users.
2. *How do deep links survive a refresh in production?* — `SpaForwardingController` forwards known client routes to `index.html`.

---

## 14. Vite 5.4 + @vitejs/plugin-react

**Why used:** Fast dev server (HMR) and optimized production bundling.

**Where in project:** `vite.config.js` (React plugin, dev port 5173, `host: true`); scripts `dev/build/preview` in `package.json`; `VITE_API_BASE_URL` env consumed in `lib/api.js`.

**Interview Q&A:**
1. *Why Vite over CRA/Webpack?* — Near-instant startup/HMR (esbuild dev) and efficient Rollup production builds.
2. *How does the frontend know the API base URL?* — `import.meta.env.VITE_API_BASE_URL` (falls back to `http://localhost:8080/api/v1`).

---

## 15. Tailwind CSS 3.4 (+ PostCSS / Autoprefixer)

**Why used:** Utility-first styling with a custom design system.

**Where in project:** `tailwind.config.js` — `darkMode: 'class'`, custom brand palette (`royal` green, `navy`, `sky.accent` lime), fonts (Poppins / Plus Jakarta Sans), custom keyframes/animations/shadows; `content` globs `./src/**/*.{js,jsx}`. `postcss.config.js` wires Tailwind + Autoprefixer. Dark mode toggled via `context/ThemeContext.jsx` / `components/ThemeToggle.jsx`.

**Interview Q&A:**
1. *How is dark mode implemented?* — Tailwind `darkMode: 'class'` toggled by `ThemeContext` adding a class on the root.
2. *How is CSS kept small?* — Tailwind purges unused classes via the `content` globs at build.

---

## 16. recharts 2.13

**Why used:** React charting for the admin dashboard analytics.

**Where in project:** `frontend/package.json` dependency; consumed by `pages/admin/Dashboard.jsx` (fed by `GET /api/v1/admin/dashboard/stats`).

**Interview Q&A:**
1. *Why recharts?* — Declarative, composable React chart components; simple integration with dashboard stats data.

---

## 17. lucide-react 0.456

**Why used:** Consistent, tree-shakeable SVG icon set across the UI.

**Where in project:** icons throughout `components/` and `pages/` (navbar, admin layout, buttons, etc.).

**Interview Q&A:**
1. *Why an icon library vs raw SVGs?* — Consistency, tree-shaking, and easy sizing/coloring as React components.

---

## 18. jimp 0.22 (dev dependency)

**Why used:** Image processing utility available at the frontend build/tooling stage (e.g. asset generation). Declared under `devDependencies` — **not shipped to the browser bundle**.

**Where in project:** `frontend/package.json` `devDependencies`.

**Interview Q&A:**
1. *Is jimp part of the runtime bundle?* — No, it's a dev-time tool only.

---

## 19. Docker (Compose + Dockerfiles + nginx)

**Why used:** Reproducible split deployment (frontend + backend + database).

**Where in project:** `docker/docker-compose.yml` (services `db` postgres:16-alpine, `backend`, `frontend`), `docker/Dockerfile.backend` (multi-stage Maven build → JRE runtime), `docker/Dockerfile.frontend` (Node build → nginx:1.27 serving `dist/`). Backend runs with `SPRING_PROFILES_ACTIVE=prod` and required `JWT_SECRET`.

**Interview Q&A:**
1. *How does the split stack route API calls?* — nginx frontend proxies to the backend container; compose wires `DB_URL` to the `db` service.
2. *How is DB readiness handled?* — `depends_on: condition: service_healthy` with a `pg_isready` healthcheck.

> ⚠️ **Notable finding (repeated from doc 02):** the Docker backend images use **Temurin 17** while `pom.xml` targets **Java 21** — this mismatch would break the Docker backend build and should be bumped to JDK 21.

---

## 20. Git

**Why used:** Version control. Repository initialised (`git log` shows commit `0b2724b "Initial MA Turf Project Setup"`).

---

## 21. Template Technologies Explicitly NOT Used

Confirmed by reading the code — these appear in generic "stack templates" but are **not** part of MA Turf Park:

| Technology | Used? | Verified reality |
|-----------|:-----:|------------------|
| **MapStruct** | ❌ No | Mapping is done with **manual, hand-written static mappers** — `dto/mapper/BookingMapper.java` (`private BookingMapper(){}`, static `toPublicResponse/toAdminResponse`) and `dto/mapper/UserMapper.java`. No MapStruct dependency in `pom.xml`. |
| **Axios** | ❌ No | Frontend uses the **native `fetch` API** wrapped in `frontend/src/lib/api.js` (`apiFetch`, `apiUpload`). No `axios` in `package.json`. |
| **Thymeleaf / JSP (server-side views)** | ❌ No | No templating engine dependency; the backend is REST-only and serves the compiled SPA statically. The one non-REST `@Controller` (`SpaForwardingController`) merely `forward:/index.html`. |
| **TypeScript** | ❌ No | Frontend is plain **JavaScript/JSX** (`.jsx`/`.js`); no `typescript`/`tsconfig` and Tailwind `content` globs target `{js,jsx}` only. |
| **Redux / MobX / Zustand** | ❌ No | Global state is **React Context API** (`context/*`). |
| **Spring WebFlux (reactive)** | ❌ No | Blocking Spring MVC; concurrency comes from **Java 21 virtual threads** instead. |
| **OpenFeign / RestTemplate for internal calls** | ❌ No | Single service, no inter-service HTTP. External calls (WhatsApp, Google Places) use dedicated clients (`WhatsAppClient`, `GooglePlacesService`). |
| **Microservice infra (Eureka, Gateway, Config Server)** | ❌ No | Monolith — none present. |

---

## 22. One-Glance Summary

- **Backend:** Java 21 · Spring Boot 3.3.4 · Spring MVC (REST) · Spring Security (stateless JWT, JJWT 0.12.6) · Spring Data JPA / Hibernate · Bean Validation · Flyway (V1–V25) · PostgreSQL 16 · Lombok · Actuator · Maven · JUnit 5 + Testcontainers.
- **Frontend:** React 18.3 · React Router 6.27 · Vite 5.4 · Tailwind 3.4 · recharts · lucide-react · Context API · **native fetch** (no Axios).
- **Infra:** Docker Compose (nginx + backend + postgres) · Git.
- **Deliberately absent:** MapStruct, Axios, Thymeleaf, TypeScript, Redux, WebFlux, microservice infrastructure.
