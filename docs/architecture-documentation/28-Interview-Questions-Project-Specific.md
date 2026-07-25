# MA Turf Park — 100 Project-Specific Interview Questions & Answers

These questions are grounded in the actual MA Turf Park codebase: a **unified Spring Boot 3.3.4 (Java 21) backend** that also builds and serves a **React 18 + Vite 5 + Tailwind** SPA, backed by **PostgreSQL** with **Flyway** migrations and **stateless JWT** authentication. Answers reference the real classes, tables, and design decisions.

---

## A. Architecture, Build & Packaging

### 1. Give a high-level overview of the MA Turf Park architecture.
It is a **single-deployable full-stack app**: one Maven module (`in.maturfpark:maturf`) that builds a Spring Boot backend and, during the same build, compiles the React/Vite frontend and copies its `dist/` into the backend's `static/` resources. The backend exposes a REST API under `/api/v1/**`, and the SPA is served same-origin from the same JAR. The backend follows a layered design — **Controller → Service → Repository (Spring Data JPA) → PostgreSQL** — with DTO records, MapStruct-free hand-written mappers, and RFC 7807 error responses.

### 2. How is the frontend built and bundled into the backend?
The `pom.xml` uses the **`frontend-maven-plugin`** to install Node `v20.17.0`, run `npm install`, and `npm run build` during the `generate-resources` phase, then the **`maven-resources-plugin`** copies `frontend/dist` into `${project.build.outputDirectory}/static` at `process-classes`. The build injects `VITE_API_BASE_URL=/api/v1` so the bundled SPA calls the API relative (same-origin). Flags `-Dfrontend.skip=true` and `-Dfrontend.copy.skip=true` let you reuse an existing `dist/`.

### 3. Why serve the SPA from the Spring Boot JAR instead of a separate host?
It simplifies deployment to a **single artifact** with **no CORS in production** (same origin), one TLS cert, and one process to run. The tradeoff is that a frontend-only change requires rebuilding/redeploying the JAR, and you lose independent scaling/CDN edge-caching of static assets — acceptable for a small arena booking site.

### 4. How does client-side routing (React Router) coexist with server routes?
There is a `SpaForwardingController` that forwards non-API, non-static deep links to `index.html` so the browser can hard-refresh a route like `/booking` or `/admin/dashboard` and still get the SPA shell, which then hydrates the correct route. API calls live under `/api/v1/**` and media under `/api/v1/media/**`, so they are never confused with SPA routes.

### 5. What is the Maven coordinates / Java version / Spring Boot version of the backend?
GroupId `in.maturfpark`, artifactId `maturf`, version `1.0.0`, `finalName` `maturf`. It inherits from `spring-boot-starter-parent` **3.3.4** and targets **Java 21** (`<java.version>21</java.version>`). Lombok is pinned to 1.18.40 and jjwt to 0.12.6.

### 6. Which Spring Boot starters and key dependencies are used?
`spring-boot-starter-web`, `-data-jpa`, `-validation`, `-security`, and `-actuator`; `flyway-core` + `flyway-database-postgresql`; the PostgreSQL driver (runtime); Lombok; **jjwt** (`jjwt-api`, `jjwt-impl`, `jjwt-jackson`); and for tests `spring-boot-starter-test`, `spring-security-test`, and **Testcontainers** (`postgresql`, `junit-jupiter`).

### 7. Why does the project use Testcontainers instead of an in-memory DB like H2?
Because the schema uses **PostgreSQL-only features** — a partial unique index (`WHERE status='ACTIVE'`), `TIMESTAMPTZ`, `bytea`, and regex/`CHECK` constraints — that H2 cannot faithfully reproduce. Repository and integration tests therefore spin up a **real PostgreSQL** container (Docker required) so tests exercise the same behavior as production.

### 8. What is the package structure of the backend?
Under `in.maturfpark`: `config` (security, properties, seeders), `controller` (split into `publicapi`, `user`, `admin`), `service` (business logic), `domain.entity` / `domain.enums` / `domain.repository`, `dto` (`request`, `response`, `mapper`), `security` (JWT + principals), `exception`, `util`, and `scheduler`. This mirrors a clean layered architecture with clear separation of concerns.

### 9. How does the app handle time zones?
The business time zone is **Asia/Kolkata (IST)**. `application.yml` sets `hibernate.jdbc.time_zone: Asia/Kolkata`, timestamps are stored as `TIMESTAMPTZ`, `DateTimeUtil` centralizes "today"/IST logic, and the events scheduler cron runs in `zone = "Asia/Kolkata"`. This keeps slot times, booking windows, and expiry consistent regardless of server locale.

### 10. What does the actuator expose and how is it secured?
`spring-boot-starter-actuator` is included and `/actuator/health` is explicitly `permitAll()` in `SecurityConfig`; other actuator endpoints fall under `anyRequest().authenticated()`. Health is public so a load balancer / uptime monitor can probe liveness without a token.

### 11. Is virtual-thread support enabled, and why does it matter here?
Yes — `spring.threads.virtual.enabled: true`. On Java 21 this makes Tomcat handle each request on a **virtual thread (Project Loom)**, which is ideal for this app's **blocking I/O** style (JDBC, outbound WhatsApp/Google HTTP calls) because thread-per-request scales cheaply without moving to reactive code.

### 12. How are configuration values externalized?
Via `application.yml` with `${ENV:default}` placeholders and typed `@ConfigurationProperties` records: `JwtProperties`, `OtpProperties`, `WhatsAppProperties`, `GoogleProperties`, `CorsProperties`, `AdminSeedProperties`. Secrets (JWT secret, admin bootstrap creds, WhatsApp/Google keys) have **no defaults** and must be supplied per environment.

---

## B. Security & JWT

### 13. Describe the Spring Security configuration.
`SecurityConfig` builds a single `SecurityFilterChain`: **CSRF disabled**, CORS enabled from `CorsProperties`, **session policy STATELESS**, custom `RestAuthenticationEntryPoint` (401) and `RestAccessDeniedHandler` (403), authorization rules by path, and the `JwtAuthFilter` added **before** `UsernamePasswordAuthenticationFilter`. It is annotated `@EnableMethodSecurity` and exposes a `BCryptPasswordEncoder` bean.

### 14. What are the exact authorization rules?
```java
.requestMatchers("/api/v1/admin/auth/**").permitAll()
.requestMatchers("/api/v1/admin/**").hasRole("ADMIN")
.requestMatchers("/api/v1/auth/**").permitAll()
.requestMatchers("/api/v1/user/**").hasRole("USER")
.requestMatchers(HttpMethod.GET, "/api/v1/**").permitAll()
.requestMatchers(HttpMethod.GET, "/api/public/**").permitAll()
.requestMatchers(HttpMethod.POST, "/api/v1/bookings", "/api/v1/contact").permitAll()
.requestMatchers("/actuator/health").permitAll()
.anyRequest().authenticated()
```
So admin login and customer auth are open; admin APIs require the ADMIN role; user APIs require the USER role; all GETs and guest booking/contact POSTs are public.

### 15. Why is a guest able to create a booking (POST /api/v1/bookings is permitAll)?
The product allows **walk-up / unauthenticated bookings** — a customer can book by supplying name + mobile without logging in, and confirmation happens via a WhatsApp deep link. That is why the create-booking and contact endpoints are explicitly permitted, while managing bookings (cancel own, list "my bookings") lives under authenticated `/api/v1/user/**`.

### 16. How does the app distinguish admin tokens from customer tokens?
`JwtTokenProvider` embeds a **`type` claim** — `"ADMIN"` or `"USER"`. Admin tokens also carry `username` and `role`; user tokens carry `mobile` and `fullName`. On each request `JwtAuthFilter` reads the `type` claim and builds either an `AdminPrincipal` (authorities `ROLE_ADMIN` + `ROLE_<role>`) or a `UserPrincipal` (authority `ROLE_USER`).

### 17. Walk through the JWT generation code.
```java
Jwts.builder()
    .subject(String.valueOf(subjectId))
    .issuer(properties.issuer())            // "maturfpark"
    .claim("type", type)                    // ADMIN | USER
    .claims(extraClaims)                    // username/role or mobile/fullName
    .issuedAt(now).expiration(expiry)
    .signWith(key, Jwts.SIG.HS256)          // HMAC-SHA256
    .compact();
```
The signing key is `Keys.hmacShaKeyFor(Base64.getDecoder().decode(secret))`, i.e. a **Base64-encoded 256-bit secret**. Default expiry is `28800` seconds (**8 hours**).

### 18. How is a token validated on each request?
`JwtAuthFilter` (a `OncePerRequestFilter`) extracts the `Bearer` token, then `JwtTokenProvider.parse` verifies the signature **and requires the issuer** (`requireIssuer("maturfpark")`). On success it populates the `SecurityContextHolder` with an authentication. `ExpiredJwtException` is logged at debug and the context cleared; other `JwtException`/`IllegalArgumentException` are logged at warn and rejected — the filter never throws, it just leaves the request unauthenticated.

### 19. Why is there a `FilterRegistrationBean` that disables the JwtAuthFilter?
Because `JwtAuthFilter` is a `@Component`, Spring Boot would otherwise **auto-register it in the servlet filter chain** (running it twice — once via the security chain, once via the servlet container). The `FilterRegistrationBean` with `setEnabled(false)` suppresses that automatic registration so the filter runs **only** where `SecurityConfig` places it (before `UsernamePasswordAuthenticationFilter`).

### 20. How are 401 vs 403 handled?
Custom handlers return **RFC 7807 ProblemDetail** JSON: `RestAuthenticationEntryPoint` handles missing/invalid authentication (401 Unauthorized), and `RestAccessDeniedHandler` handles an authenticated user lacking the role (403 Forbidden). This keeps error shapes consistent with the rest of the API instead of Spring's default HTML pages.

### 21. How is CORS configured and why origin *patterns*?
`corsConfigurationSource()` uses `setAllowedOriginPatterns(...)` (not exact origins) parsed from `CorsProperties.allowedOrigins` (default `http://localhost:5173`). Patterns let a single dev entry like `http://localhost:*` cover whichever port Vite picks (5173/5174/…), and `allowCredentials(true)` is set. Methods allowed: GET/POST/PATCH/PUT/DELETE/OPTIONS; all headers.

### 22. Why is CSRF disabled?
The API is **stateless and token-based** (JWT in the `Authorization` header, not cookies). CSRF protection defends cookie/session-based auth where the browser auto-attaches credentials; with bearer tokens there is no ambient credential to forge, so CSRF is safely disabled.

### 23. How are passwords stored?
With **BCrypt** via the `BCryptPasswordEncoder` bean. Customer passwords (`users.password_hash`), admin passwords (`admin_users.password_hash`), and even OTP codes are stored only as BCrypt hashes; plaintext is never persisted. Login compares with `passwordEncoder.matches(raw, hash)`.

### 24. What does `SecurityUtil` do?
It's a small static helper to read the current principal from the `SecurityContextHolder` — e.g. `SecurityUtil.currentAdminId()` used when recording booking status history, audit logs, and media uploads (`created_by`). It lets services attribute actions to the acting admin without threading the principal through every method signature.

### 25. Is method-level security used?
Yes — `@EnableMethodSecurity` is on `SecurityConfig`, enabling annotations like `@PreAuthorize` on controller/service methods in addition to the URL-based rules, giving defense-in-depth for role checks.

---

## C. Customer Auth & WhatsApp OTP

### 26. Describe the customer registration flow.
Two steps in `UserAuthService`. **Step 1 (`register`)**: create an *unverified* `User` (or refresh an existing unverified one), BCrypt the password, then `OtpService.generateAndSend(mobile, REGISTRATION)` and return an OTP challenge. **Step 2 (`verifyRegistrationOtp`)**: verify the code, set `mobileVerified = true`, stamp `lastLoginAt`, and return an `AuthResponse` with a JWT (auto-login).

### 27. How does the app avoid users getting "stuck" mid-registration?
`register` treats an account that exists but was **never OTP-verified** as an *in-progress signup*: it refreshes the name/password and re-sends the OTP rather than throwing "mobile already exists". Only a **fully verified** account blocks re-registration (`MOBILE_ALREADY_EXISTS`).

### 28. How are OTPs generated and stored?
`OtpService` generates a cryptographically random **6-digit** code with `SecureRandom`, invalidates any prior active OTPs for that mobile+purpose, stores the code **BCrypt-hashed** in `otp_verifications` with an `expiresAt` (TTL 300s), `attempts=0`, `used=false`, then dispatches via `WhatsAppClient`. The plaintext code is never stored.

### 29. Why does `OtpService.verify` run with `Propagation.REQUIRES_NEW`?
So the **attempt counter and `used` flag are committed in their own transaction** even if the calling flow later rolls back. This prevents an attacker from resetting their attempt budget by triggering a rollback, and keeps the "N attempts remaining" accounting durable. The verify returns a result object (not an exception) so the caller maps the error via `OtpService.ensureSuccess(...)`.

### 30. What OTP policy rules are enforced?
6-digit length, **5-minute TTL**, **max 3 attempts**, and a **60-second resend cool-down** (`OtpProperties`). Verification distinguishes `NOT_FOUND`, `EXPIRED`, `MAX_ATTEMPTS`, `INVALID` (with remaining attempts), and `SUCCESS`, each mapped to a specific `ErrorCode`.

### 31. How is the resend cool-down implemented?
`enforceResendCooldown` looks up the latest OTP for the mobile+purpose and computes `resendCooldownSeconds - elapsedSeconds`; if positive it throws `OTP_RESEND_TOO_SOON` with the remaining seconds. This throttles WhatsApp spam and brute-force attempts.

### 32. How does the app prevent user enumeration in forgot-password?
`forgotPassword` **always returns the same success message** ("if the number is registered, an OTP has been sent"), only actually sending an OTP when an active account exists. Similarly `resendOtp` for `PASSWORD_RESET` sends silently. An attacker cannot tell whether a mobile number is registered.

### 33. How does login work and what blocks it?
`login` finds an **active** user by mobile, verifies the password with BCrypt, and requires `mobileVerified = true` (else `MOBILE_NOT_VERIFIED`). Bad mobile/password both return a generic `UNAUTHORIZED` ("Invalid mobile or password") to avoid leaking which field was wrong. On success it stamps `lastLoginAt` and returns a JWT.

### 34. What is the WhatsApp integration and how does it behave when disabled?
`WhatsAppClient` targets the **Meta WhatsApp Cloud API** (`graph.facebook.com`, template-based). It is **disabled by default** (`app.whatsapp.enabled=false`), in which case the OTP/announcement is **logged instead of dispatched** — making the whole flow testable locally without live credentials.

### 35. Why is the OTP send inside the same transaction as account creation?
`generateAndSend` is `@Transactional` and runs in the caller's transaction, so if the WhatsApp dispatch fails the **entire registration rolls back** — you don't end up with an account whose activation OTP was never delivered. (Verification, by contrast, is deliberately `REQUIRES_NEW`.)

### 36. How is the first admin created?
`AdminSeeder` is a `CommandLineRunner` that, on startup, seeds a single **SUPER_ADMIN** from `app.admin.default-mobile` / `default-password` env values (BCrypt-hashed). It skips seeding if either is blank or if the username already exists, and logs a warning to change the password immediately. There is no hard-coded default credential in the repo.

### 37. What purposes does the OTP system support?
`OtpPurpose` includes `REGISTRATION`, `PASSWORD_RESET`, and (added in migration V25) `MOBILE_CHANGE` — used by the profile flow to verify a new mobile number before switching it (`ChangeMobileRequest` / `VerifyMobileChangeRequest`).

### 38. How does the profile "change mobile" flow stay safe?
`UserProfileService` issues a `MOBILE_CHANGE` OTP to the *new* number and only updates `users.mobile_number` after `VerifyMobileChangeRequest` succeeds, reusing the same `OtpService` machinery (hashed code, TTL, attempts). This guarantees the user actually controls the new number before it becomes their login identity.

---

## D. Booking, Availability & Concurrency (core domain)

### 39. Explain the slot/time model.
The arena is open **06:00–22:00**, divided into **16 one-hour slots indexed 0–15** (`SlotTimeUtil`: index 0 = 06:00 start, index 15 = 21:00 start, the last bookable start). Labels are derived (`startLabel`, `rangeLabel`), and a booking occupies `hours` consecutive indices starting at `startSlotIndex`.

### 40. How does the system guarantee no double-booking? (Key question.)
Through a **PostgreSQL partial unique index** on `slot_reservations`:
```sql
CREATE UNIQUE INDEX uq_slot_res_active
  ON slot_reservations (turf_id, slot_date, slot_index)
  WHERE status = 'ACTIVE';
```
Only one ACTIVE reservation can exist per turf/date/slot. When two requests race for the same slot, the DB rejects the second insert with a `DataIntegrityViolationException`, which `SlotReservationCoordinator` catches and turns into a friendly `SLOT_UNAVAILABLE` error. The database is the source of truth, not an application-level check.

### 41. What is `SlotReservationCoordinator` and why does it exist?
It centralizes the slot-insert logic shared by **anything that occupies slots** — bookings, manual blocks, and tournaments. It builds one `SlotReservation` per occupied index, `saveAll` + `flush`, and translates a unique-index violation into `SLOT_UNAVAILABLE`. Flushing immediately surfaces the conflict inside the current transaction instead of at commit.

### 42. Why check availability with `assertRangeAvailable` if the DB index already enforces uniqueness?
The pre-check gives a **fast, friendly validation** (correct slot labels, "already reserved" message, open-hours bounds via `fitsWindow`) for the common case, while the unique index is the **authoritative race guard** for the rare concurrent case. Belt-and-suspenders: good UX plus correctness.

### 43. Trace the `createBooking` flow end to end.
`turfService.requireActiveTurf` → `validateBookingWindow(date)` → `availabilityService.assertRangeAvailable` → `pricingService.resolveHourlyRate` and compute `total = rate * hours` → build a `Booking` (status `PENDING`, payment `UNPAID`, generated `bookingCode`) and save → `persistReservations(...)` via the coordinator → `recordHistory(null → PENDING)` → `notificationService.logBookingNotification` (returns a `wa.me` URL) → return a `BookingResponse`. The whole method is `@Transactional`.

### 44. How are the different slot occupancies distinguished?
`slot_reservations.source_type` is a `CHECK`-constrained enum: **`BOOKING`**, **`MANUAL_BLOCK`**, **`TOURNAMENT`**, with `source_id` pointing back to the owning row. `AvailabilityService` uses this to colour slots (booked vs blocked vs tournament) and to release the right reservations when a booking/event is cancelled.

### 45. How is optimistic locking used on bookings?
`Booking` has an `@Version private Integer version` column (default 0). Concurrent status updates that collide throw `ObjectOptimisticLockingFailureException`, which `GlobalExceptionHandler` maps to **409 CONCURRENT_UPDATE** ("updated by someone else, refresh and try again"). This protects the admin approve/reject flow from lost updates.

### 46. Describe the booking status state machine.
`BookingService.ALLOWED_TRANSITIONS`: `PENDING → {CONFIRMED, REJECTED, CANCELLED}`, `CONFIRMED → {CANCELLED}`, and `REJECTED`/`CANCELLED` are terminal (empty sets). `updateStatus` rejects any transition not in the map with `INVALID_STATUS_TRANSITION`. Moving to a **releasing status** (`CANCELLED`/`REJECTED`) stamps `cancelledAt` and releases the slot reservations.

### 47. How does customer self-cancellation work and what guards it?
`cancelOwnBooking(mobile, code)` verifies **ownership** (booking's `customerMobile` equals the caller's mobile → else `FORBIDDEN`), that the booking is still `PENDING`/`CONFIRMED`, and that the slot starts **more than 2 hours from now** (IST). Only then does it set `CANCELLED`, release reservations, record history, and audit — preventing last-minute no-shows.

### 48. How are slots released when a booking is cancelled/rejected?
Via `slotReservationRepository.releaseBySource(ReservationSourceType.BOOKING, bookingId)`, which flips the matching ACTIVE reservations to `RELEASED`. Because the unique index is **partial (`WHERE status='ACTIVE'`)**, released rows no longer block that slot, so it becomes bookable again immediately.

### 49. How is the booking window validated?
`validateBookingWindow` rejects **past dates** (`DATE_IN_PAST`) and dates beyond `today + arenaSettings.bookingWindowDays` (`DATE_OUT_OF_RANGE`). The window is admin-configurable via `ArenaSettings`, so the arena can open/close its booking horizon without a code change.

### 50. How is pricing resolved?
`PricingService.resolveHourlyRate(turfId, date)` computes the hourly rate (from `pricing_rules`, with weekend awareness — `DateTimeUtil.isWeekend`), and the total is `rate × hours`. Rate and total are **snapshotted onto the booking row** (`hourly_rate`, `total_amount`) so later price changes don't alter historical bookings.

### 51. How are unique booking codes generated?
`generateUniqueCode()` calls `BookingCodeGenerator.generate()` (a short human-friendly code, `VARCHAR(12)`, unique constraint `uq_bookings_code`) and retries up to `MAX_CODE_ATTEMPTS = 10` on collision, throwing `INTERNAL_ERROR` if it can't find a free code. This gives customers a shareable reference for their booking.

### 52. How does admin booking search work?
`BookingService.search` builds a **JPA `Specification<Booking>`** dynamically from optional filters (turf slug → id, status, free-text `query` across name/mobile/code with `LOWER(...) LIKE`, `dateFrom`/`dateTo`) and returns a `Page<AdminBookingResponse>` via `bookingRepository.findAll(spec, pageable)`. A turf cache avoids N+1 lookups when mapping results.

### 53. How does the availability endpoint build its response?
`getAvailability(slug, date)` loads all ACTIVE reservations, computes the set of occupied indices, separates **booked** vs **blocked** (with reason text) slots, and for each duration 1..`maxBookingHours` precomputes the list of valid **start labels** (`computeStarts`) so the frontend can offer only feasible start times. It also returns price-per-hour and whether the date is a weekend.

### 54. What is `BookingStatusHistory` for?
Every status change is appended to `booking_status_history` (from-status, to-status, `changedBy` admin id, reason, timestamp). It provides an **audit trail** for the admin UI, and the latest rejection reason is surfaced to the customer in "My Bookings" (`adminCommentFor` only returns a note for `REJECTED` bookings).

### 55. How does the app track a customer's bookings without requiring login for creation?
Bookings store `customer_mobile` (indexed) and optionally `customer_id`. `listForMobile(mobile)` returns all bookings for a mobile ordered newest-slot-first, so a logged-in user sees their history keyed by the mobile in their JWT. Migration V19 later added a `customer_id` FK to link bookings to accounts.

### 56. Why store `startSlotIndex` + `durationHours` rather than start/end timestamps?
The discrete 16-slot model makes availability math simple and index-based (`occupiedIndices`, `computeStarts`), and the `CHECK (start_slot_index BETWEEN 0 AND 15)` / `CHECK (duration_hours BETWEEN 1 AND 4)` constraints enforce validity at the DB level. Human-readable times are derived on demand by `SlotTimeUtil`.

### 57. What is the maximum booking duration and where is it enforced?
The DB enforces `duration_hours BETWEEN 1 AND 4` (`ck_bookings_duration`), and the availability logic caps start-time suggestions at `ArenaSettings.maxBookingHours`. `SlotTimeUtil.fitsWindow` additionally ensures `start + hours - 1 <= 15` so a booking never runs past the arena's closing time.

### 58. How does the manual "block slots" feature work?
Admins create a `SlotBlock` (date, slot range, a categorized `reason` plus optional free-text `customReason`), which reserves those slots with `source_type = MANUAL_BLOCK`. `AvailabilityService` shows them as **blocked** (grey) with the reason, preferring the custom text over the category. Used for maintenance, private events, etc.

---

## E. Tournaments / Events

### 59. Describe the Event/tournament lifecycle.
`Event.status` is `DRAFT → PUBLISHED → EXPIRED` (`CHECK`-constrained). `EventService.publish` sets PUBLISHED and reserves any configured slots; `unpublish` returns it to DRAFT and releases slots; the scheduler expires events past their display window. Only PUBLISHED events within `[displayFrom, displayUntil]` are visible publicly.

### 60. How can an event reserve turf slots?
An event optionally sets `blockTurfSlug`, `blockStartSlot`, `blockEndSlot`. On publish, `reserveSlots` computes `hours = end - start` and calls the shared `SlotReservationCoordinator` with `source_type = TOURNAMENT` on the `eventDate`. This means a tournament competes for the same slots as bookings, and a conflict throws a friendly error.

### 61. How is event visibility scoped across pages?
`Event.displayLocations` is an `@ElementCollection` (EAGER) of an `EventDisplayLocation` enum stored in the `event_display_locations` join table. It controls where a published event surfaces — home page, booking page, gallery, etc. — so one event can appear in multiple places or just one.

### 62. How does the app hide unpublished events from the public API?
`EventService.getActive(id)` returns the event only if it is **PUBLISHED and today is within its display window**; otherwise it throws `EVENT_NOT_FOUND`. This deliberately masks DRAFT/EXPIRED/out-of-window events as "not found" so nothing unpublished leaks via a guessed id.

### 63. How are events auto-expired?
`EventLifecycleScheduler` runs `@Scheduled(cron = "0 5 0 * * *", zone = "Asia/Kolkata")` — **00:05 IST daily** — calling `EventService.expireOverdue`, which finds PUBLISHED events past their `displayUntil`, marks them `EXPIRED`, and releases their tournament slot holds. Banners and slot holds disappear automatically with no admin action.

### 64. What happens to slot reservations when a published event's block window is edited?
`EventService.update` detects a PUBLISHED event and **re-syncs** its reservations: it `releaseReservations` then `reserveSlots` again with the new window. This keeps the `slot_reservations` rows consistent with the event's current configuration.

### 65. When are customers notified about a new tournament?
`publish` calls `notificationService.broadcastEventPublished(event)` **only on the first publish** (`!wasPublished`), avoiding re-spamming on republish. The broadcast composes a "Registration Open" WhatsApp message (title, date, optional registration link) to all active, verified users.

### 66. How is event media validated?
`EventService.validate` calls `mediaService.requireExists(posterMediaId)` / `bannerMediaId` so an event can't reference a non-existent image, and enforces that slot-block fields are provided **all-or-nothing** (turf + start + end together, with end > start). Invalid combinations throw `EVENT_INVALID_DATES`.

### 67. What foreign keys does the events table carry?
`poster_media_id` and `banner_media_id` → `media_assets(id)`, and `created_by` → `admin_users(id)`. The `event_display_locations` child table has `ON DELETE CASCADE` back to `events`, so deleting an event cleans up its location rows automatically.

---

## F. Media Storage

### 68. How and where are uploaded images stored?
As **binary `bytea` rows** in the `media_assets` table (id, content_type, file_name, byte_size, data, created_by), not on the filesystem or object storage. `MediaService.store` validates and persists the bytes; the SPA references them by URL `/api/v1/media/{id}`.

### 69. What validation does media upload enforce?
Only `image/jpeg`, `image/png`, `image/webp` are accepted (`MEDIA_UNSUPPORTED_TYPE`), empty files are rejected (`MEDIA_EMPTY`), and there's a hard **5 MB** application cap (`MEDIA_TOO_LARGE`) **independent of** the servlet multipart limit (`max-file-size 6MB`, `max-request-size 12MB` in `application.yml`). Filenames are sanitized/truncated to 255 chars.

### 70. Why guard media deletion?
`MediaService.delete` blocks (409 `MEDIA_IN_USE`) if the image is still referenced by an event poster/banner (`countByPosterMediaIdOrBannerMediaId`) or a gallery entry (`countByMediaId`). This prevents dangling references and FK violations — you must detach it from the event/gallery first.

### 71. What are the tradeoffs of storing images in Postgres as bytea?
Pros: transactional consistency with metadata, single backup, simple same-origin serving, no extra infra. Cons: bloats the DB, competes with row data for cache/IO, and doesn't scale to large media libraries or CDN edge-caching. It's a pragmatic choice for a small arena site with modest, admin-curated images.

### 72. How large can a request be and why two different limits?
Servlet limits (`6MB` file / `12MB` request) are the **outer guardrail** that rejects oversized uploads before buffering; the `MediaService` 5 MB check is the **business rule** enforced after the type check. A too-large multipart triggers `MaxUploadSizeExceededException`, mapped to **413 Payload Too Large**.

---

## G. Notifications & Contact

### 73. How does the booking WhatsApp notification work in Phase 1?
`NotificationService.logBookingNotification` builds a human message (turf, date, slot range, name, mobile, amount, booking code), URL-encodes it into a **`wa.me` deep link** to the arena's WhatsApp number, logs a `NotificationLog` row, and returns the URL. The frontend opens it so the customer confirms via chat — no server-side send needed in Phase 1.

### 74. How does an admin broadcast reach customers?
`NotificationService.broadcast(message)` loads `userRepository.findByActiveTrueAndMobileVerifiedTrue()`, sends each an announcement via `WhatsAppClient`, and logs a `NotificationLog` per recipient, returning the count. Only **active + mobile-verified** users are targeted.

### 75. What does the notification log capture?
`notification_logs` records channel (WHATSAPP), recipient, message body, delivery type (`DEEP_LINK` for booking links vs `API` for broadcasts), status, and an optional `booking_id`. It gives admins an auditable history of every message and supports the admin Notifications screen (`NotificationQueryService`).

### 76. How are contact inquiries handled?
`POST /api/v1/contact` is public (`permitAll`), handled by `ContactService` which persists a `ContactInquiry`; admins review them via `AdminContactController`. This lets prospects reach out without an account while keeping submissions in the database rather than only email.

---

## H. Admin Modules, Settings & Dashboard

### 77. What does `ArenaSettings` control?
It's a singleton-style settings row (`ArenaSettingsService.get()`) holding operational config like the WhatsApp contact number, `bookingWindowDays`, and `maxBookingHours`. Editing it through the admin Settings screen changes booking behavior at runtime without redeploying.

### 78. What powers the admin dashboard?
`DashboardService` aggregates KPIs (bookings by status/date, revenue, occupancy, recent activity) for the admin `Dashboard` page, which visualizes them with **recharts** on the frontend. It reads from the same repositories used by the booking flow.

### 79. How is admin user management structured?
`AdminUserService` + `AdminUserController` handle listing and managing `AdminUser` rows (with an `AdminRole` enum, e.g. `SUPER_ADMIN`). Admin auth is separate from customer auth — a dedicated `AdminAuthService`/`AdminAuthController` issues admin-type JWTs.

### 80. How is a general audit trail maintained?
`AuditService.record(action, entityType, entityId, details)` writes `audit_logs` rows for significant operations — booking status changes, deletes, event publish/unpublish, etc. — attributing them to the acting admin via `SecurityUtil`. It complements the more specific `booking_status_history` and `notification_logs`.

### 81. How does the app integrate live Google reviews?
`GooglePlacesService` calls the Google Places API using `GoogleProperties` (api-key, place-id). When those are unset it returns an **"unavailable" payload** so the `GoogleReviews` component gracefully falls back instead of erroring — the same defensive pattern used for WhatsApp.

### 82. How is the gallery implemented?
`GalleryImage` rows reference a `media_asset` id (or an external source via `GalleryImageSource`), managed by admins (`AdminGalleryController`/`GalleryService`) and served publicly (`GalleryController`). Deleting a media asset that a gallery entry uses is blocked, keeping references intact.

---

## I. Frontend (React / Vite / Tailwind)

### 83. How is the frontend routing split between public and admin?
`App.jsx` checks `location.pathname.startsWith('/admin')`: the **admin area** renders its own full-screen shell (`AdminLayout` with sidebar/header) with **no public Navbar/Footer/WhatsApp chrome**, while the public area renders the marketing/booking site. Admin routes are nested under a single `/admin` route guarded by `RequireAdmin`, with an index redirect to `/admin/dashboard`.

### 84. How are protected routes implemented?
Two guard components. `RequireAuth` wraps customer-only pages (`/booking`, `/dashboard`, `/my-bookings`, `/booking-history`) and redirects unauthenticated users to login. `RequireAdmin` checks `isAdmin` from `BookingContext` and redirects to `/admin/login`, preserving the intended path in router `state.from` so the user returns there after logging in.

### 85. How is customer auth state managed on the frontend?
Via a React **Context** (`AuthContext`) exposing `token`, `user`, `isAuthenticated`, and actions (`register`, `verifyOtp`, `login`, `forgotPassword`, `resetPassword`, `logout`, `updateUser`). It lazily initializes state from `localStorage` (`maturf_user_token`, `maturf_user`) and persists on every change, so a page refresh keeps the session.

### 86. Why are admin and customer tokens stored under different localStorage keys?
The customer token lives under `maturf_user_token` (in `AuthContext`) and the admin token under `ssa_admin_token` (in `lib/api.js`). Separating them lets an admin and a customer session coexist in the same browser and prevents one flow's logout from clobbering the other's token.

### 87. How does the frontend API client work?
`lib/api.js` exposes `apiFetch(path, {method, body, auth, token})`: it prefixes `BASE_URL` (`import.meta.env.VITE_API_BASE_URL` or `http://localhost:8080/api/v1`), sets JSON headers, attaches a **bearer token** (an explicit `token` wins, else the stored admin token when `auth:true`), handles `204`, and parses **RFC 7807** errors into a typed `ApiError` (message from `detail`/`title`, plus `status` and `code`).

### 88. How are file uploads done from the frontend?
`apiUpload(path, formData, ...)` deliberately **does not set `Content-Type`** so the browser adds the correct `multipart/form-data` boundary automatically; it still attaches the bearer token. This is used by the admin image-upload component to POST to the media endpoint.

### 89. How does the frontend reference backend-stored images?
Via `mediaUrl(id)` → `${BASE_URL}/media/${id}`, which resolves to the `MediaController` streaming the `bytea` bytes with the stored content type. Components just render `<img src={mediaUrl(posterMediaId)} />`.

### 90. How does `VITE_API_BASE_URL` differ between dev and prod?
In **dev**, Vite runs on `:5173` and calls the backend on `:8080` (hence CORS + the default base URL), reading the env at build/serve time via `import.meta.env`. In the **Maven prod build**, `VITE_API_BASE_URL` is set to `/api/v1` (relative), so the bundled SPA served from the JAR calls the API same-origin with no CORS.

### 91. What state-management approach does the frontend use (and not use)?
It uses **React Context + hooks** (`AuthContext`, `BookingContext`, `ThemeContext`, `ToastContext`) — no Redux/MobX/Zustand. This is appropriate for the app's modest shared state (auth, admin session, theme, toasts) and keeps the bundle small.

### 92. How is the customer OTP verification screen wired?
The `/verify-otp` route renders `Auth` with `initialView="verify"`; an `OtpInput` component collects the 6 digits, and `AuthContext.verifyOtp(mobile, otp)` calls the backend, which on success returns a JWT that `applyAuth` stores — logging the user in immediately after verifying registration.

### 93. How does the app scroll-to-top on navigation?
`App.jsx` runs a `useEffect` on `location.pathname` calling `window.scrollTo`, and there's a `ScrollToTop` component; the `<main>` also uses `key={location.pathname}` to remount and replay the `page-enter` animation on route change.

### 94. What UI toolkit / styling approach is used?
**Tailwind CSS 3.4** (utility-first, configured via `tailwind.config` + PostCSS/autoprefixer), **lucide-react** for icons, **recharts** for admin charts, and a small set of reusable primitives (`ui/Table`, `ui/Badge`, `ui/Field`, `Modal`). There is a `ThemeContext`/`ThemeToggle` for light/dark mode. No component library like MUI.

### 95. How does the frontend surface backend validation/business errors to users?
Because `apiFetch` throws an `ApiError` carrying the RFC 7807 `detail` message and machine `code`, pages catch it and show the human message via the `ToastContext`. So a `SLOT_UNAVAILABLE` or `OTP_INVALID` from the backend renders as a friendly toast with the exact reason the server provided.

---

## J. Schema, Flyway & Cross-cutting

### 96. How is the database schema managed and evolved?
With **Flyway** versioned migrations in `classpath:db/migration` (V1..V25), `baseline-on-migrate: true`, and Hibernate set to **`ddl-auto: validate`** — Hibernate never changes the schema; it only validates that entities match the Flyway-created tables. Applied migrations are immutable; changes go in a new `V{n+1}__*.sql`.

### 97. Give examples of how domain rules are enforced at the database level.
`CHECK` constraints encode invariants: booking `status IN ('PENDING','CONFIRMED','CANCELLED')`, `duration_hours BETWEEN 1 AND 4`, `start_slot_index BETWEEN 0 AND 15`; slot-reservation `source_type`/`status` enums and `slot_index BETWEEN 0 AND 15`; event `status IN ('DRAFT','PUBLISHED','EXPIRED')`. Plus unique constraints (`booking_code`, mobile), FKs, and the partial unique index for double-booking. Later migrations (V18, V21, V25) extend enums (e.g. add `REJECTED`).

### 98. Why `TIMESTAMPTZ` and `NUMERIC(10,2)` in the schema?
`TIMESTAMPTZ` stores an absolute instant with time-zone awareness, which combined with `hibernate.jdbc.time_zone=Asia/Kolkata` keeps IST semantics consistent across servers. `NUMERIC(10,2)` (mapped to `BigDecimal`) is used for `hourly_rate`/`total_amount` to avoid floating-point rounding errors in money math.

### 99. How does the app produce consistent error responses across the API?
A `@RestControllerAdvice` (`GlobalExceptionHandler`) maps everything to **RFC 7807 `ProblemDetail`** via `ProblemDetailFactory`: `ApiException` → its `ErrorCode` status/name/message; bean-validation → 400 `VALIDATION_ERROR` with field details; `DataIntegrityViolationException` → 409 `DATA_CONFLICT`; `ObjectOptimisticLockingFailureException` → 409 `CONCURRENT_UPDATE`; upload-too-large → 413; `AccessDeniedException` → 403; and a catch-all `Exception` → 500. `ErrorCode` is a single enum owning each code's HTTP status and default message.

### 100. If you had to harden or scale this app for production, what would you change?
Add **refresh tokens / token revocation** (currently 8-hour access tokens only, no rotation); move media out of Postgres to **object storage + CDN**; introduce **rate limiting** on auth/OTP/booking endpoints; add a **payment gateway** (payment_status is modeled but bookings are UNPAID); enable the real **WhatsApp Cloud API** send-path; add caching for availability reads; externalize configuration/secrets to a secret manager; and add end-to-end and load tests around the double-booking race. The partial-unique-index concurrency design, layered structure, and Flyway discipline already give a solid foundation to build on.
