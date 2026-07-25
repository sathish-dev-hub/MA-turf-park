# 30 — Interview Questions: Project Technologies, Flyway, Database Tables & Annotations

> **Scope & ground rules.** Every question below is tied to what is **actually used in MA Turf Park** and cites the real class / file / table it lives in. Everything here was verified by reading `backend/pom.xml`, `frontend/package.json`, `backend/src/main/resources/application*.yml`, all Flyway migrations `V1`–`V25`, the entities in `in.maturfpark.domain.entity`, and the config/security/controller/service layers. Generic or unused topics are deliberately excluded (e.g. `@ManyToMany`, `@Autowired`, `@Value`, `@CrossOrigin`, `@PostConstruct`, Axios, TypeScript, Redux, WebFlux).
>
> **Verified version anchors:** Java **21**, Spring Boot **3.3.4**, JJWT **0.12.6**, Lombok **1.18.40**, Node **v20.17.0**, React **18.3.1**, React Router **6.27.0**, Vite **5.4.11**, Tailwind **3.4.15**, recharts **2.13.3**, lucide-react **0.456.0**, PostgreSQL **16**, Flyway migrations **V1–V25** (19 tables).

---

## Table of contents

1. [Technologies used in the project](#1-technologies-used-in-the-project)
2. [Flyway](#2-flyway)
3. [Database tables](#3-database-tables)
4. [Annotations used in the project](#4-annotations-used-in-the-project)
5. [Q&A count & section breakdown](#5-qa-count--section-breakdown)

---

# 1. Technologies used in the project

Each subsection covers one technology **actually present** in this codebase, framed as *"How/why is X used in MA Turf Park?"* with real file citations.

---

## 1.1 Java 21

**Q1. Which Java version does MA Turf Park target and where is that pinned?**
Java **21** (LTS), pinned by `<java.version>21</java.version>` in `backend/pom.xml`. The whole `in.maturfpark.*` backend module compiles and runs on 21.

**Q2. How does the project use Java 21 virtual threads?**
`application.yml` sets `spring.threads.virtual.enabled: true`, so Spring Boot 3.3 runs the Tomcat request executor on virtual threads. The workload is blocking JDBC/CRUD, so virtual threads give high request concurrency without adopting reactive code.

**Q3. Where are Java records used in this project?**
Request/response DTOs and the typed config properties are records — e.g. `JwtProperties` is `public record JwtProperties(@NotBlank String secret, @Positive long expirationSeconds, @NotBlank String issuer)` in `config/JwtProperties.java`. Records remove boilerplate for immutable, validated payloads.

**Q4. Which modern `java.time` types appear in the entities and why?**
Entities use `OffsetDateTime` for timestamps (mapped to Postgres `TIMESTAMPTZ`) and `LocalDate` for calendar dates — e.g. `Booking.bookingDate` (`LocalDate`) and `Booking.createdAt/updatedAt/cancelledAt` (`OffsetDateTime`). Hibernate is told the JDBC time zone is `Asia/Kolkata` (`application.yml` → `hibernate.jdbc.time_zone`).

**Q5. Why not reactive/WebFlux given the concurrency goals?**
The app is straightforward blocking CRUD against PostgreSQL; Java 21 virtual threads (`spring.threads.virtual.enabled`) deliver scalability while keeping imperative, debuggable Spring MVC controllers/services.

---

## 1.2 Spring Boot 3.3.4

**Q1. How is Spring Boot wired into this project?**
Via the parent BOM `spring-boot-starter-parent` version **3.3.4** in `pom.xml`, plus starters: `web`, `data-jpa`, `validation`, `security`, `actuator`, and `test`. The entry point is `MaTurfParkApplication` annotated `@SpringBootApplication @EnableScheduling`.

**Q2. How are environments separated?**
Spring profiles: a base `application.yml` plus `application-dev.yml` and `application-prod.yml`. `SPRING_PROFILES_ACTIVE` selects the profile and defaults to `dev` (`spring.profiles.active: ${SPRING_PROFILES_ACTIVE:dev}`).

**Q3. How does the project handle secrets/config fail-fast?**
Everything sensitive is an env placeholder: `${JWT_SECRET:}`, `${DB_URL}`, `${DB_USERNAME}` etc. In `application-prod.yml` there are **no defaults**, and `JwtProperties` is `@Validated` with `@NotBlank secret`, so a blank secret fails startup instead of running insecurely.

**Q4. What Actuator surface is exposed?**
`spring-boot-starter-actuator` is on the classpath and `SecurityConfig` explicitly permits `/actuator/health` (`requestMatchers("/actuator/health").permitAll()`), used as the Docker healthcheck target.

**Q5. Why is `server.error.include-message` configured per profile?**
`application.yml` sets `include-message: always`; dev adds `include-stacktrace: on_param`; prod hardens it to `include-message: never`, `include-stacktrace: never` so production error responses don't leak internals.

---

## 1.3 Spring MVC (REST)

**Q1. How is the REST layer structured?**
All controllers are `@RestController`s under `controller/` split into `publicapi/` (e.g. `TurfController`, `BookingController`, `ContactController`, `AuthController`) and `admin/` (e.g. `AdminBookingController`, `AdminEventController`, `AdminUserController`). Each maps a base path with `@RequestMapping`, e.g. `@RequestMapping("/api/v1/bookings")`.

**Q2. How is JSON binding and validation done?**
`@RequestBody` + `@Valid` on DTOs — e.g. `BookingController.createBooking(@Valid @RequestBody CreateBookingRequest)`. Invalid bodies raise `MethodArgumentNotValidException`, converted to a 400 `ProblemDetail` in `GlobalExceptionHandler`.

**Q3. How does the app serve binary media through MVC?**
`MediaController` streams `bytea` image rows as `ResponseEntity<byte[]>` with cache headers, and uploads via `@PostMapping(consumes = MULTIPART_FORM_DATA_VALUE)` binding `@RequestParam("file") MultipartFile`.

**Q4. How do SPA deep links work with the REST backend?**
`SpaForwardingController` is a plain `@Controller` (not `@RestController`) that forwards client-router paths to `index.html`, so a refresh on `/admin/...` still loads the SPA.

---

## 1.4 Spring Security

**Q1. What authentication model does the project use?**
Stateless JWT. `SecurityConfig.filterChain` sets `SessionCreationPolicy.STATELESS`, disables CSRF, wires CORS, and adds `JwtAuthFilter` before `UsernamePasswordAuthenticationFilter` (`addFilterBefore(...)`).

**Q2. How are the URL authorization rules expressed?**
Fluently in `authorizeHttpRequests`: `/api/v1/admin/auth/**` and `/api/v1/auth/**` are `permitAll`; `/api/v1/admin/**` requires `hasRole("ADMIN")`; `/api/v1/user/**` requires `hasRole("USER")`; all `GET /api/v1/**` are public; `POST /api/v1/bookings` and `/api/v1/contact` are public (guest booking + contact form).

**Q3. How are passwords stored/verified?**
A `PasswordEncoder` `@Bean` returns `new BCryptPasswordEncoder()` in `SecurityConfig`; `AdminSeeder` encodes the seeded admin password with it.

**Q4. How are 401/403 returned as JSON, not HTML?**
`SecurityConfig` registers `RestAuthenticationEntryPoint` (401) and `RestAccessDeniedHandler` (403) which emit RFC 7807 problem JSON, keeping error shape consistent with the API.

**Q5. Why is the `JwtAuthFilter` also registered with a disabled `FilterRegistrationBean`?**
`jwtAuthFilterRegistration(...)` sets `registration.setEnabled(false)` so Boot doesn't *also* auto-register the filter as a plain servlet filter — it should run only inside the security chain via `addFilterBefore`.

---

## 1.5 Spring Data JPA

**Q1. How are repositories defined?**
As interfaces under `domain/repository/*` extending `JpaRepository` (and `JpaSpecificationExecutor` where dynamic search is needed, e.g. `BookingRepository`). No `@Repository` annotation is needed — Spring Data detects them.

**Q2. Where are derived query methods used?**
For example `findByBookingCode`, `findByCustomerMobileOrderByBookingDateDescStartSlotIndexDesc`, and `findByTurfIdAndSlotDateAndStatus` (slot reservation lookups). These generate SQL from method names.

**Q3. How is dynamic admin search built?**
With JPA **Specifications** — `AdminBookingController.search` accepts optional `status`, `q`, `dateFrom/dateTo`, and paging params, and `BookingService.buildSpec(...)` composes predicates, executed via `JpaSpecificationExecutor` with a `Pageable`.

**Q4. Why is `ddl-auto=validate` and `open-in-view=false`?**
`application.yml` sets `spring.jpa.hibernate.ddl-auto: validate` (Flyway owns schema; Hibernate only checks mappings match) and `spring.jpa.open-in-view: false` (no lazy loading in the view layer; transaction boundaries stay in services).

**Q5. How are transaction boundaries declared?**
`@Transactional` on service methods — e.g. `BookingService` uses `@Transactional` for writes and `@Transactional(readOnly = true)` for queries, and `OtpService.verify` uses `@Transactional(propagation = REQUIRES_NEW)`.

---

## 1.6 Hibernate

**Q1. Which Hibernate version and how is it pulled in?**
Hibernate 6.x, managed transitively by the Spring Boot 3.3.4 BOM through `spring-boot-starter-data-jpa` (no explicit Hibernate version in `pom.xml`).

**Q2. How does the project map JSON columns with Hibernate 6?**
Using `@JdbcTypeCode(SqlTypes.JSON)` + `@Column(columnDefinition = "jsonb")` — `Turf.highlights` (`List<String>`) and `AuditLog.payload` (`Map<String,Object>`) map to Postgres `jsonb`.

**Q3. How are enums persisted?**
Always `@Enumerated(EnumType.STRING)` (never ordinal), aligning the stored text with the DB `CHECK (... IN (...))` constraints — e.g. `Booking.status`, `PricingRule.ruleType`, `SlotReservation.sourceType`.

**Q4. How does Hibernate know the DB time zone for timestamps?**
`application.yml` sets `spring.jpa.properties.hibernate.jdbc.time_zone: Asia/Kolkata`, so `OffsetDateTime` values are stored/read consistently in IST against `TIMESTAMPTZ` columns.

---

## 1.7 Bean Validation (Jakarta Validation)

**Q1. How is Bean Validation added and used?**
Via `spring-boot-starter-validation`. Controllers use `@Valid @RequestBody` on DTOs; parameter constraints like `@Min(0)`, `@Max(200)`, `@Size(max = 200)` appear on `AdminBookingController` query params (requires class-level `@Validated`).

**Q2. Where are validation constraints used on config?**
On the typed properties records — `JwtProperties(@NotBlank String secret, @Positive long expirationSeconds, @NotBlank String issuer)` is `@Validated`, so misconfiguration fails startup.

**Q3. How are validation errors surfaced to the client?**
`GlobalExceptionHandler.handleValidation` joins field errors and returns a 400 `ProblemDetail`; `handleConstraintViolation` does the same for `@RequestParam`/`@PathVariable` violations.

**Q4. What's the difference between `@Valid` and `@Validated` as used here?**
`@Valid` (on `@RequestBody`) triggers cascade validation of the DTO; `@Validated` (class-level on `AdminBookingController`, and on config records) enables method-parameter constraint validation and groups.

---

## 1.8 JWT / jjwt (0.12.6)

**Q1. Which JWT library and modules are used?**
`io.jsonwebtoken:jjwt-api`, `jjwt-impl` (runtime), `jjwt-jackson` (runtime), all version **0.12.6** (`<jjwt.version>` in `pom.xml`).

**Q2. How are tokens signed and what claims are included?**
`JwtTokenProvider` signs HS256 with a Base64-decoded 256-bit secret from `JWT_SECRET`, embedding a `type` claim (`ADMIN`/`USER`), plus `role`/`mobile`, and an `issuer` (`maturfpark`, from `JwtProperties.issuer`).

**Q3. How are admin vs customer tokens distinguished at request time?**
`JwtAuthFilter` parses the bearer token and, based on the `type` claim, builds either an admin authentication (`ROLE_ADMIN` + role) or a user authentication (`ROLE_USER`).

**Q4. How is the secret configured across environments?**
`app.security.jwt.secret` = `${JWT_SECRET:}` in base; dev provides a fallback Base64 secret so `mvn spring-boot:run` works with zero setup; prod has **no** default, and `JwtProperties` `@NotBlank` fails startup if unset.

---

## 1.9 PostgreSQL 16

**Q1. Why PostgreSQL specifically (not a generic RDBMS)?**
The schema depends on Postgres-only features (documented in the `pom.xml` Testcontainers comment): a **partial unique index** (`uq_slot_res_active`), `jsonb`, `TIMESTAMPTZ`, `bytea`, and regex `CHECK` constraints (e.g. `users.mobile_number ~ '^[6-9][0-9]{9}$'`).

**Q2. How is Postgres provisioned/connected?**
Datasource in `application.yml` (`jdbc:postgresql://...`, driver `org.postgresql.Driver`); `postgres:16-alpine` in `docker/docker-compose.yml`. The driver is `runtime` scope in `pom.xml`.

**Q3. How is the connection pool tuned?**
HikariCP (Boot default) is tuned only in `application-prod.yml`: `spring.datasource.hikari.maximum-pool-size: ${DB_POOL_MAX:20}` and `minimum-idle: ${DB_POOL_MIN:5}`.

**Q4. How are images stored in Postgres here?**
As `bytea` in `media_assets.data` (see V20). The entity `MediaAsset` maps it as a plain `byte[]` with `columnDefinition = "bytea"` and explicitly **not** `@Lob` (a comment notes `@Lob` would create a large-object OID and fail in auto-commit mode).

---

## 1.10 Flyway (overview — full detail in §2)

**Q1. What role does Flyway play in this project?**
It owns the schema. `spring.flyway.enabled: true`, `locations: classpath:db/migration`, with 25 versioned scripts `V1`–`V25`. Hibernate is `ddl-auto=validate`, so the DB is built and evolved solely by Flyway.

**Q2. Which Flyway artifacts are on the classpath?**
`flyway-core` and `flyway-database-postgresql` (the latter enables Postgres-specific DDL support), both Boot-managed in `pom.xml`.

---

## 1.11 Maven + frontend-maven-plugin

**Q1. How is the build orchestrated?**
Maven with three plugins in `pom.xml`: `spring-boot-maven-plugin` (fat jar, excludes Lombok), `frontend-maven-plugin` **1.15.1** (builds the React app), and `maven-resources-plugin` (copies `frontend/dist` into `/static`).

**Q2. What exactly does the frontend-maven-plugin do?**
In the `generate-resources` phase it installs Node **v20.17.0** + npm, runs `npm install`, then `npm run build` with `VITE_API_BASE_URL=/api/v1` injected as an environment variable.

**Q3. Why inject `VITE_API_BASE_URL=/api/v1` at build time?**
The bundled SPA is served **same-origin** from Spring Boot static resources, so a relative API base avoids CORS entirely for the packaged app.

**Q4. How do you skip the frontend build when needed?**
Via properties `-Dfrontend.skip=true` (skip node/npm build) and `-Dfrontend.copy.skip=true` (skip copying `dist/` into static resources), both wired into the plugin `<configuration>`.

---

## 1.12 Lombok (1.18.40)

**Q1. How is Lombok used on entities?**
`@Getter @Setter @NoArgsConstructor @AllArgsConstructor @Builder` on all 18 entities (e.g. `Booking`, `Turf`, `Event`), with `@Builder.Default` on defaulted fields like `Booking.status = PENDING`.

**Q2. How does the project do dependency injection with Lombok?**
`@RequiredArgsConstructor` generates a constructor over `final` fields — constructor injection with no `@Autowired`. Used on every `@RestController`, `@Service`, and configs like `SecurityConfig`.

**Q3. How is logging generated?**
`@Slf4j` produces the `log` field — e.g. `BookingService`, `AdminSeeder`, `EventLifecycleScheduler`, `GlobalExceptionHandler`.

**Q4. Is Lombok shipped at runtime?**
No — it's `<optional>true</optional>` and the `spring-boot-maven-plugin` `<excludes>` Lombok from the fat jar (compile-time only).

---

## 1.13 Testcontainers

**Q1. Why does the project use Testcontainers instead of H2?**
Because the schema uses Postgres-only features (partial unique index, `jsonb`, `TIMESTAMPTZ`, regex CHECK) that H2 can't emulate — the `pom.xml` comment states repository/integration tests run against a **real PostgreSQL**.

**Q2. Which Testcontainers dependencies are declared?**
`spring-boot-testcontainers`, `org.testcontainers:junit-jupiter`, and `org.testcontainers:postgresql` (all `test` scope, versions from the Boot BOM).

**Q3. What's the runtime prerequisite for these tests?**
Docker must be running (noted in the `pom.xml` comment) since Testcontainers spins up a real Postgres container.

**Q4. What layers are covered by tests?**
Services (unit), repositories (integration with Testcontainers), controllers (web slice), plus `JwtTokenProviderTest` for token signing/verification.

---

## 1.14 Docker

**Q1. How is the app containerized?**
`docker/docker-compose.yml` defines `db` (`postgres:16-alpine`), `backend`, and `frontend`; `Dockerfile.backend` is a multi-stage Maven→JRE build; `Dockerfile.frontend` builds with Node then serves `dist/` via `nginx:1.27`.

**Q2. How does compose handle DB readiness?**
The backend uses `depends_on: condition: service_healthy` against a `pg_isready` healthcheck on the `db` service.

**Q3. How does the backend run in Docker?**
With `SPRING_PROFILES_ACTIVE=prod` and required env vars (`JWT_SECRET`, `DB_*`), matching the no-default hardening in `application-prod.yml`.

---

## 1.15 React 18

**Q1. How is the React app structured?**
`frontend/src` with `main.jsx` mounting `<App/>` inside nested context providers; pages under `pages/`, reusable UI under `components/`. React **18.3.1** per `package.json`.

**Q2. How is global state managed (no Redux)?**
Via the React Context API — `context/AuthContext.jsx`, `ThemeContext`, `ToastContext`, `BookingContext` — plus custom hooks like `hooks/useActiveEvents.js`.

**Q3. How is auth state persisted across reloads?**
The JWT + user info live in `localStorage` (see `lib/api.js` `getToken/setToken` with key `ssa_admin_token`) and are rehydrated on load by `AuthContext`.

**Q4. Is TypeScript used?**
No — plain JavaScript/JSX. Tailwind `content` globs target `{js,jsx}` only; there is no `tsconfig`.

---

## 1.16 Vite 5

**Q1. Why Vite as the build tool?**
Fast HMR dev server and optimized Rollup production bundles. Vite **5.4.11** with `@vitejs/plugin-react` 4.3.3 (`package.json`); scripts `dev`, `build`, `preview`.

**Q2. How does the frontend learn the API base URL?**
`import.meta.env.VITE_API_BASE_URL`, read in `lib/api.js` (`const BASE_URL = import.meta.env.VITE_API_BASE_URL || 'http://localhost:8080/api/v1'`); the Maven build injects `/api/v1` for the bundled app.

**Q3. How is Vite invoked in the packaged build?**
The `frontend-maven-plugin` runs `npm run build` (which runs `vite build`) during Maven `generate-resources`.

---

## 1.17 Tailwind CSS

**Q1. How is Tailwind configured?**
`tailwind.config.js` with `darkMode: 'class'`, a custom brand palette, fonts, keyframes/animations, and `content` globs `./src/**/*.{js,jsx}`; `postcss.config.js` wires Tailwind + Autoprefixer. Tailwind **3.4.15**.

**Q2. How is dark mode implemented?**
`darkMode: 'class'` toggled by `context/ThemeContext.jsx` / `components/ThemeToggle.jsx`, which add/remove a class on the root element.

**Q3. How is the CSS bundle kept small?**
Tailwind purges unused utilities at build time based on the `content` globs.

---

## 1.18 React Router

**Q1. How is routing set up?**
`react-router-dom` **6.27.0**; `BrowserRouter` wraps the app in `main.jsx`, and `App.jsx` defines public routes plus a separate `/admin/**` shell.

**Q2. How are protected routes enforced client-side?**
Wrapper components `RequireAuth` / `RequireAdmin` redirect unauthenticated/unauthorized users.

**Q3. How do refreshes on client routes survive in production?**
Server-side `SpaForwardingController` forwards known client-router paths to `index.html`.

---

## 1.19 recharts

**Q1. Where is recharts used?**
recharts **2.13.3** powers the admin dashboard analytics in `pages/admin/Dashboard.jsx`, fed by `GET /api/v1/admin/dashboard/stats` (backed by `DashboardService`).

**Q2. Why recharts over a lower-level charting lib?**
It provides declarative, composable React chart components that map cleanly onto the dashboard stats payload.

---

## 1.20 lucide-react

**Q1. How is lucide-react used?**
lucide-react **0.456.0** supplies tree-shakeable SVG icons as React components throughout `components/` and `pages/` (navbar, admin layout, buttons).

**Q2. Why an icon library instead of raw SVGs?**
Consistency, tree-shaking (only imported icons bundle), and easy sizing/coloring as props.

---

## 1.21 Custom `apiFetch` / native fetch (no Axios)

**Q1. How does the frontend talk to the backend?**
Through a thin wrapper around the native `fetch` API in `frontend/src/lib/api.js` — `apiFetch(path, {...})` for JSON and `apiUpload(path, formData, {...})` for multipart. No Axios dependency exists.

**Q2. How does `apiFetch` attach auth?**
It builds an `Authorization: Bearer <token>` header from an explicit `token` (e.g. the customer JWT) or, when `auth: true`, the stored admin token from `localStorage`.

**Q3. How does it handle RFC 7807 error responses?**
On a non-OK response it reads the JSON body and throws a custom `ApiError(message, status, code)`, using the backend's `detail`/`title`/`code` fields (which come from `GlobalExceptionHandler`'s `ProblemDetail`).

**Q4. Why does `apiUpload` not set a JSON `Content-Type`?**
For `FormData`, the browser must set the `multipart/form-data` boundary itself; a manual `Content-Type` would break parsing — a comment in `api.js` calls this out explicitly.

---

# 2. Flyway

> All migrations live in `backend/src/main/resources/db/migration/`, named `V<n>__<description>.sql`, `V1`–`V25`.

**Q1. What is Flyway responsible for in MA Turf Park?**
It is the single source of truth for the database schema and seed reference data. Config in `application.yml`: `spring.flyway.enabled: true`, `locations: classpath:db/migration`, `baseline-on-migrate: true`. Hibernate never mutates the schema (`ddl-auto=validate`).

**Q2. How does Flyway interact with Hibernate's `ddl-auto=validate`?**
Flyway runs first at startup and applies pending `V__` scripts; then Hibernate validates that the entity mappings match the now-migrated schema. If an entity and its table disagree, startup fails — catching drift early.

**Q3. What is the naming convention and why does order matter?**
`V<version>__<snake_case_description>.sql` (double underscore). Flyway applies them in ascending version order exactly once each, recording a checksum in its history table so scripts can't be silently edited after being applied.

**Q4. What does the `V1`–`V25` progression look like at a high level?**
`V1`–`V13` create the core schema (turfs, images, arena settings, pricing, admins, bookings, slot reservations/blocks, status history, notifications, contact, audit, facilities); `V14` seeds reference data; `V15`–`V16` add customer `users` and `otp_verifications`; `V17`–`V19`/`V21`/`V24`/`V25` are incremental ALTERs; `V20`/`V22`/`V23` add media, events, and gallery.

**Q5. What kind of seed data does `V14` insert?**
`V14__seed_reference_data.sql` inserts the singleton `arena_settings` row (with `ON CONFLICT (id) DO NOTHING`), the three turfs (`football-5s`, `football-7s`, `cricket-box`) with `jsonb` highlights, their gallery images (via a `VALUES ... JOIN`), global weekday/weekend pricing rules, and five facilities.

**Q6. How was a purely additive schema change added (example: `V24`)?**
`V24__add_user_profile_image.sql` runs `ALTER TABLE users ADD COLUMN profile_image_id BIGINT` and adds `fk_users_profile_image` referencing `media_assets(id)`. The matching entity field `User.profileImageId` is a plain `Long`.

**Q7. How was a CHECK-constraint change handled (example: `V25`)?**
`V25__add_mobile_change_otp_purpose.sql` drops and recreates the check: `ALTER TABLE otp_verifications DROP CONSTRAINT ck_otp_purpose;` then re-adds it with `CHECK (purpose IN ('REGISTRATION','PASSWORD_RESET','MOBILE_CHANGE'))`. This pattern (drop + re-add) is how enum-like CHECKs are widened; `V18` widened `ck_bookings_status` the same way.

**Q8. Why does `V19` clean data before adding a foreign key?**
`bookings.customer_id` predates the `users` table (bookings = V6, users = V15), so it had no FK. `V19__add_bookings_customer_fk.sql` first NULLs out orphan `customer_id` values (`NOT EXISTS` in `users`) so the subsequent `ADD CONSTRAINT fk_bookings_customer` won't fail — while still allowing NULL for genuine guest bookings.

**Q9. How does `baseline-on-migrate` differ across profiles and why?**
Base/dev set `baseline-on-migrate: true` (Flyway can adopt a pre-existing DB as a baseline for convenience); `application-prod.yml` sets `baseline-on-migrate: false` so production never silently baselines an unexpected schema.

**Q10. Why is `flyway-database-postgresql` a separate dependency?**
Flyway 10+ splits database-specific support into modules; `flyway-database-postgresql` enables the Postgres DDL these migrations rely on (partial unique index in V7, `jsonb`, `bytea`, `TIMESTAMPTZ`, regex CHECK in V15).

**Q11. If you needed a new column tomorrow, what's the exact procedure here?**
Add `V26__<description>.sql` with the DDL, add/adjust the matching field+annotation on the entity, and restart — Flyway applies V26 once, then Hibernate validation confirms the mapping. Never edit an already-applied script (checksum mismatch).

**Q12. Where is Flyway logging configured?**
`logging.level.org.flywaydb: INFO` in `application.yml` (and prod), so applied migrations are visible in startup logs.

---

# 3. Database tables

> 19 tables created by `V1`–`V25`. FKs are modeled in entities as plain `Long` fields (not JPA associations) by design.

**Q1. What is the `turfs` table and its notable columns?**
The catalog of playable arenas (`V1`). Key columns: `slug` (unique, `uq_turfs_slug`), `name`, `sport`, `highlights` (`JSONB`), `rating`/`review_count`, `active`, `sort_order`, and `created_at/updated_at` (`TIMESTAMPTZ`). Indexed by `(active, sort_order)`. Entity: `Turf`.

**Q2. How does `Turf.highlights` map to `JSONB`?**
`@JdbcTypeCode(SqlTypes.JSON) @Column(columnDefinition = "jsonb") private List<String> highlights` — Hibernate serializes the list to the Postgres `jsonb` column. Seeded in `V14` as `'["Shock-pad turf",...]'::jsonb`.

**Q3. What is `turf_images`?**
Gallery images per turf (`V2`), with `turf_id` FK (`ON DELETE CASCADE`), `image_url`, `alt_text`, `sort_order`, `is_hero`. Entity `TurfImage` stores `turfId` as a `Long`.

**Q4. Why is `arena_settings` a singleton table?**
It holds site-wide config (`V3`): `id SMALLINT PRIMARY KEY DEFAULT 1` with `CHECK (id = 1)` enforcing exactly one row. Entity `ArenaSettings` uses `@Id private Short id;` with **no** `@GeneratedValue`, and `V14` inserts the single row.

**Q5. What does `pricing_rules` model?**
Hourly rates (`V4`) by `rule_type` (`WEEKDAY`/`WEEKEND`/`DATE_OVERRIDE`, enforced by `ck_pricing_rules_type`), optional `turf_id` (NULL = global), `effective_date`, `hourly_rate`, `active`, `priority`. `V14` seeds global weekday 800 / weekend 1000. Entity `PricingRule`.

**Q6. What is `admin_users` and how does it differ from `users`?**
Back-office accounts (`V5`): `username` (unique), `password_hash`, `role` (`SUPER_ADMIN`/`OPERATOR` via `ck_admin_users_role`). `users` (V15) are customers. Entities `AdminUser` and `User` are separate, and JWTs distinguish them by a `type` claim.

**Q7. Describe the `bookings` table.**
Customer bookings (`V6`): `booking_code` (unique), `turf_id` FK, nullable `customer_id`, `booking_date`, `start_slot_index`, `duration_hours`, monetary `hourly_rate`/`total_amount` (`NUMERIC(10,2)`), `status`, `payment_status`, `source`, and a `version` column. CHECKs bound `duration_hours` (1–4) and `start_slot_index` (0–15). Entity `Booking`.

**Q8. How is optimistic locking implemented on bookings?**
`bookings.version INTEGER NOT NULL DEFAULT 0` (V6) maps to `Booking.version` annotated `@Version`. Hibernate increments it per update; a stale write throws `ObjectOptimisticLockingFailureException`, converted to HTTP **409** in `GlobalExceptionHandler.handleOptimisticLock`.

**Q9. What is `slot_reservations` and why is it central?**
It is the canonical "this slot is taken" ledger (`V7`): `turf_id`, `slot_date`, `slot_index`, `source_type` (`BOOKING`/`MANUAL_BLOCK`/`TOURNAMENT`), `source_id`, `status` (`ACTIVE`/`RELEASED`). Every hold — from a booking, an admin block, or a published event — becomes a row here. Entity `SlotReservation`.

**Q10. How does the schema prevent double-booking?**
A **partial unique index**: `CREATE UNIQUE INDEX uq_slot_res_active ON slot_reservations (turf_id, slot_date, slot_index) WHERE status = 'ACTIVE';`. Only one ACTIVE reservation can exist per turf/date/slot; a concurrent second insert violates it and Postgres rejects it. Released rows are excluded from the constraint, so a freed slot can be rebooked.

**Q11. How does a unique-index violation surface to the API?**
As a `DataIntegrityViolationException`, handled by `GlobalExceptionHandler.handleDataIntegrityViolation` → HTTP **409** `DATA_CONFLICT` ("The request conflicts with existing data").

**Q12. What is `slot_blocks`?**
Admin manual blocks (`V8`): `turf_id`, `block_date`, `start_slot_index`, `duration_hours`, `reason`, `notes`, `created_by` FK→`admin_users`, `active`, `released_at`. `V21` added `custom_reason` for free-text when the category is "Other". A block also creates `slot_reservations` rows with `source_type='MANUAL_BLOCK'`. Entity `SlotBlock`.

**Q13. What is `booking_status_history` for?**
An audit trail of status transitions (`V9`): `booking_id` FK (`ON DELETE CASCADE`), `from_status`, `to_status`, `changed_by` FK→`admin_users`, `changed_at`, `reason`. Entity `BookingStatusHistory`.

**Q14. What does `notification_logs` capture?**
Outbound WhatsApp messages (`V10`): optional `booking_id` (FK `ON DELETE SET NULL`), `channel` (`WHATSAPP`), `recipient`, `message_body`, `delivery_type` (`DEEP_LINK`/`API`), `status` (`PENDING`/`SENT`/`FAILED`), `external_ref`. Entity `NotificationLog`.

**Q15. What is `contact_inquiries`?**
Public "contact us" submissions (`V11`): `name`, optional `mobile`/`email`, `message`, `status` (`NEW`/`READ`/`CLOSED`). Written by the public `POST /api/v1/contact` endpoint. Entity `ContactInquiry`.

**Q16. Describe `audit_logs` and its JSONB usage.**
Generic admin action audit (`V12`): `admin_user_id` FK, `action`, `entity_type`, `entity_id`, and `payload JSONB`. Entity `AuditLog` maps `payload` as `Map<String,Object>` with `@JdbcTypeCode(SqlTypes.JSON)`.

**Q17. What is `facilities`?**
Amenity list shown on the site (`V13`): `name`, `description`, `icon_key` (a lucide icon key), `sort_order`, `active`. Seeded in `V14` (Flood Lights, Ample Parking, etc.). Entity `Facility`.

**Q18. Describe the `users` (customers) table and its constraints.**
Self-service customer accounts (`V15`): `full_name`, unique `email` (made nullable in `V17`), unique `mobile_number` with regex `CHECK (mobile_number ~ '^[6-9][0-9]{9}$')`, `password_hash`, `is_mobile_verified` (default FALSE), `active`. `V24` added `profile_image_id` FK→`media_assets`. Entity `User`.

**Q19. Why did `V17` drop `NOT NULL` on `users.email`?**
Registration moved to mobile + WhatsApp OTP as the identity, so email is no longer collected at sign-up. `V17` runs `ALTER TABLE users ALTER COLUMN email DROP NOT NULL`; the unique constraint stays (Postgres treats multiple NULLs as distinct).

**Q20. What is `otp_verifications`?**
One-time passwords over WhatsApp (`V16`): `mobile_number`, `otp_code` (a **BCrypt hash**, never plaintext), `purpose`, `attempts`, `expires_at`, `used`. Entity `OtpVerification` has a `@Transient isExpired()` helper. `V25` widened `purpose` to include `MOBILE_CHANGE`.

**Q21. How are OTP TTL and max-attempts enforced?**
`expires_at` enforces the 5-minute TTL and `attempts` tracks failed tries (max 3). The policy values come from `app.otp.*` in `application.yml`, and `OtpService.verify` runs with `@Transactional(propagation = REQUIRES_NEW)` so attempt increments persist even when verification fails.

**Q22. What is `media_assets` and how is binary data stored?**
Binary image storage in Postgres (`V20`): `content_type`, `file_name`, `byte_size`, `data BYTEA`, `created_by` FK. Chosen so uploads survive redeploys on ephemeral hosts. Entity `MediaAsset` maps `data` as `byte[]` with `columnDefinition = "bytea"` (explicitly not `@Lob`).

**Q23. Describe `events` and its optional slot-blocking columns.**
Tournaments/events (`V22`): `title`, `description`, `poster_media_id`/`banner_media_id` FKs→`media_assets`, `event_date`, `display_from`/`display_until`, `registration_link`, `status` (`DRAFT`/`PUBLISHED`/`EXPIRED`), and optional `block_turf_slug`/`block_start_slot`/`block_end_slot` so a published event can auto-reserve slots (`source_type='TOURNAMENT'`). Entity `Event`.

**Q24. What is `event_display_locations` and how is it mapped?**
A child table (`V22`) of where an event surfaces, with composite PK `(event_id, location)` and FK `ON DELETE CASCADE`. It's mapped as a JPA **element collection** on `Event.displayLocations`: `@ElementCollection(fetch = EAGER) @CollectionTable(name="event_display_locations", joinColumns=@JoinColumn(name="event_id")) @Column(name="location") @Enumerated(EnumType.STRING) Set<EventDisplayLocation>`.

**Q25. What is `gallery_images` and how does it relate to events?**
Admin-managed gallery (`V23`): `media_id` FK→`media_assets`, `caption`, `sort_order`, `source` (`MANUAL`/`EVENT`), optional `event_id` FK (`ON DELETE CASCADE`), `active`. MANUAL rows point at an uploaded asset; the public gallery also auto-includes published event images. Entity `GalleryImage`.

**Q26. Why do entities model foreign keys as plain `Long` fields instead of `@ManyToOne`?**
By design: e.g. `Booking.turfId`, `Booking.customerId`, `Event.posterMediaId`, `SlotBlock.createdBy` are `Long`. This avoids lazy-proxy pitfalls with `open-in-view=false`, prevents accidental N+1, and keeps relationship resolution explicit via repository calls. The DB still enforces the FKs (e.g. `fk_bookings_turf`).

**Q27. Which tables use `JSONB`, and via which entity fields?**
`turfs.highlights` (`Turf.highlights : List<String>`) and `audit_logs.payload` (`AuditLog.payload : Map<String,Object>`) — both mapped with `@JdbcTypeCode(SqlTypes.JSON)`.

**Q28. Which enum-like columns are guarded by CHECK constraints and mapped as `EnumType.STRING`?**
Examples: `bookings.status`/`payment_status`/`source`, `pricing_rules.rule_type`, `admin_users.role`, `slot_reservations.source_type`/`status`, `otp_verifications.purpose`, `events.status`, `gallery_images.source`, `contact_inquiries.status`, `notification_logs.channel`/`delivery_type`/`status`. The Java enums are always stored as their name (`@Enumerated(EnumType.STRING)`), keeping DB CHECKs and Java in sync.

**Q29. How do bookings, slot blocks, and events all funnel into one availability model?**
Each writes an `ACTIVE` row into `slot_reservations` (`source_type` = `BOOKING` / `MANUAL_BLOCK` / `TOURNAMENT`), and the partial unique index `uq_slot_res_active` guarantees a single active hold per turf/date/slot across all three sources.

---

# 4. Annotations used in the project

> One Q&A per annotation **actually used**, citing the real class. Requested-but-unused annotations (`@ManyToMany`, `@ManyToOne`/`@OneToMany`/`@OneToOne`, `@Autowired`, `@Value`, `@CrossOrigin`, `@PostConstruct`, plain `@ControllerAdvice`) are intentionally omitted — see `14-Spring-Boot-Annotations.md §10`.

## 4.1 Bootstrap & scheduling

**@SpringBootApplication** — *Where/why?* On `MaTurfParkApplication`; the single bootstrap annotation bundling `@Configuration` + `@EnableAutoConfiguration` + `@ComponentScan`, launched via `SpringApplication.run(MaTurfParkApplication.class, args)`.

**@EnableScheduling** — *Where/why?* On `MaTurfParkApplication`, alongside `@SpringBootApplication`; it activates Spring's scheduler so `@Scheduled` methods actually fire.

**@Scheduled** — *Where/why?* On `EventLifecycleScheduler.expireOverdueEvents()`: `@Scheduled(cron = "0 5 0 * * *", zone = "Asia/Kolkata")` runs just after midnight IST to expire events past their display window (and release TOURNAMENT slot holds).

## 4.2 Stereotypes & beans

**@RestController** — *Where/why?* On every API controller (e.g. `BookingController`, `AdminEventController`); `@Controller` + `@ResponseBody`, so handlers return JSON, not view names.

**@Service** — *Where/why?* On the business layer (e.g. `BookingService`, `OtpService`, `EventService`, `MediaService`); marks injectable business beans.

**@Component** — *Where/why?* On beans that aren't controllers/services/repos — `AdminSeeder` (a `CommandLineRunner`) and `EventLifecycleScheduler`.

**@Configuration** — *Where/why?* On `SecurityConfig`, `RequestLoggingConfig` (and other config classes); declares `@Bean` factory methods.

**@Bean** — *Where/why?* In `SecurityConfig` for third-party types you can't annotate: `passwordEncoder()` (`BCryptPasswordEncoder`), `filterChain(...)` (`SecurityFilterChain`), `corsConfigurationSource()`, and the disabled `jwtAuthFilterRegistration(...)`.

## 4.3 Lombok

**@RequiredArgsConstructor** — *Where/why?* On controllers, services, and `SecurityConfig`; generates a constructor over `final` fields — the project's constructor-injection mechanism (no `@Autowired`).

**@Getter / @Setter** — *Where/why?* On all entities (e.g. `Turf`, `Booking`); generate accessors/mutators without `@Data` (avoids risky `equals/hashCode/toString` on entities).

**@NoArgsConstructor** — *Where/why?* On every entity; JPA/Hibernate requires a no-arg constructor to instantiate rows.

**@AllArgsConstructor** — *Where/why?* On every entity; pairs with `@Builder` to provide the all-field constructor it uses.

**@Builder** — *Where/why?* On entities and used at call sites like `AdminSeeder` (`AdminUser.builder().username(...)....build()`).

**@Builder.Default** — *Where/why?* On defaulted entity fields — `Booking.status = PENDING`, `Turf.active = true`, `OtpVerification.attempts = 0` — so builder-created objects keep the field initializer instead of null.

**@Slf4j** — *Where/why?* On `BookingService`, `AdminSeeder`, `EventLifecycleScheduler`, `GlobalExceptionHandler`; generates the SLF4J `log` field.

## 4.4 JPA / Hibernate persistence

**@Entity** — *Where/why?* On all 18 entity classes (e.g. `Booking`); marks a persistent JPA type.

**@Table** — *Where/why?* Names the mapped table — `@Table(name = "bookings")` on `Booking`, `@Table(name = "otp_verifications")` on `OtpVerification`.

**@Id** — *Where/why?* Marks the PK — `Long id` in most entities; notably `Short id` in `ArenaSettings` (the singleton).

**@GeneratedValue** — *Where/why?* `@GeneratedValue(strategy = GenerationType.IDENTITY)` on `Booking`/`Turf`/`User` etc., mapping to Postgres `BIGSERIAL`. Deliberately **absent** on `ArenaSettings` (fixed id = 1).

**@Column** — *Where/why?* Maps field→column with metadata — e.g. `@Column(name="booking_code", nullable=false, unique=true, length=12)` and `@Column(precision=10, scale=2)` on money fields in `Booking`; `columnDefinition="text"`/`"jsonb"`/`"bytea"` where needed.

**@Enumerated** — *Where/why?* `@Enumerated(EnumType.STRING)` on `Booking.status/paymentStatus/source`, `PricingRule.ruleType`, `SlotReservation.sourceType`, `OtpVerification.purpose`, `Event.status`, `AdminUser.role`, aligning with DB CHECKs.

**@ElementCollection** — *Where/why?* The only one is `Event.displayLocations` — a collection of enum values (not entities) stored in a side table.

**@CollectionTable** — *Where/why?* On `Event.displayLocations`, names the backing table `event_display_locations`.

**@JoinColumn** — *Where/why?* The only `@JoinColumn` is inside `Event`'s `@CollectionTable` (`name = "event_id"`); everywhere else FKs are plain `Long` fields, so no association join columns exist.

**@Version** — *Where/why?* On `Booking.version`; enables JPA optimistic locking; stale writes become HTTP 409 via `GlobalExceptionHandler`.

**@Transient** — *Where/why?* On `OtpVerification.isExpired()`; a derived helper excluded from persistence.

**@PrePersist** — *Where/why?* On `onCreate()` in `Turf`, `Booking`, `User`, `Event`, etc.; stamps `createdAt` (and `updatedAt`) before insert.

**@PreUpdate** — *Where/why?* On `onUpdate()` in `Turf`, `Booking`, `User`, `Event`; refreshes `updatedAt` before each update (entities without mutable timestamps, e.g. `SlotReservation`, only have `@PrePersist`).

**@JdbcTypeCode** (Hibernate 6) — *Where/why?* `@JdbcTypeCode(SqlTypes.JSON)` on `Turf.highlights` and `AuditLog.payload` to map Java collections to Postgres `jsonb`.

## 4.5 Spring Web (REST)

**@RequestMapping** — *Where/why?* Class-level base path — `@RequestMapping("/api/v1/bookings")` on `BookingController`, `@RequestMapping("/api/v1/admin/events")` on `AdminEventController`.

**@GetMapping** — *Where/why?* Read endpoints — `BookingController.getBooking(@PathVariable String bookingCode)`, `AdminEventController.list()/get(...)`.

**@PostMapping** — *Where/why?* Create endpoints — `BookingController.createBooking(...)`, `MediaController.upload(...)` (with `consumes = MULTIPART_FORM_DATA_VALUE`).

**@PutMapping** — *Where/why?* Full-replace updates — `AdminEventController.update(@PathVariable Long id, @Valid @RequestBody EventRequest r)`.

**@PatchMapping** — *Where/why?* Partial updates/toggles — `AdminUserController.setActive(@PathVariable Long id, @RequestParam boolean active)`.

**@DeleteMapping** — *Where/why?* Deletes — `AdminEventController.delete(@PathVariable Long id)` (with `@ResponseStatus(204)`).

**@PathVariable** — *Where/why?* Binds URI segments — `@PathVariable String bookingCode` in `BookingController`, `@PathVariable Long id` in admin controllers.

**@RequestParam** — *Where/why?* Binds query params — `AdminBookingController.search(@RequestParam(required=false) BookingStatus status, @RequestParam(defaultValue="0") @Min(0) int page, ...)`, and `MediaController.upload(@RequestParam("file") MultipartFile file)`.

**@RequestBody** — *Where/why?* Deserializes JSON — `@Valid @RequestBody CreateBookingRequest` in `BookingController`.

**@ResponseStatus** — *Where/why?* Sets success status — `@ResponseStatus(HttpStatus.CREATED)` on `BookingController.createBooking` (201), `HttpStatus.NO_CONTENT` on delete endpoints (204).

**@Valid** (Jakarta) — *Where/why?* Triggers bean validation on request DTOs — e.g. `AdminEventController.create(@Valid @RequestBody EventRequest ...)`.

**@Validated** (Spring) — *Where/why?* Class-level on `AdminBookingController` to validate `@RequestParam` constraints; also on config records like `JwtProperties`.

**@DateTimeFormat** (Spring) — *Where/why?* Parses ISO date query params — `@RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate dateFrom` in `AdminBookingController` (and availability date in `TurfController`).

**Validation constraints (@NotBlank, @Positive, @Min, @Max, @Size)** — *Where/why?* `@NotBlank secret`, `@Positive expirationSeconds` in `JwtProperties`; `@Min(0) page`, `@Max(200) size`, `@Size(max=200) reason` in `AdminBookingController`.

## 4.6 Exception handling

**@RestControllerAdvice** — *Where/why?* On `GlobalExceptionHandler`; centralizes exception handling for all `@RestController`s and returns RFC 7807 `ProblemDetail` JSON.

**@ExceptionHandler** — *Where/why?* On each handler method in `GlobalExceptionHandler` — mapping `MethodArgumentNotValidException`→400, `DataIntegrityViolationException`→409 (double-booking), `ObjectOptimisticLockingFailureException`→409, `MaxUploadSizeExceededException`→413, `AccessDeniedException`→403, plus a catch-all.

## 4.7 Transactions

**@Transactional** (Spring) — *Where/why?* On service methods — `BookingService` (writes + `readOnly = true` reads), and `OtpService.verify` uses `@Transactional(propagation = Propagation.REQUIRES_NEW)` so OTP attempt counters persist independently of the caller's transaction.

## 4.8 Configuration properties & profiles

**@ConfigurationProperties** — *Where/why?* Binds grouped external config to typed records — `JwtProperties(prefix="app.security.jwt")`, plus `OtpProperties`, `WhatsAppProperties`, `GoogleProperties`, `CorsProperties`, `AdminSeedProperties`.

**@EnableConfigurationProperties** — *Where/why?* Registers those records as beans — `SecurityConfig` (`{ JwtProperties.class, CorsProperties.class }`), `AdminSeeder` (`AdminSeedProperties.class`).

**@Profile** — *Where/why?* On `RequestLoggingConfig` (`@Profile("dev")`); the `CommonsRequestLoggingFilter` bean exists only in the dev profile.

## 4.9 Spring Security

**@EnableMethodSecurity** — *Where/why?* On `SecurityConfig`; enables method-level security support even though route-based rules in `authorizeHttpRequests(...)` do the primary authorization work.

---

# 5. Q&A count & section breakdown

| Section | Content | Q&A count |
|--------|---------|:---------:|
| **1. Technologies** | 21 subsections (Java 21, Spring Boot, Spring MVC, Spring Security, Spring Data JPA, Hibernate, Bean Validation, JWT/jjwt, PostgreSQL 16, Flyway overview, Maven + frontend-maven-plugin, Lombok, Testcontainers, Docker, React 18, Vite 5, Tailwind, React Router, recharts, lucide-react, custom `apiFetch`) | **78** |
| **2. Flyway** | Purpose, `V1`–`V25` approach, `ddl-auto=validate` interplay, naming, `V14` seed data, `V18`/`V19`/`V24`/`V25` change patterns, `baseline-on-migrate` per profile | **12** |
| **3. Database tables** | All 19 tables + double-booking partial unique index, `@Version`, JSONB, FK-as-Long, element collection, cross-source availability | **29** |
| **4. Annotations** | One Q&A entry per annotation actually used (bootstrap, stereotypes, Lombok, JPA/Hibernate, web, exception, transaction, config/profile, security) | **50** |
| **Total** | | **169** |

> Every item above is grounded in the real code: `backend/pom.xml`, `frontend/package.json`, `application*.yml`, `db/migration/V1`–`V25`, the `in.maturfpark.domain.entity` classes, and the config/security/controller/service layers. Unused technologies and annotations are deliberately excluded.
