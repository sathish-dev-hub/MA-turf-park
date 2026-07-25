# 22 — Improvements & Recommendations

> **Scope:** Concrete, prioritized recommendations across performance, security, architecture, scalability and maintainability — tailored to what was actually observed in this codebase (not generic best-practice filler). Cross-references to `21-Code-Review.md` findings (F1–F9) are noted.

---

## 1. Priority Matrix

| # | Recommendation | Category | Priority | Effort | Ref |
| --- | --- | --- | --- | --- | --- |
| R1 | Null-guard turf in `BookingMapper.toPublicResponse` (or throw typed error) | Correctness | **High** | XS | F1 |
| R2 | Make broadcast async + paged + batch-insert; move WhatsApp out of the tx | Scalability/Perf | **High** | M | F3 |
| R3 | Gate plaintext OTP/broadcast logging behind dev profile / DEBUG | Security | **High** | XS | §Logging |
| R4 | Add structured (JSON) logs + correlation IDs | Observability | **High** | M | 18-Logging |
| R5 | Fix `Event.displayLocations` N+1 (`@BatchSize`/entity graph, keep LAZY) | Performance | **Med** | S | F2 |
| R6 | Introduce a shared `Clock`/time source for all "now" | Correctness/Test | **Med** | S | F7 |
| R7 | Add per-endpoint rate limiting (auth/OTP/booking/contact) | Security | **Med** | M | new |
| R8 | Add DB-backed / distributed cache for hot reads (config, settings, turfs) | Performance | **Med** | M | new |
| R9 | Promote `DATA_CONFLICT`/`CONCURRENT_UPDATE` to `ErrorCode`; prune unused codes/finders | Maintainability | **Med** | S | F6, F8 |
| R10 | Enforce formatting (Spotless + `.editorconfig`) | Maintainability | **Low** | S | F9 |
| R11 | Consider refresh-token / shorter access-token strategy | Security | **Low** | M | new |
| R12 | Publish OpenAPI/Swagger from the controllers | Maintainability/DX | **Low** | S | new |
| R13 | Move large media out of Postgres `bytea` to object storage (if volume grows) | Scalability | **Low** | M | new |
| R14 | Externalize the SPA route list / use a fallback resolver | Maintainability | **Low** | S | new |

Effort: XS < S < M < L.

---

## 2. High Priority

### R1 — Eliminate the latent booking-mapper NPE `[High, XS]`
`getByCode`/`cancelOwnBooking` pass a possibly-null turf into `toPublicResponse`, which dereferences `turf.getSlug()` (F1). Mirror the admin mapper's null-guard, or fail fast with `ApiException(ErrorCode.TURF_NOT_FOUND)` in the service. This removes a possible 500 on otherwise-valid lookups.

### R2 — Make broadcast production-safe `[High, M]`
Today `NotificationService.broadcast` loads all verified users, saves logs one-by-one, and calls WhatsApp synchronously inside a `@Transactional` method (F3). Recommended shape:
- Page recipients (`Pageable`) instead of `findByActiveTrueAndMobileVerifiedTrue()` returning everything.
- `saveAll(...)` the `NotificationLog` rows in batches.
- Dispatch WhatsApp **outside** the DB transaction — an `@Async` worker or a transactional-outbox row polled by a scheduler — recording `SENT`/`FAILED` per recipient (a status the enum already supports).
- Since virtual threads are enabled, an `@Async` executor of blocking sends is cheap and won't pin platform threads.

### R3 — Stop logging secrets in disabled mode `[High, XS]`
`WhatsAppClient` logs the plaintext OTP and full broadcast bodies at `WARN` when `app.whatsapp.enabled=false`. Safe in dev, dangerous if that flag is ever false in prod. Guard with `@Profile("dev")` (or downgrade to `DEBUG` and keep prod at `WARN`), so codes/PII can never reach production logs.

### R4 — Observability: structured logs + trace IDs `[High, M]`
Add a `logback-spring.xml` with a JSON encoder (activated by a `prod` profile) and an MDC filter that stamps a `requestId`/`traceId` on every log line (or adopt Micrometer Tracing). This turns the current console-only logs into something queryable/correlatable in a log aggregator — the single biggest operational gap.

---

## 3. Medium Priority

### R5 — Kill the events N+1 `[Med, S]`
Keep `Event.displayLocations` `LAZY` and add `@BatchSize(size = 50)` (bounded enum set) or fetch it via `@EntityGraph` on `findAll*`/`findActive` queries. Low risk, removes per-row selects on the events list.

### R6 — Single time source `[Med, S]`
Inject a `java.time.Clock` (bean) and route every "now" through it (replacing scattered `OffsetDateTime.now()` / `LocalDateTime.now(IST)`), fixing the zone inconsistency (F7) and making time-based logic (cancellation cutoff, OTP TTL, booking window) deterministically testable.

### R7 — Rate limiting on abuse-prone endpoints `[Med, M]`
`/auth/register`, `/auth/*-otp`, `/auth/login`, `POST /bookings`, `POST /contact` are all public. OTP already has resend cool-down + max-attempts (good), but there's no IP/mobile-level throttle on the endpoints themselves. Add a bucket-based limiter (e.g. Bucket4j) or gateway-level throttling to blunt brute-force/spam.

### R8 — Cache hot, rarely-changing reads `[Med, M]`
`ArenaSettings`, slot config, facilities and active turfs are read on nearly every public page load but change rarely. `GooglePlacesService` already demonstrates the cache-aside idea. Introduce Spring Cache (`@Cacheable`) with a short TTL (or Caffeine) for these, with eviction on the admin `PUT /settings` path. Reduces DB round-trips on the busiest endpoints.

### R9 — Tighten the error catalog `[Med, S]`
Add `DATA_CONFLICT` and `CONCURRENT_UPDATE` as `ErrorCode` constants (F6) so all client-facing codes live in one enum, and prune verified-unused codes/repository finders (F8, e.g. `findByEmail`). Keeps the contract authoritative and the surface minimal.

---

## 4. Low Priority / Longer-Term

### R10 — Enforce formatting `[Low, S]`
Add Spotless (Maven plugin) + `.editorconfig` to normalize tabs vs spaces (F9) and prevent style drift in reviews.

### R11 — Token lifecycle `[Low, M]`
Access tokens live 8h (`JWT_EXPIRATION_SECONDS:28800`) and there's no revocation/refresh. Consider a shorter access token + refresh token (or a server-side denylist for logout/compromise). Only worth it if session-revocation becomes a requirement.

### R12 — Generate OpenAPI `[Low, S]`
Add `springdoc-openapi` to publish live API docs from the annotated controllers/DTOs — cheap DX win that keeps `16-REST-API-Design.md`'s endpoint table auto-verified.

### R13 — Media storage strategy `[Low, M]`
Images are stored as Postgres `bytea` (`MediaService`). Fine for modest volumes and keeps ops simple, but large/high-volume media bloats the DB, backups, and buffer cache. If media grows, move blobs to object storage (S3/GCS) and keep only metadata + a signed-URL reference in the DB. The `MediaController` cache headers (`max-age=30d`) already help.

### R14 — SPA route maintenance `[Low, S]`
`SpaForwardingController` hard-codes the client route list. As the SPA grows this must be kept in sync manually. Consider a catch-all fallback resolver (forward anything without a file extension and not under `/api/**`) so new front-end routes don't require a backend change.

---

## 5. Themed Summary

**Performance**
- Remove events N+1 (R5); cache hot config/settings/turfs reads (R8); batch the broadcast inserts (R2); consider object storage for media at scale (R13).

**Security**
- Never log OTPs/PII in prod (R3); add rate limiting to public auth/booking/contact endpoints (R7); consider refresh tokens/revocation (R11). *(Foundations are already strong: BCrypt, stateless JWT with validated key, generic auth errors, no stack-trace leakage.)*

**Architecture**
- Decouple side-effects (WhatsApp/notifications) from request transactions via async/outbox (R2, and revisit OTP send R4-adjacent); centralize a `Clock` (R6); keep the clean layered design as-is.

**Scalability**
- Page everything that can grow unbounded (broadcast recipients, R2); async external I/O to exploit the already-enabled virtual threads; cache to shed DB load (R8).

**Maintainability / Observability**
- Structured logs + correlation IDs (R4); one authoritative `ErrorCode` catalog and prune dead code (R9); enforce formatting (R10); auto-generate API docs (R12).

---

## 6. Suggested Roadmap

```mermaid
flowchart LR
    subgraph Sprint1["Sprint 1 — Correctness & Safety"]
        A[R1 turf null-guard]
        B[R3 no secret logging]
        C[R9 error-code cleanup]
    end
    subgraph Sprint2["Sprint 2 — Scale & Observability"]
        D[R2 async/paged broadcast]
        E[R4 JSON logs + trace id]
        F[R5 events N+1]
        G[R6 Clock]
    end
    subgraph Sprint3["Sprint 3 — Hardening"]
        H[R7 rate limiting]
        I[R8 read caching]
        J[R11 token lifecycle]
    end
    Sprint1 --> Sprint2 --> Sprint3
```

---

## 7. Interview Q&A

**Q1. If you could make only one change, what would it be?**
Fix R1 (the latent booking NPE) — it's a real correctness bug with an XS fix. For *impact* over time, R2/R4 (async broadcast + structured/observable logging) deliver the most.

**Q2. The code is already secure — what's left on security?**
Operational hardening: rate-limit the public auth/booking endpoints (R7), guarantee OTPs/PII never hit prod logs (R3), and optionally add refresh-token/revocation (R11). The cryptographic foundations (BCrypt, validated HS256 key, stateless design) are already sound.

**Q3. How do you scale the notification/broadcast path?**
Page recipients, batch-insert logs, and dispatch WhatsApp asynchronously outside the DB transaction (async worker or transactional outbox), leveraging the enabled virtual threads for the blocking sends.

**Q4. Biggest observability gap and fix?**
No structured logs or correlation IDs. Add `logback-spring.xml` JSON encoding + an MDC request-id filter (or Micrometer Tracing) so requests are traceable across log lines in an aggregator.

**Q5. Any change you'd deliberately *not* make yet?**
Object storage for media (R13) and refresh tokens (R11) — both add operational complexity that isn't justified at current volume. Storing images as `bytea` and 8h access tokens are acceptable trade-offs for Phase 1.
