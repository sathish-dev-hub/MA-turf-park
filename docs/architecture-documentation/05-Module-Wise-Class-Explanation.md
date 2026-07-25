# 05 · Module-Wise Class Explanation

> **Scope:** Every backend Java class in `backend/src/main/java/in/maturfpark` (**170 classes**), grouped by layer, documented against the actual source. Each entry lists **Purpose**, **Key methods**, **Dependencies**, **Why it was created**, and an **Interview Explanation**. A high-level summary of the frontend modules follows at the end.

### Class count by layer

| Layer | Count |
|-------|:-----:|
| Bootstrap | 1 |
| Controllers (root 3 + publicapi 7 + user 2 + admin 11) | 23 |
| Services | 24 |
| Repositories | 18 |
| Entities | 18 |
| Enums | 15 |
| DTO – request | 18 |
| DTO – response | 25 |
| DTO – mapper | 3 |
| Config | 10 |
| Security | 7 |
| Exception | 4 |
| Scheduler | 1 |
| Util | 3 |
| **Total** | **170** |

---

## 0. Bootstrap

### `MaTurfParkApplication`
- **Purpose:** Application entry point.
- **Key methods:** `main(String[])`.
- **Dependencies:** Spring Boot auto-config.
- **Why:** Standard Spring Boot launcher; `@EnableScheduling` activates the event-expiry cron.
- **Interview Explanation:** This is the single `@SpringBootApplication` bootstrap. It triggers component scanning across `in.maturfpark`, starts the embedded server, runs Flyway migrations, and — because of `@EnableScheduling` — wires up the `EventLifecycleScheduler` cron. Keeping it minimal is deliberate; all behaviour lives in the layered packages.

---

## 1. Controller Layer

Controllers are thin: they map HTTP → validated DTO → a service call, and never contain business logic. All use Lombok `@RequiredArgsConstructor` for constructor injection.

### 1.1 Public API (`controller.publicapi`)

#### `AuthController` — `/api/v1/auth`
- **Purpose:** Customer authentication (registration with WhatsApp OTP, login, password reset).
- **Key methods:** `register` (→201, `OtpChallengeResponse`), `verifyOtp` (`AuthResponse`), `resendOtp`, `login`, `forgotPassword`, `resetPassword`.
- **Dependencies:** `UserAuthService`.
- **Why:** Exposes the full mobile-first, OTP-verified auth flow as a permit-all route group.
- **Interview Explanation:** It delegates every operation to `UserAuthService`. Registration returns an OTP *challenge* rather than a token — the account is created but only activated after `verify-otp`, which returns the JWT (auto-login). `forgot-password`/`reset-password` implement OTP-based recovery. The controller adds nothing beyond `@Valid` binding and status codes.

#### `BookingController` — `/api/v1/bookings`
- **Purpose:** Public booking creation and lookup by code.
- **Key methods:** `createBooking` (→201; passes `BookingSource.WEB`), `getBooking(bookingCode)`.
- **Dependencies:** `BookingService`.
- **Why:** Anonymous visitors can book without an account; the booking code is the retrieval handle.
- **Interview Explanation:** `POST /bookings` is explicitly permit-all in `SecurityConfig`. The controller injects the `WEB` source enum so the service can distinguish channel origin, then returns a public `BookingResponse` that includes a WhatsApp deep-link for confirmation.

#### `ConfigController` — `/api/v1`
- **Purpose:** Serves arena config + slot grid and the active facilities list.
- **Key methods:** `getConfig` (`/config/slots`), `getFacilities` (`/facilities`).
- **Dependencies:** `ConfigService`, `FacilityService`.
- **Why:** The SPA needs the slot layout, timezone, currency and booking window before it can render the booking grid.
- **Interview Explanation:** It aggregates two read-only concerns behind one public prefix. The slot config is derived from `ArenaSettings` + `SlotTimeUtil`, so the front end never hardcodes opening hours.

#### `ContactController` — `/api/v1/contact`
- **Purpose:** Accepts contact/enquiry form submissions.
- **Key methods:** `submit` (→201).
- **Dependencies:** `ContactService`.
- **Why:** Lead capture from the public site (also permit-all POST).
- **Interview Explanation:** A single POST that validates the payload and persists an inquiry with status `NEW`. Deliberately public so anonymous visitors can reach out.

#### `TurfController` — `/api/v1/turfs`
- **Purpose:** Public turf catalogue + per-date availability.
- **Key methods:** `listTurfs`, `getTurf(slug)`, `getAvailability(slug, date?)` (defaults to today via `DateTimeUtil.today()`).
- **Dependencies:** `TurfService`, `AvailabilityService`.
- **Why:** Drives the home/turf-detail pages and the booking availability grid.
- **Interview Explanation:** Turfs are addressed by **slug** (not DB id) throughout the public API. Availability defaults the date server-side to IST "today" so a missing or differing client clock doesn't break the grid.

#### `EventController` — `/api/v1/events`
- **Purpose:** Public feed of active (published + in-window) tournaments/events.
- **Key methods:** `active()`, `get(id)` (only returns active events).
- **Dependencies:** `EventService`.
- **Why:** Surfaces marketing/tournament content without leaking drafts.
- **Interview Explanation:** `get(id)` calls `getActive`, which hides DRAFT/EXPIRED or out-of-window events by throwing `EVENT_NOT_FOUND` — so nothing unpublished is reachable even by guessing an id.

#### `GalleryController` — `/api/v1/gallery`
- **Purpose:** Public gallery listing.
- **Key methods:** `list()`.
- **Dependencies:** `GalleryService`.
- **Why:** Read-only public gallery combining manual images and event images.
- **Interview Explanation:** Returns the merged public gallery — active manual uploads plus poster/banner images of published events tagged for the gallery.

### 1.2 Customer API (`controller.user`, `ROLE_USER`)

#### `UserProfileController` — `/api/v1/user`
- **Purpose:** Self-service profile: view/edit name & photo, OTP-verified mobile change.
- **Key methods:** `getProfile`, `updateProfile`, `uploadImage` (multipart), `sendMobileOtp`, `verifyMobileOtp`; private `currentUserId()`.
- **Dependencies:** `UserProfileService`, `MediaService`, `SecurityUtil`, `UserPrincipal`.
- **Why:** Lets a logged-in customer manage their own account safely.
- **Interview Explanation:** The user id always comes from the JWT (`SecurityUtil.currentUser()`), never the request body — so a user can only ever touch their own profile. Photo upload returns a preview media id that is only persisted when the profile is saved. Mobile changes are two-step and OTP-verified.

#### `UserBookingController` — `/api/v1/user/bookings`
- **Purpose:** Customer's own bookings with live status + self-cancellation.
- **Key methods:** `myBookings()`, `cancel(code)`; private `requireUser()`.
- **Dependencies:** `BookingService`, `SecurityUtil`.
- **Why:** Powers the "My Bookings" live-tracking screen.
- **Interview Explanation:** Bookings are looked up by the authenticated user's mobile number. Cancellation is guarded in the service (owner check + >2h lead time). The controller only enforces authentication.

### 1.3 Cross-cutting controllers (`controller` root)

#### `MediaController`
- **Purpose:** Upload (admin) and serve (public) image assets stored as `bytea`.
- **Key methods:** `upload` (`/api/v1/admin/media`, →201), `serve(id)` (`/api/v1/media/{id}`, 30-day cache), `delete(id)` (admin, →204).
- **Dependencies:** `MediaService`.
- **Why:** Centralises image storage/serving without an external object store.
- **Interview Explanation:** Uploads are admin-secured; serving is public with long cache headers. Images live in Postgres as `bytea`, streamed back with the correct content type — simple to operate for a single-tenant arena.

#### `GooglePlacesController` — `/api/public`
- **Purpose:** Public read-only feed of live Google reviews.
- **Key methods:** `googleReviews()`.
- **Dependencies:** `GooglePlacesService`.
- **Why:** Show social proof on the site.
- **Interview Explanation:** Thin passthrough to a service that caches results for 15 minutes and never throws, so the reviews widget always renders (with a fallback when Google is unavailable).

#### `SpaForwardingController`
- **Purpose:** Forward React-Router routes to `index.html`.
- **Key methods:** `forwardToIndex()` (mapped to the known SPA paths).
- **Dependencies:** none.
- **Why:** Single-deployable: the backend serves the SPA and must not 404 on client routes.
- **Interview Explanation:** A `@Controller` (not REST) that returns `forward:/index.html` for the app's client-side routes. `/api/**` and static files with extensions aren't matched, so only navigational routes are forwarded.

### 1.4 Admin API (`controller.admin`, `ROLE_ADMIN`)

#### `AdminAuthController` — `/api/v1/admin/auth`
- **Purpose:** Admin login.
- **Key methods:** `login` → `AdminLoginResponse`.
- **Dependencies:** `AdminAuthService`.
- **Why:** Separate credential + token type for staff.
- **Interview Explanation:** Only route under `/admin/**` that is permit-all; it issues an ADMIN-typed JWT used by every other admin endpoint.

#### `AdminDashboardController` — `/api/v1/admin/dashboard`
- **Purpose:** KPI/stats for the admin dashboard.
- **Key methods:** `getStats()`.
- **Dependencies:** `DashboardService`.
- **Interview Explanation:** Returns aggregated counts, today's revenue/open slots and a weekly revenue breakdown for the recharts dashboard.

#### `AdminBookingController` — `/api/v1/admin/bookings`
- **Purpose:** Booking back-office: search, view, status change, approve/reject, delete.
- **Key methods:** `search(...)` (paged, filter by turf slug/status/query/date range), `getBooking(id)`, `updateStatus(id)`, `approve(id, reason?)`, `reject(id, reason?)`, `deleteBooking(id)` (→204).
- **Dependencies:** `BookingService`.
- **Why:** Complete operational control over the booking lifecycle.
- **Interview Explanation:** Uses `@Validated` with bean-validation on query params (page/size bounds). `turfId` is the public slug (consistent with the rest of the API). Pagination is built here (`PageRequest` + `Sort` by `createdAt` desc) and wrapped into `PagedResponse`.

#### `AdminTurfController` — `/api/v1/admin/turfs`
- **Purpose:** List all turfs (incl. inactive) for admin.
- **Key methods:** `listAll()`.
- **Dependencies:** `TurfService`.
- **Interview Explanation:** Admin needs inactive turfs too; the public controller only exposes active ones.

#### `AdminSlotBlockController` — `/api/v1/admin/slot-blocks`
- **Purpose:** Manual slot blocking (maintenance etc.).
- **Key methods:** `listBlocks()`, `createBlock` (→201), `releaseBlock(id)` (→204).
- **Dependencies:** `SlotBlockService`.
- **Interview Explanation:** Blocks reserve slots via the same reservation mechanism as bookings, so availability logic stays uniform.

#### `AdminEventController` — `/api/v1/admin/events`
- **Purpose:** Full event/tournament CRUD + publish lifecycle.
- **Key methods:** `list`, `get(id)`, `create` (→201), `update(id)`, `publish(id)`, `unpublish(id)`, `delete(id)` (→204).
- **Dependencies:** `EventService`.
- **Interview Explanation:** Publishing can broadcast a WhatsApp announcement and optionally reserve slots on the event date; the controller just routes to `EventService`.

#### `AdminGalleryController` — `/api/v1/admin/gallery`
- **Purpose:** Manage gallery images.
- **Key methods:** `list`, `add` (→201), `delete(id)` (→204).
- **Dependencies:** `GalleryService`.
- **Interview Explanation:** Adds an already-uploaded media asset to the gallery and cleans up the underlying media on delete when it's not shared.

#### `AdminNotificationController` — `/api/v1/admin/notifications`
- **Purpose:** View notification log + broadcast to customers.
- **Key methods:** `list(page,size)` (paged), `broadcast(request)`.
- **Dependencies:** `NotificationQueryService`, `NotificationService`.
- **Interview Explanation:** Separates the read model (`NotificationQueryService`) from the send action (`NotificationService`); broadcast returns the recipient count.

#### `AdminContactController` — `/api/v1/admin/contact-inquiries`
- **Purpose:** Paged listing of contact inquiries.
- **Key methods:** `list(page,size)`.
- **Dependencies:** `ContactService`.
- **Interview Explanation:** Read-only inbox for leads captured by the public contact form.

#### `AdminUserController` — `/api/v1/admin/users`
- **Purpose:** Customer management.
- **Key methods:** `list()`, `setActive(id, active)`.
- **Dependencies:** `AdminUserService`.
- **Interview Explanation:** Lets staff list customers and toggle activation (soft ban) — audited in the service.

#### `AdminSettingsController` — `/api/v1/admin/settings`
- **Purpose:** Read/update arena settings.
- **Key methods:** `get()`, `update(request)`; private `toResponse(ArenaSettings)`.
- **Dependencies:** `ArenaSettingsService`.
- **Interview Explanation:** Maps the singleton settings entity to a `SettingsResponse`. Slot window/timezone/currency are exposed read-only; only editable fields are accepted on update.

---

## 2. Service Layer (business logic)

All services are `@Service` + `@RequiredArgsConstructor`; transactional boundaries use `@Transactional` (read-only where appropriate).

### `UserAuthService`
- **Purpose:** Customer auth business rules — register, OTP verify, resend, login, forgot/reset password.
- **Key methods:** `register`, `verifyRegistrationOtp`, `resendOtp`, `login`, `forgotPassword`, `resetPassword`; private `buildAuthResponse`, `otpChallenge`.
- **Dependencies:** `UserRepository`, `OtpService`, `PasswordEncoder`, `JwtTokenProvider`, `UserMapper`.
- **Why:** Encapsulates the mobile-first, OTP-verified identity flow.
- **Interview Explanation:** Registration is idempotent for un-verified accounts (re-sends OTP instead of erroring), passwords are BCrypt-hashed, and login rejects unverified mobiles. `forgotPassword` always returns success to prevent user enumeration. Tokens are only issued after OTP success.

### `BookingService`
- **Purpose:** The core booking engine — create, retrieve, status transitions, cancellation, admin search, delete, dashboard helpers.
- **Key methods:** `createBooking`, `getByCode`, `updateStatus`, `approve`, `reject`, `cancelOwnBooking`, `listForMobile`, `deleteBooking`, `getAdminBooking`, `search`; private helpers `turfCacheFor`, `buildSpec`, `toAdminResponse`, `validateBookingWindow`, `persistReservations`, `recordHistory`, `generateUniqueCode`, `adminCommentFor`.
- **Dependencies:** `BookingRepository`, `BookingStatusHistoryRepository`, `SlotReservationRepository`, `SlotReservationCoordinator`, `TurfRepository`, `TurfService`, `AvailabilityService`, `PricingService`, `NotificationService`, `ArenaSettingsService`, `AuditService`.
- **Why:** Single owner of booking correctness (availability, pricing, state machine, slot release).
- **Interview Explanation:** It enforces a strict status state machine (`ALLOWED_TRANSITIONS`), guarantees slot integrity by delegating inserts to `SlotReservationCoordinator` (DB partial-unique index catches races), computes totals via `PricingService`, records every transition in status history, and audits admin actions. Terminal statuses (CANCELLED/REJECTED) release reserved slots. Admin search uses a JPA `Specification`, and a per-request turf cache avoids N+1 lookups.

### `AvailabilityService`
- **Purpose:** Compute per-date availability and validate booking ranges.
- **Key methods:** `getAvailability`, `assertRangeAvailable`, `bookedIndices`; private `blockedIndicesWithReason`, `computeStarts`, static `blockReasonText`.
- **Dependencies:** `SlotReservationRepository`, `SlotBlockRepository`, `TurfService`, `PricingService`, `ArenaSettingsService`.
- **Why:** Central source of truth for which slots are free.
- **Interview Explanation:** It reads active reservations (bookings + manual blocks + tournaments), labels them for the UI, and precomputes valid start times per duration up to `maxBookingHours`. `assertRangeAvailable` is the guard called before any slot is committed.

### `SlotReservationCoordinator`
- **Purpose:** Shared, race-safe slot reservation insert.
- **Key methods:** `reserve(...)`.
- **Dependencies:** `SlotReservationRepository`.
- **Why:** DRY reservation logic reused by bookings, blocks and tournaments.
- **Interview Explanation:** It builds one `SlotReservation` per occupied index and relies on the DB partial unique index (`uq_slot_res_active`); a `DataIntegrityViolationException` is translated into a friendly `SLOT_UNAVAILABLE` — this is how concurrent double-booking is prevented at the database level.

### `TurfService`
- **Purpose:** Turf catalogue + resolution by slug.
- **Key methods:** `listActive`, `listAll`, `getBySlug`, `requireActiveTurf`; private `toResponse`.
- **Dependencies:** `TurfRepository`, `TurfImageRepository`, `PricingService`, `TurfMapper`.
- **Interview Explanation:** Assembles a `TurfResponse` with images and resolved weekday/weekend rates. `requireActiveTurf` is the shared guard used by booking/availability/block/event flows.

### `PricingService`
- **Purpose:** Resolve effective hourly rate.
- **Key methods:** `resolveHourlyRate(turfId, date)`, `rateForType(turfId, type)`; private `appliesToTurf`, `appliesToDate`.
- **Dependencies:** `PricingRuleRepository`.
- **Why:** Flexible pricing (weekday/weekend/date-override, turf-specific vs global) with safe fallbacks.
- **Interview Explanation:** It filters active rules by turf and date, then picks the most specific one using a comparator (date-override > turf-specific > priority). If no rule matches it falls back to hardcoded weekday/weekend defaults, so pricing never fails.

### `OtpService`
- **Purpose:** Issue/verify WhatsApp OTPs with policy enforcement.
- **Key methods:** `generateAndSend`, `verify` (`REQUIRES_NEW`), static `ensureSuccess`, `ttlSeconds`, `resendCooldownSeconds`; private `enforceResendCooldown`, `generateCode`. Nested `OtpVerifyStatus` enum + `OtpVerifyResult` record.
- **Dependencies:** `OtpVerificationRepository`, `PasswordEncoder`, `OtpProperties`, `WhatsAppClient`.
- **Why:** Enforce 6-digit / 5-min TTL / 3-attempt / 60s-resend rules; store only hashes.
- **Interview Explanation:** OTP codes are BCrypt-hashed, never stored in plaintext. `verify` runs in its **own** transaction (`REQUIRES_NEW`) so the attempt counter persists even if the outer flow rolls back — preventing brute-force bypass. It returns a result object and lets callers map errors via the static `ensureSuccess`.

### `SlotBlockService`
- **Purpose:** Create/list/release manual slot blocks.
- **Key methods:** `createBlock`, `listActive`, `releaseBlock`; private `persistReservations`, `toResponse`.
- **Dependencies:** `SlotBlockRepository`, `SlotReservationRepository`, `SlotReservationCoordinator`, `TurfRepository`, `TurfService`, `AvailabilityService`, `AuditService`.
- **Interview Explanation:** A block validates availability, persists the block + its reservations, and is audited. Release flips `active=false`, sets `releasedAt`, and releases the underlying reservations.

### `NotificationService`
- **Purpose:** Build/send WhatsApp messages and log them.
- **Key methods:** `broadcast`, `broadcastEventPublished`, `logBookingNotification`; private `buildMessage`.
- **Dependencies:** `NotificationLogRepository`, `ArenaSettingsService`, `UserRepository`, `WhatsAppClient`.
- **Why:** Central place for outbound customer messaging.
- **Interview Explanation:** Bookings currently use a `wa.me` deep-link (Phase 1) recorded in the log; broadcasts go to all active, mobile-verified users via the WhatsApp client and are individually logged. Every send is persisted for auditability.

### `WhatsAppClient`
- **Purpose:** HTTP client for Meta WhatsApp Cloud API.
- **Key methods:** `sendOtp`, `sendAnnouncement`; private `toInternational`, `buildTemplatePayload`.
- **Dependencies:** `WhatsAppProperties`, `RestClient`.
- **Why:** Isolate the external integration and make it toggleable.
- **Interview Explanation:** When `app.whatsapp.enabled=false` (dev default) it logs the code/message instead of calling Meta, so the whole flow is testable without credentials. OTPs use a pre-approved template (Meta requires templates for business-initiated messages); failures raise `WHATSAPP_SEND_FAILED`.

### `EventService`
- **Purpose:** Event/tournament lifecycle + optional slot holds + expiry.
- **Key methods:** `create`, `update`, `publish`, `unpublish`, `delete`, `listAll`, `get`, `listActive`, `getActive`, `expireOverdue`; private `require`, `validate`, `apply`, `reserveSlots`, `releaseReservations`, `toResponse`, `mediaUrl`.
- **Dependencies:** `EventRepository`, `MediaService`, `TurfService`, `SlotReservationCoordinator`, `SlotReservationRepository`, `NotificationService`, `AuditService`.
- **Why:** Manage marketing content with a publish workflow and slot integration.
- **Interview Explanation:** Publishing reserves slots (as `TOURNAMENT` reservations) if configured, broadcasts once (only on first publish to avoid spam), and audits. `getActive` gates public visibility to the display window. `expireOverdue` (driven by the scheduler) auto-expires past events and frees their slots.

### `GalleryService`
- **Purpose:** Gallery management + merged public feed.
- **Key methods:** `add`, `listAll`, `delete`, `listPublic`; private `toResponse`.
- **Dependencies:** `GalleryImageRepository`, `EventRepository`, `MediaService`.
- **Interview Explanation:** `listPublic` merges active manual images with published-event images tagged for `GALLERY`. Deleting a gallery image also tries to delete the underlying media unless it's still referenced (swallows `MEDIA_IN_USE`).

### `MediaService`
- **Purpose:** Store/serve/validate/delete image assets.
- **Key methods:** `store`, `getAsset`, `requireExists`, `delete`; private `toResponse`, `sanitize`.
- **Dependencies:** `MediaAssetRepository`, `EventRepository`, `GalleryImageRepository`.
- **Why:** Safe binary storage with type/size guards and referential safety.
- **Interview Explanation:** Only jpeg/png/webp up to 5 MB are accepted (independent of the servlet limit). Deletion is blocked (409 `MEDIA_IN_USE`) when the image is referenced by an event or gallery entry, preventing dangling references.

### `GooglePlacesService`
- **Purpose:** Fetch + cache Google reviews.
- **Key methods:** `getReviews`; private `refresh` (synchronized), `fetchFromGoogle`, `unavailable`, `toDto`. Nested records `PlaceDetailsEnvelope`, `PlaceResult`, `PlaceReview`.
- **Dependencies:** `GoogleProperties`, `RestClient` (own instance with timeouts).
- **Why:** Provide social proof without exceeding quota or breaking the UI.
- **Interview Explanation:** Uses a 15-minute in-memory cache with double-checked locking, custom connect/read timeouts, and never throws — any failure or missing config yields an `available=false` payload that still carries the Google links.

### `ArenaSettingsService`
- **Purpose:** Manage the singleton arena settings row.
- **Key methods:** `get`, `update`; private `defaults`.
- **Dependencies:** `ArenaSettingsRepository`.
- **Interview Explanation:** Settings are a single row (`id=1`). `get` falls back to sensible defaults if unseeded; `update` only mutates editable fields (name, WhatsApp, contact info, max hours, window days).

### `UserProfileService`
- **Purpose:** Customer self-profile + mobile change.
- **Key methods:** `getProfile`, `updateProfile`, `changeMobileSendOtp`, `changeMobileVerifyOtp`; private `require`, `toResponse`.
- **Dependencies:** `UserRepository`, `BookingRepository`, `MediaService`, `OtpService`.
- **Interview Explanation:** Enriches the profile with booking stats (total/upcoming/last). Mobile change is two-step and OTP-verified, with uniqueness checks on both send and verify to avoid collisions.

### `AdminUserService`
- **Purpose:** Admin customer management.
- **Key methods:** `listAll`, `setActive`; private `toResponse`.
- **Dependencies:** `UserRepository`, `AuditService`.
- **Interview Explanation:** Lists customers newest-first and toggles activation, auditing each change with the mobile number.

### `NotificationQueryService`
- **Purpose:** Read model for notification logs.
- **Key methods:** `list(Pageable)`; private `toResponse`.
- **Dependencies:** `NotificationLogRepository`.
- **Interview Explanation:** Deliberately separated from `NotificationService` (CQRS-ish split): queries here, side-effects there.

### `FacilityService`
- **Purpose:** List active facilities.
- **Key methods:** `listActive`.
- **Dependencies:** `FacilityRepository`.
- **Interview Explanation:** Simple read service mapping facility entities to `FacilityResponse` for the marketing pages.

### `DashboardService`
- **Purpose:** Aggregate admin KPIs.
- **Key methods:** `getStats`; private `buildWeeklyRevenue`.
- **Dependencies:** `BookingRepository`, `TurfRepository`, `AvailabilityService`.
- **Why:** One call to power the whole dashboard.
- **Interview Explanation:** Computes total/confirmed/pending/cancelled counts, today's revenue and open-slot capacity, confirmed %, and a weekly revenue breakdown by day and by turf using repository aggregate projections — efficient, DB-side grouping instead of loading rows.

### `ContactService`
- **Purpose:** Submit + list contact inquiries.
- **Key methods:** `submit`, `list`; private `toResponse`, `emptyToNull`.
- **Dependencies:** `ContactInquiryRepository`.
- **Interview Explanation:** Persists inquiries with status `NEW` and exposes a paged admin listing; blank optional fields are normalised to null.

### `ConfigService`
- **Purpose:** Build the public arena config (settings + slot grid).
- **Key methods:** `getConfig`; private `buildSlots`.
- **Dependencies:** `ArenaSettingsService`.
- **Interview Explanation:** Combines settings with a `SlotTimeUtil`-generated slot list so the client renders opening hours/labels dynamically.

### `AdminAuthService`
- **Purpose:** Admin login + token issuance.
- **Key methods:** `login`.
- **Dependencies:** `AdminUserRepository`, `PasswordEncoder`, `JwtTokenProvider`.
- **Interview Explanation:** Validates active admin credentials with BCrypt, records `lastLoginAt`, and issues an ADMIN-typed JWT carrying username + role.

### `AuditService`
- **Purpose:** Write audit-log entries.
- **Key methods:** `record(action, entityType, entityId, payload)` (`REQUIRES_NEW`).
- **Dependencies:** `AuditLogRepository`, `SecurityUtil`.
- **Why:** Durable audit trail for admin actions.
- **Interview Explanation:** Runs in a new transaction so the audit record survives even if the surrounding business transaction rolls back; the acting admin id is pulled from the security context and the payload is stored as JSONB.

---

## 3. Repository Layer (`domain.repository`)

All extend `JpaRepository`; data access only, no logic. Derived query methods + a few `@Query`/`@Modifying` statements.

| Repository | Entity | Notable methods |
|-----------|--------|-----------------|
| `BookingRepository` | Booking | `findByBookingCode`, `existsByBookingCode`, `findByBookingDateAndStatusNot`, `findByCustomerMobileOrderBy…`, `countByStatus`, `aggregateDailyRevenue`/`aggregateTurfRevenue` (`@Query` projections `DailyRevenueRow`/`TurfRevenueRow`); also `JpaSpecificationExecutor` for admin search. |
| `SlotReservationRepository` | SlotReservation | `findByTurfIdAndSlotDateAndStatus`, `releaseBySource` (`@Modifying` bulk status update). |
| `SlotBlockRepository` | SlotBlock | `findByActiveTrueOrderByBlockDateDescIdDesc`, `findByTurfIdAndBlockDateAndActiveTrue`. |
| `TurfRepository` | Turf | `findBySlug`, `findBySlugAndActiveTrue`, `findByActiveTrueOrderBySortOrderAsc`, `findAllByOrderBySortOrderAsc`. |
| `TurfImageRepository` | TurfImage | `findByTurfIdOrderBySortOrderAsc`. |
| `UserRepository` | User | `findByMobileNumber`, `findByEmail`, `existsByMobileNumber`, `existsByEmail`, `findByActiveTrueAndMobileVerifiedTrue`, `findAllByOrderByCreatedAtDesc`. |
| `PricingRuleRepository` | PricingRule | `findByActiveTrue`, `findByActiveTrueAndRuleTypeAndEffectiveDate`. |
| `OtpVerificationRepository` | OtpVerification | `findFirstBy…OrderByCreatedAtDesc` (latest & latest-unused), `invalidateActive` (`@Modifying`). |
| `NotificationLogRepository` | NotificationLog | `findAllByOrderByCreatedAtDesc(Pageable)`. |
| `BookingStatusHistoryRepository` | BookingStatusHistory | `findByBookingIdOrderByChangedAtAsc`, `findTopByBookingIdOrderByChangedAtDesc`. |
| `GalleryImageRepository` | GalleryImage | `findByActiveTrueOrderBy…`, `findAllByOrderBy…`, `countByMediaId`. |
| `EventRepository` | Event | `findAllByOrderByEventDateDescIdDesc`, `countByPosterMediaIdOrBannerMediaId`, `findActive` (`@Query`), `findExpirable` (`@Query`). |
| `MediaAssetRepository` | MediaAsset | (marker — CRUD only). |
| `FacilityRepository` | Facility | `findByActiveTrueOrderBySortOrderAsc`. |
| `ContactInquiryRepository` | ContactInquiry | `findAllByOrderByCreatedAtDesc(Pageable)`. |
| `AdminUserRepository` | AdminUser | `findByUsername`, `existsByUsername`. |
| `AuditLogRepository` | AuditLog | (marker — CRUD only). |
| `ArenaSettingsRepository` | ArenaSettings (id `Short`) | (marker — CRUD only, singleton). |

- **Why (layer):** Keep all SQL/JPA access behind interfaces so services stay persistence-agnostic and testable (Testcontainers-backed).
- **Interview Explanation (layer):** These are Spring Data JPA repositories. Most needs are met by derived query methods; where set-based updates or aggregation are required (`releaseBySource`, `invalidateActive`, revenue aggregation, `findActive`) explicit JPQL is used. `BookingRepository` additionally mixes in `JpaSpecificationExecutor` to support dynamic admin filtering without hand-written query permutations, and interface-based projections (`DailyRevenueRow`/`TurfRevenueRow`) push aggregation into the database.

---

## 4. Entity Layer (`domain.entity`)

All are Lombok-annotated (`@Getter/@Setter/@Builder/@NoArgsConstructor/@AllArgsConstructor`) JPA entities with `@PrePersist`/`@PreUpdate` timestamp hooks where relevant. Enums persist as `EnumType.STRING`.

| Entity | Table | Key fields / notes |
|--------|-------|--------------------|
| `Booking` | `bookings` | `bookingCode` (unique), `turfId`, customer name/mobile, `bookingDate`, `startSlotIndex`, `durationHours`, `hourlyRate`, `totalAmount`, `status`, `paymentStatus`, `source`, `cancelledAt`, **`@Version` (optimistic locking)**. |
| `Turf` | `turfs` | `slug` (unique), name/sport/tagline/description, `highlights` (**jsonb** via `@JdbcTypeCode(JSON)`), rating/reviewCount, `heroImageUrl`, `sortOrder`, `active`. |
| `User` | `users` | `fullName`, optional unique `email`, unique `mobileNumber`, `passwordHash`, `mobileVerified`, `active`, `profileImageId`, `lastLoginAt`. |
| `SlotReservation` | `slot_reservations` | `turfId`, `slotDate`, `slotIndex`, `sourceType` (BOOKING/MANUAL_BLOCK/TOURNAMENT), `sourceId`, `status` (ACTIVE/RELEASED). Backs availability & race protection. |
| `SlotBlock` | `slot_blocks` | `turfId`, `blockDate`, `startSlotIndex`, `durationHours`, `reason`, `customReason`, `notes`, `active`, `releasedAt`. |
| `Event` | `events` | title/description, poster/banner media ids, `eventDate`, `displayFrom/Until`, `registrationLink`, `status`, block turf/start/end slot, `displayLocations` (`@ElementCollection` EAGER set). |
| `AdminUser` | `admin_users` | unique `username`, `passwordHash`, `fullName`, `role` (SUPER_ADMIN/OPERATOR), `active`, `lastLoginAt`. |
| `ArenaSettings` | `arena_settings` | Singleton (`Short id`): arena name, WhatsApp/contact info, open/close slot index, max booking hours, booking window days, timezone, currency. |
| `PricingRule` | `pricing_rules` | optional `turfId`, `ruleType`, `effectiveDate`, `hourlyRate`, `active`, `priority`. |
| `OtpVerification` | `otp_verifications` | `mobileNumber`, hashed `otpCode`, `purpose`, `attempts`, `expiresAt`, `used`; `@Transient isExpired()`. |
| `NotificationLog` | `notification_logs` | optional `bookingId`, `channel`, `recipient`, `messageBody`, `deliveryType` (DEEP_LINK/API), `status`, `externalRef`. |
| `BookingStatusHistory` | `booking_status_history` | `bookingId`, `fromStatus`, `toStatus`, `changedBy`, `changedAt`, `reason`. |
| `ContactInquiry` | `contact_inquiries` | `name`, optional mobile/email, `message`, `status` (NEW/READ/CLOSED). |
| `Facility` | `facilities` | `name`, `description`, `iconKey`, `sortOrder`, `active`. |
| `GalleryImage` | `gallery_images` | `mediaId`, `caption`, `sortOrder`, `source` (MANUAL/EVENT), optional `eventId`, `active`. |
| `MediaAsset` | `media_assets` | `contentType`, `fileName`, `byteSize`, **`byte[] data` (bytea, no `@Lob`)**, `createdBy`. |
| `TurfImage` | `turf_images` | `turfId`, `imageUrl`, `altText`, `sortOrder`, `hero`. |
| `AuditLog` | `audit_logs` | `adminUserId`, `action`, `entityType`, `entityId`, `payload` (**jsonb**). |

- **Why (layer):** Model the arena's booking domain in Postgres with strong typing, optimistic locking on bookings, and Postgres-native `jsonb`/`bytea` where it simplifies design.
- **Interview Explanation (layer):** The design separates *reservations* (slot occupancy, race-protected via a partial unique index) from *bookings* (customer-facing records) and *blocks/events* (other occupancy sources) — all funnel into `SlotReservation` so availability logic is uniform. `Booking` carries an `@Version` for optimistic concurrency. Note `MediaAsset.data` intentionally avoids `@Lob` to map to `bytea` rather than a large-object OID (which fails in auto-commit mode) — a deliberate, documented choice in the code.

---

## 5. Enum Layer (`domain.enums`)

| Enum | Values | Used by |
|------|--------|---------|
| `BookingStatus` | PENDING, CONFIRMED, REJECTED, CANCELLED | Booking state machine. |
| `BookingSource` | WEB, ADMIN, WHATSAPP | Channel origin of a booking. |
| `PaymentStatus` | UNPAID, PAID, REFUNDED | Booking payment state. |
| `ReservationStatus` | ACTIVE, RELEASED | Slot reservation lifecycle. |
| `ReservationSourceType` | BOOKING, MANUAL_BLOCK, TOURNAMENT | What holds a slot. |
| `PricingRuleType` | WEEKDAY, WEEKEND, DATE_OVERRIDE | Pricing rule matching. |
| `EventStatus` | DRAFT, PUBLISHED, EXPIRED | Event lifecycle. |
| `EventDisplayLocation` | HOME_HERO, HOME_ANNOUNCEMENT, BOOKING_PAGE, GALLERY | Where a published event surfaces. |
| `GalleryImageSource` | MANUAL, EVENT | Gallery image origin. |
| `OtpPurpose` | REGISTRATION, PASSWORD_RESET, MOBILE_CHANGE | Scopes OTP verification. |
| `NotificationChannel` | WHATSAPP | Delivery channel. |
| `NotificationDeliveryType` | DEEP_LINK, API | How a message was delivered. |
| `NotificationStatus` | PENDING, SENT, FAILED | Delivery outcome. |
| `InquiryStatus` | NEW, READ, CLOSED | Contact inquiry triage. |
| `AdminRole` | SUPER_ADMIN, OPERATOR | Admin authorisation level. |

- **Why / Interview Explanation (layer):** Enums encode the finite domain vocabularies as type-safe constants persisted as strings (readable in the DB, resilient to reordering). `OtpPurpose` in particular scopes verification so a reset code can't be replayed for registration; `ReservationSourceType` lets one reservation table serve bookings, blocks and tournaments.

---

## 6. DTO Layer (`dto`)

DTOs are Java `record`s. Requests carry Jakarta Validation constraints; responses are `@Builder` records. Mappers are static, stateless converters.

### 6.1 Request DTOs (`dto.request`)

| DTO | Purpose / key validated fields |
|-----|-------------------------------|
| `RegisterRequest` | Customer signup: `fullName` (3-120), `mobile` (Indian 10-digit regex), `password` (8-72). |
| `VerifyOtpRequest` | `mobile`, `otp` (6 digits). |
| `ResendOtpRequest` | `mobile`, `purpose` (OtpPurpose). |
| `UserLoginRequest` | `mobile`, `password`. |
| `ForgotPasswordRequest` | `mobile`. |
| `ResetPasswordRequest` | `mobile`, `otp` (6 digits), `newPassword` (8-72). |
| `ChangeMobileRequest` | `newMobile` (10 digits) — step 1 of mobile change. |
| `VerifyMobileChangeRequest` | `newMobile`, `otp` — step 2. |
| `UpdateProfileRequest` | `fullName` (3-50), optional `profileImageId`. |
| `CreateBookingRequest` | `turfId` (slug), `date` (future/present), `startSlotIndex` (0-15), `hours` (1-4), `name` (≥3), `mobile` (Indian). |
| `CreateSlotBlockRequest` | `turfId`, `date`, `startSlotIndex` (0-15), `hours` (1-4), `reason`, `customReason?`, `notes?`. |
| `UpdateBookingStatusRequest` | `status` (BookingStatus), `reason?` (≤200). |
| `EventRequest` | title, description, poster/banner media ids, eventDate, displayFrom/Until, registrationLink, displayLocations, block turf/start/end. |
| `GalleryImageRequest` | `mediaId`, `caption?`, `sortOrder?`. |
| `SettingsRequest` | arena name, WhatsApp, contacts, `maxBookingHours` (1-8), `bookingWindowDays` (1-60). |
| `BroadcastRequest` | `message` (≤1000). |
| `ContactInquiryRequest` | `name`, optional mobile/email, `message` (≤2000). |
| `AdminLoginRequest` | `username`, `password`. |

### 6.2 Response DTOs (`dto.response`)

| DTO | Purpose |
|-----|---------|
| `AuthResponse` (+ nested `UserSummary`) | Customer login/verify result: access token, expiry, user summary. |
| `AdminLoginResponse` (+ nested `AdminUserSummary`) | Admin login result. |
| `OtpChallengeResponse` | Signals an OTP was sent (message, purpose, TTL, resend countdown). |
| `MessageResponse` | Simple acknowledgement message. |
| `UserProfileResponse` | Profile + booking stats (total/upcoming/last). |
| `BookingResponse` | Public booking view (code, turf slug, time label, status, amounts, WhatsApp URL, admin comment). |
| `AdminBookingResponse` | Admin booking view incl. status history. |
| `BookingStatusHistoryResponse` | One status-change record. |
| `TurfResponse` | Turf catalogue entry (rates, gallery, hero, highlights). |
| `AvailabilityResponse` | Booked/blocked labels, available starts per duration, price, weekend flag. |
| `TimeSlotResponse` | Single slot (index + labels). |
| `PagedResponse<T>` | Generic pagination wrapper (`from(Page)`). |
| `ArenaConfigResponse` | Public arena config + slot list. |
| `SettingsResponse` | Admin settings view. |
| `DashboardStatsResponse` (+ `WeeklyRevenue`, `DayRevenue`, `TurfRevenue`) | Dashboard KPIs. |
| `SlotBlockResponse` | Manual block view. |
| `EventResponse` | Event view incl. media URLs + display locations. |
| `GalleryImageResponse` | Gallery image view. |
| `MediaResponse` | Upload metadata (id, servable URL, type, size). |
| `FacilityResponse` | Facility view (title/description/icon). |
| `ContactInquiryResponse` | Inquiry view. |
| `NotificationLogResponse` | Notification log entry. |
| `AdminUserResponse` | Customer view for admin. |
| `GoogleReviewsResponse` | Aggregated reviews + availability flag + links. |
| `GoogleReviewDTO` | Single normalised Google review. |

### 6.3 Mappers (`dto.mapper`)

| Mapper | Key methods | Purpose |
|--------|-------------|---------|
| `UserMapper` | `toSummary(User)` | User → `AuthResponse.UserSummary`. |
| `BookingMapper` | `toPublicResponse(...)` (2 overloads), `toAdminResponse(...)`; private `toHistoryResponse`, `capitalize` | Booking (+turf, +history) → public/admin responses; formats slot labels via `SlotTimeUtil` and capitalises status for the public view. |
| `TurfMapper` | `toResponse(Turf, images, weekdayRate, weekendRate)` | Turf (+images, +rates) → `TurfResponse`; derives hero image fallback. |

- **Why (layer):** Decouple the API contract from the persistence model; validate at the boundary; keep mapping logic reusable and testable.
- **Interview Explanation (layer):** Using immutable `record`s makes DTOs concise and thread-safe. Validation annotations enforce input rules declaratively (handled centrally by `GlobalExceptionHandler`). Static mappers avoid leaking entities to controllers and keep presentation concerns (label formatting, capitalisation, hero fallback, media URLs) out of the entities/services.

---

## 7. Config Layer (`config`)

| Class | Type | Purpose / key beans |
|-------|------|---------------------|
| `SecurityConfig` | `@Configuration` `@EnableMethodSecurity` | The `SecurityFilterChain`: stateless, CSRF off, CORS on, path/role authorization, JWT filter, custom entry-point/access-denied handlers; beans: `PasswordEncoder` (BCrypt), `CorsConfigurationSource`, and a `FilterRegistrationBean` that prevents double-registration of `JwtAuthFilter`. |
| `AuthConfig` | `@Configuration` | Enables `OtpProperties`/`WhatsAppProperties`/`GoogleProperties`; provides the `whatsAppRestClient` `RestClient` bean with timeouts. |
| `AdminSeeder` | `@Component` `CommandLineRunner` | Seeds the default SUPER_ADMIN on first startup (from `AdminSeedProperties`), skipping if unset or already present. |
| `RequestLoggingConfig` | `@Configuration` `@Profile("dev")` | `CommonsRequestLoggingFilter` for verbose HTTP logging in dev only. |
| `JwtProperties` | `@ConfigurationProperties("app.security.jwt")` `@Validated` | `secret`, `expirationSeconds`, `issuer`. |
| `CorsProperties` | `@ConfigurationProperties("app.cors")` `@Validated` | `allowedOrigins` (comma-separated patterns). |
| `OtpProperties` | `@ConfigurationProperties("app.otp")` | length/ttl/maxAttempts/resend cooldown (with safe defaults in the compact constructor). |
| `WhatsAppProperties` | `@ConfigurationProperties("app.whatsapp")` | Meta Cloud API config; defaults + startup validation; `messagesUrl()`. |
| `GoogleProperties` | `@ConfigurationProperties("app.google")` | `apiKey`, `placeId`; `configured()`, `writeReviewUrl()`, `reviewsUrl()`. |
| `AdminSeedProperties` | `@ConfigurationProperties("app.admin")` | `defaultMobile`, `defaultPassword`. |

- **Why / Interview Explanation (layer):** Configuration is externalised via type-safe `@ConfigurationProperties` records (validated where critical, e.g. JWT secret must be non-blank so the app fails fast on misconfiguration). `SecurityConfig` is the authorization spine — it maps URL patterns to roles and enforces stateless JWT auth. `AdminSeeder` bootstraps the first admin securely from secrets, and profile-scoped logging keeps prod logs clean.

---

## 8. Security Layer (`security`)

| Class | Purpose | Key methods |
|-------|---------|-------------|
| `JwtTokenProvider` | Create/parse signed JWTs (HS256). Distinguishes ADMIN vs USER via a `type` claim. | `generateToken` (admin), `generateUserToken`, `parse`, `expirationSeconds`; private `buildToken`. |
| `JwtAuthFilter` | `OncePerRequestFilter` that authenticates each request from the Bearer token, building the right principal + authorities. | `doFilterInternal`; private `buildAdminAuthentication`, `buildUserAuthentication`, `resolveToken`. |
| `UserPrincipal` | Immutable customer identity in the security context. | record `(id, mobileNumber, fullName)`. |
| `AdminPrincipal` | Immutable admin identity. | record `(id, username, role)`. |
| `SecurityUtil` | Static access to the current principal/id. | `currentAdmin`, `currentAdminId`, `currentUser`, `currentUserId`. |
| `RestAuthenticationEntryPoint` | Emits RFC-7807 JSON for unauthenticated requests (401). | `commence`. |
| `RestAccessDeniedHandler` | Emits RFC-7807 JSON for forbidden requests (403). | `handle`. |
| **Why (layer):** Stateless, role-aware auth that supports two distinct identity types in one filter chain, with error responses that match the API's error contract. |||
| **Interview Explanation (layer):** JWTs are HMAC-signed with an issuer check. A single `JwtAuthFilter` inspects the `type` claim to build either a `UserPrincipal` (`ROLE_USER`) or an `AdminPrincipal` (`ROLE_ADMIN` + `ROLE_<role>`), so the same chain serves customers and staff. `SecurityUtil` gives services/controllers clean access to the caller without touching Spring internals. The entry-point/access-denied handlers ensure even security-layer rejections (which never reach `@RestControllerAdvice`) return the same `ProblemDetail` shape as business errors. |||

---

## 9. Exception Layer (`exception`)

| Class | Purpose | Key methods / notes |
|-------|---------|---------------------|
| `ErrorCode` | Central catalogue of error codes → HTTP status + default message (turf/booking/slot/date/OTP/media/event/gallery/auth/etc.). | `status()`, `defaultMessage()`. |
| `ApiException` | Runtime exception carrying an `ErrorCode`. | ctors `(ErrorCode)` and `(ErrorCode, message)`. |
| `GlobalExceptionHandler` | `@RestControllerAdvice` translating exceptions into RFC-7807 `ProblemDetail`. | handlers for `ApiException`, validation (`MethodArgumentNotValid`, `ConstraintViolation`), malformed body, type mismatch, data integrity, optimistic lock, upload-too-large, access-denied, and a generic fallback. |
| `ProblemDetailFactory` | Builds a consistent `ProblemDetail` (title, type URI, `code`, `timestamp`). | static `build(status, code, detail)`. |
| **Why (layer):** One consistent, machine-readable error contract across the whole API. |||
| **Interview Explanation (layer):** Business code throws `ApiException(ErrorCode)`; the global handler converts it — and framework exceptions — into RFC-7807 problem responses via `ProblemDetailFactory`, attaching a stable `code` and timestamp. Validation errors are flattened into readable messages. Concurrency (`ObjectOptimisticLockingFailureException`) and DB integrity violations map to 409s, so the front end can react precisely. This same shape is reused by the security handlers. |||

---

## 10. Scheduler Layer (`scheduler`)

### `EventLifecycleScheduler`
- **Purpose:** Auto-expire published events past their display window.
- **Key methods:** `expireOverdueEvents()` — `@Scheduled(cron = "0 5 0 * * *", zone="Asia/Kolkata")`.
- **Dependencies:** `EventService`.
- **Why:** Banners/announcements/booking notices and tournament slot holds should disappear automatically.
- **Interview Explanation:** Runs at 00:05 IST daily and delegates to `EventService.expireOverdue()`, which flips overdue events to EXPIRED and releases their slot reservations — no admin action needed. Scheduling is enabled by `@EnableScheduling` on the main class.

---

## 11. Util Layer (`util`)

| Class | Purpose | Key methods |
|-------|---------|-------------|
| `SlotTimeUtil` | Canonical slot ↔ time mapping (index 0 = 06:00, open 06:00-22:00, last start index 15). | `isValidStartIndex`, `startLabel`, `endLabel`, `rangeLabel`, `indexOfStartLabel`, `occupiedIndices`, `fitsWindow`; constants `FIRST_INDEX`, `LAST_INDEX`, `OPEN_HOUR_24`. |
| `DateTimeUtil` | IST-aware date helpers. | `today()`, `isWeekend(date)`, `weekStart(date)`; constant `IST`. |
| `BookingCodeGenerator` | Generate `BK-######` booking codes. | static `generate()` (SecureRandom). |
- **Why (layer):** Stateless, reusable helpers shared across services and mappers to avoid duplicated time/slot/code logic.
- **Interview Explanation (layer):** `SlotTimeUtil` is the single definition of the slot grid, so availability, pricing labels, config and mappers all agree on time boundaries. `DateTimeUtil` pins "today"/weekend logic to Asia/Kolkata (matching Hibernate's configured `jdbc.time_zone`). `BookingCodeGenerator` uses `SecureRandom` for unguessable codes, and `BookingService` retries on the rare collision.

---

## 12. Frontend Modules (high level)

The frontend is a React 18 + Vite SPA (JavaScript/JSX, Tailwind). It mirrors the backend's public/customer/admin split.

### Entry & shell
- **`main.jsx`** mounts the app inside nested providers: `ThemeProvider` → `ToastProvider` → `AuthProvider` → `BookingProvider`, all under `BrowserRouter`.
- **`App.jsx`** is the route table. It detects `/admin` paths and renders a dedicated admin shell (`RequireAdmin` → `AdminLayout`) separate from the public shell (`Navbar` + pages + `Footer` + `WhatsAppButton`). Protected public routes (`/booking`, `/dashboard`, `/my-bookings`, `/booking-history`) are wrapped in `RequireAuth`.

### Pages
- **Public (`pages/`):** `Home`, `TurfDetail`, `Booking`, `Gallery`, `EventDetails`, `Contact`, `Auth` (login/register/verify/forgot views), `Profile`, `Dashboard`, `MyBookings` (upcoming/history modes), `NotFound`.
- **Admin (`pages/admin/`):** `Dashboard`, `Bookings`, `BlockSlots`, `Tournaments`, `GalleryAdmin`, `Notifications`, `Users`, `Settings`, `AdminLogin`.

### Components
- **Shared (`components/`):** layout/marketing (`Navbar`, `Footer`, `Hero`, `TurfCard`, `FacilityCard`, `Counter`, `SectionHeading`, `Reveal`, `EventAnnouncement`, `GoogleReviews`, `WhatsAppButton`, `ScrollToTop`, `ThemeToggle`), auth/util (`AuthLayout`, `OtpInput`, `EditProfileModal`, `Modal`), and route guards (`RequireAuth`, `RequireAdmin`).
- **Admin (`components/admin/`):** `AdminLayout` (sidebar shell), `BlockSlotModal`, `TournamentModal`, `ImageUpload`.
- **UI primitives (`components/ui/`):** `Table`, `Badge`, `Field`.

### State (`context/`) & hooks
- `AuthContext` — customer JWT session (persisted in `localStorage`, exposes register/verify/login/logout/updateUser, etc.).
- `ThemeContext` — dark/light theme; `ToastContext` — toast notifications; `BookingContext` — in-progress booking selection.
- `hooks/useActiveEvents` — fetches the active-events feed for banners/announcements.

### Services & lib
- **`lib/api.js`** — the fetch wrapper: base URL from `VITE_API_BASE_URL`, JSON (de)serialization, Bearer auth (customer token wins over stored admin token), RFC-7807 error parsing into `ApiError`, plus `apiUpload` (multipart) and `mediaUrl`.
- **`services/*`** — one module per domain built on `lib/api.js`: `authService`, `profileService`, `bookingService`, `eventService`, `galleryService`, `reviewsService`, `contactService`, and `adminService` (media/events/gallery/notifications/users/settings/dashboard/bookings/slot-blocks).
- **`data/*`** — static marketing content (`site.js`, `turfs.js`, `facilities.js`).

---

## Summary

- **Total backend classes documented: 170** — Bootstrap 1, Controllers 23, Services 24, Repositories 18, Entities 18, Enums 15, Request DTOs 18, Response DTOs 25, Mappers 3, Config 10, Security 7, Exception 4, Scheduler 1, Util 3.
- The architecture is a clean **Controller → Service → Repository → Entity** layering with DTOs at the boundary, JWT-based dual-role security, RFC-7807 error handling, Flyway-managed Postgres, and a single deployable that also serves the React SPA.
