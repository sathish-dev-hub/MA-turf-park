# 21 — Code Review (Tech-Lead Pass)

> **Scope:** A concrete, honest review of the backend as it stands. Findings cite specific files/lines. Overall the code is **clean, consistent, and well-structured** — thin controllers, typed exceptions, constructor injection, DTO boundaries. The findings below are mostly small correctness/robustness/scalability items, not architectural problems.

**Overall grade: B+ / A-.** Solid, idiomatic Spring Boot. A handful of latent bugs and scalability sharp edges keep it from an unqualified A.

---

## 1. Severity Legend

| Severity | Meaning |
| --- | --- |
| 🔴 High | Correctness/security bug or real production risk — fix soon |
| 🟠 Medium | Performance/scalability or maintainability issue — plan a fix |
| 🟡 Low | Style/consistency/cleanup — nice to have |

---

## 2. Findings

### 🔴 F1 — Potential `NullPointerException` mapping a booking with a missing turf

`BookingService.getByCode` looks up the turf with `.orElse(null)` and passes it straight into `BookingMapper.toPublicResponse`:

```98:104:backend/src/main/java/in/maturfpark/service/BookingService.java
	@Transactional(readOnly = true)
	public BookingResponse getByCode(String bookingCode) {
		Booking booking = bookingRepository.findByBookingCode(bookingCode)
				.orElseThrow(() -> new ApiException(ErrorCode.BOOKING_NOT_FOUND, "Booking not found: " + bookingCode));
		Turf turf = turfRepository.findById(booking.getTurfId()).orElse(null);
		return BookingMapper.toPublicResponse(booking, turf, null);
	}
```

But `toPublicResponse` unconditionally dereferences `turf.getSlug()`:

```22:24:backend/src/main/java/in/maturfpark/dto/mapper/BookingMapper.java
	public static BookingResponse toPublicResponse(Booking booking, Turf turf, String whatsappUrl, String adminComment) {
		return BookingResponse.builder().id(booking.getBookingCode()).name(booking.getCustomerName())
				.mobile(booking.getCustomerMobile()).turfId(turf.getSlug()).date(booking.getBookingDate())
```

If a turf is ever missing (soft-deleted, data drift, bad id) the endpoint throws NPE → generic 500. The same latent path exists in `cancelOwnBooking` (`turfRepository.findById(...).orElse(null)` → `toPublicResponse`). Note the **admin** mapper (`toAdminResponse`) *does* null-guard (`turf != null ? turf.getSlug() : null`), so the public mapper is inconsistent with it.

**Fix:** either null-guard `turf.getSlug()` in `toPublicResponse` (mirror the admin mapper) or throw a typed `TURF_NOT_FOUND` in the service instead of `orElse(null)`.

---

### 🟠 F2 — EAGER `@ElementCollection` on `Event.displayLocations` → N+1 on list queries

```69:74:backend/src/main/java/in/maturfpark/domain/entity/Event.java
	@ElementCollection(fetch = FetchType.EAGER)
	@CollectionTable(name = "event_display_locations", joinColumns = @JoinColumn(name = "event_id"))
	@Column(name = "location", length = 30)
	@Enumerated(EnumType.STRING)
	@Builder.Default
	private Set<EventDisplayLocation> displayLocations = new LinkedHashSet<>();
```

`EventService.listAll()` / `listActive()` load a `List<Event>` and map each. With an `EAGER` element collection, Hibernate typically issues **one extra `SELECT` per event** to fetch the locations (classic N+1). Fine at Phase-1 volumes, but it degrades linearly with event count.

**Fix options:** keep the collection `LAZY` and use a `@EntityGraph` / `join fetch` on the list queries, or (cleaner for a tiny, bounded enum set) use a `@BatchSize` hint so Hibernate batches the collection loads.

---

### 🟠 F3 — `NotificationService.broadcast`: unbounded in-memory load + per-row insert + synchronous external calls in one transaction

```39:50:backend/src/main/java/in/maturfpark/service/NotificationService.java
	@Transactional
	public int broadcast(String message) {
		List<User> recipients = userRepository.findByActiveTrueAndMobileVerifiedTrue();
		for (User user : recipients) {
			whatsAppClient.sendAnnouncement(user.getMobileNumber(), message);
			NotificationLog log = NotificationLog.builder().channel(NotificationChannel.WHATSAPP)
					.recipient(user.getMobileNumber()).messageBody(message)
					.deliveryType(NotificationDeliveryType.API).status(NotificationStatus.SENT).build();
			notificationLogRepository.save(log);
		}
		return recipients.size();
	}
```

Three concerns compound here:
1. **All** active verified users are loaded into memory (`findByActiveTrueAndMobileVerifiedTrue()`) — unbounded as the user base grows.
2. Logs are saved **one at a time** inside the loop (no `saveAll`/batch).
3. A **synchronous HTTP call** to WhatsApp per user runs inside a single `@Transactional` method, so the DB transaction stays open for the entire external round-trip sequence. One slow/failed send holds the transaction (and, since it's triggered by event publish, blocks the admin request).

**Fix:** page through recipients, batch the log inserts, and move the WhatsApp dispatch out of the transaction (e.g. async worker / outbox), recording `SENT/FAILED` per recipient.

---

### 🟠 F4 — External-call latency inside the OTP transaction

```42:54:backend/src/main/java/in/maturfpark/service/OtpService.java
	@Transactional
	public void generateAndSend(String mobileNumber, OtpPurpose purpose) {
		enforceResendCooldown(mobileNumber, purpose);
		otpRepository.invalidateActive(mobileNumber, purpose);
		...
		whatsAppClient.sendOtp(mobileNumber, code, purpose);
	}
```

The WhatsApp send happens **inside** the transaction. This is a *documented, deliberate* choice (a send failure rolls back the whole OTP issue), and the `RestClient` has 5s/10s timeouts — so it's defensible. But a slow WhatsApp API keeps a DB connection pinned for up to ~10s under load. Acceptable now; revisit if OTP volume grows (outbox / post-commit dispatch).

---

### 🟡 F5 — Pointless try/catch in `AdminSeeder`

```28:48:backend/src/main/java/in/maturfpark/config/AdminSeeder.java
	public void run(String... args) {
		try {
			...
		} catch (Exception exception) {
			throw exception;
		}
	}
```

The `catch (Exception e) { throw e; }` adds nothing — it neither logs nor translates. Either remove the try/catch entirely, or (if the intent is to *not* fail startup on a seed error) log and swallow. As written it's dead scaffolding.

---

### 🟡 F6 — Non-`ErrorCode` string codes in the global handler

```56:67:backend/src/main/java/in/maturfpark/exception/GlobalExceptionHandler.java
	@ExceptionHandler(DataIntegrityViolationException.class)
	public ProblemDetail handleDataIntegrityViolation(DataIntegrityViolationException ex) {
		log.warn("Data integrity violation: {}", ex.getMessage());
		return ProblemDetailFactory.build(HttpStatus.CONFLICT, "DATA_CONFLICT",
				"The request conflicts with existing data");
	}

	@ExceptionHandler(ObjectOptimisticLockingFailureException.class)
	public ProblemDetail handleOptimisticLock(ObjectOptimisticLockingFailureException ex) {
		return ProblemDetailFactory.build(HttpStatus.CONFLICT, "CONCURRENT_UPDATE",
				...
```

`"DATA_CONFLICT"` and `"CONCURRENT_UPDATE"` are hard-coded strings, while every other error flows through the `ErrorCode` enum. Add them as `ErrorCode` constants for consistency and to keep the client-facing code list authoritative in one place.

---

### 🟡 F7 — Time source inconsistency (`OffsetDateTime.now()` vs IST)

`BookingService` mixes `OffsetDateTime.now()` (system zone) with explicit IST logic:

```165:167:backend/src/main/java/in/maturfpark/service/BookingService.java
		LocalDateTime slotStart = booking.getBookingDate()
				.atTime(SlotTimeUtil.OPEN_HOUR_24 + booking.getStartSlotIndex(), 0);
		LocalDateTime cutoff = LocalDateTime.now(DateTimeUtil.IST).plusHours(CUSTOMER_CANCEL_MIN_HOURS);
```

Elsewhere `setCancelledAt(OffsetDateTime.now())` / `setLastLoginAt(OffsetDateTime.now())` use the default zone. The app declares `app.timezone: Asia/Kolkata` and Hibernate `jdbc.time_zone: Asia/Kolkata`, so persisted instants are consistent, but relying on the server's default zone for "now" is fragile if the deploy host isn't IST. **Fix:** centralize a `Clock`/`DateTimeUtil.now()` and inject it everywhere (also improves testability).

---

### 🟡 F8 — Possibly-unused repository methods / error codes (dead code)

- `UserRepository.findByEmail` / `existsByEmail` — registration intentionally no longer collects email (`RegisterRequest` has no email; `User.email` is optional). These finders look unused. Confirm and delete if so.
- Some `ErrorCode` constants (e.g. `DUPLICATE_BOOKING`, `INVALID_NAME`, `INVALID_MOBILE`, `SLOT_OUT_OF_RANGE`) — verify each is actually thrown; prune the ones that aren't to keep the catalog meaningful.

> These are low-cost but reduce noise and prevent "is this wired up?" confusion.

---

### 🟡 F9 — Formatting inconsistency in `AdminBookingController`

`AdminBookingController` is indented with **4 spaces** while the rest of the codebase uses **tabs** (compare with `AdminEventController`). Cosmetic, but a formatter/`.editorconfig` + Spotless would enforce one style repo-wide and remove noise from diffs.

---

## 3. What's Done Well (credit where due)

| Area | Why it's good |
| --- | --- |
| **Security** | Stateless JWT, BCrypt for passwords *and* OTP codes, generic auth error messages (no user enumeration), Base64 256-bit key validated at startup, JWT filter double-registration disabled. |
| **Concurrency for bookings** | Correct approach — a **DB partial unique index** is the source of truth; `SlotReservationCoordinator` catches the integrity violation and returns a friendly 409 rather than racing in app code. |
| **Exception handling** | Uniform RFC-7807 `ProblemDetail`; centralized `ErrorCode`; no stack-trace leakage; security-layer mirrors the same shape. |
| **Transaction hygiene** | `readOnly = true` on reads; `REQUIRES_NEW` used deliberately in `OtpService.verify` and `AuditService.record` so counters/audit survive caller rollback. |
| **Thread-safety** | `GooglePlacesService` uses `volatile` + double-checked `synchronized`; `SecureRandom` shared (thread-safe); no mutable shared state in services. Virtual threads enabled (`spring.threads.virtual.enabled`) — services are stateless so this is safe. |
| **Input validation** | Strong Bean Validation on DTOs (`@Pattern` mobile, size/range bounds), plus stateful checks in services. |
| **Media upload safety** | Content-type allow-list + explicit byte cap independent of the servlet limit; deletion blocked when referenced (no dangling FKs). |
| **Immutability** | Records for principals/DTOs; final collaborators; static, stateless mappers. |

---

## 4. Priority Fix Order

1. **F1** (NPE on missing turf) — small, real correctness bug. 🔴
2. **F3** (broadcast scalability/transaction) — will bite as users grow. 🟠
3. **F2** (EAGER N+1) — cheap to fix with `@BatchSize`/entity graph. 🟠
4. **F4** (external call in tx) — monitor; refactor if OTP volume rises. 🟠
5. **F5–F9** — cleanup/consistency; bundle into a housekeeping PR. 🟡

---

## 5. Interview Q&A

**Q1. Biggest correctness risk you found?**
The public booking mapper dereferences `turf.getSlug()` while the service supplies the turf via `orElse(null)` — a latent NPE/500 if a turf is ever missing. The admin mapper already null-guards, so it's an inconsistency to fix.

**Q2. Is the code thread-safe under virtual threads?**
Yes. Services are stateless singletons; the only shared mutable state (`GooglePlacesService` cache) is guarded with `volatile` + `synchronized`. Booking races are resolved at the DB via a partial unique index, not in-memory locks.

**Q3. Any N+1 problems?**
`Event.displayLocations` is an `EAGER @ElementCollection`, so listing events triggers an extra select per event. Fix with `@BatchSize` or an entity graph. Booking search already avoids N+1 on turfs by batch-loading them into a `Map` (`turfCacheFor`).

**Q4. Any scalability landmine?**
`NotificationService.broadcast` loads all verified users into memory, inserts logs one-by-one, and calls WhatsApp synchronously inside a transaction. Needs paging, batch inserts, and out-of-transaction async dispatch.

**Q5. Overall assessment?**
Clean, idiomatic, defensively coded Spring Boot. The issues are a few latent bugs and scalability edges, not structural flaws.
