# 08 — Booking Module

> **Scope:** The customer slot-booking flow — turf/date/duration selection, **live availability**, **race-safe reservation**, booking creation, WhatsApp hand-off, and live status tracking. Traced end to end and verified against source.

---

## 1. How Booking Works (Overview)

- Slots are **1-hour indices** for a 06:00–22:00 arena window (`SlotTimeUtil`): index `0` = 06:00, index `15` = 21:00. A booking spans `startSlotIndex` for `durationHours`.
- The Booking page (`/booking`) is **auth-guarded** (`RequireAuth`). Identity (name + mobile) is taken from the signed-in customer.
- Availability is fetched **publicly** (`GET /api/v1/turfs/{slug}/availability?date=`) and **polled every 30s**.
- Creating a booking (`POST /api/v1/bookings`) is a **public** endpoint (permitted in `SecurityConfig`) that:
  1. validates the booking window,
  2. re-checks availability,
  3. resolves price,
  4. persists a `PENDING` `Booking`,
  5. inserts one `SlotReservation` per occupied hour (the DB partial unique index prevents double-booking),
  6. records status history + a WhatsApp deep-link,
  7. returns a `BookingResponse` including a `whatsappUrl` the browser opens.
- Bookings start `PENDING`; an admin later confirms/rejects. Customers track status live via `GET /api/v1/user/bookings` and can self-cancel > 2 h before start.

---

## 2. Components Involved

### Frontend (`frontend/src/`)

| File | Responsibility |
| --- | --- |
| `pages/Booking.jsx` | Booking form, live availability polling, slot grid, submit + confirmation modal. |
| `context/BookingContext.jsx` | `fetchAvailability`, `createBooking`; `timeToSlotIndex` mapping. |
| `services/bookingService.js` | `getAvailability`, `createBooking`, `getBookingByCode`, `getMyBookings`, `cancelMyBooking`. |
| `pages/Dashboard.jsx` / `pages/MyBookings.jsx` | Live tracking + self-cancel (poll `/user/bookings`). |
| `data/turfs.js` | `TIME_SLOTS`, `MAX_BOOKING_HOURS`, turf display data. |
| `lib/api.js` | `apiFetch` + `ApiError`. |

### Backend (`backend/src/main/java/in/maturfpark/`)

| File | Layer | Responsibility |
| --- | --- | --- |
| `controller/publicapi/TurfController.java` | Controller | `GET /turfs/{slug}/availability`. |
| `controller/publicapi/BookingController.java` | Controller | `POST /bookings`, `GET /bookings/{code}`. |
| `controller/user/UserBookingController.java` | Controller | `GET /user/bookings`, `POST /user/bookings/{code}/cancel`. |
| `service/AvailabilityService.java` | Service | Computes availability; `assertRangeAvailable`. |
| `service/BookingService.java` | Service | Booking creation, status transitions, cancel, search. |
| `service/SlotReservationCoordinator.java` | Service | Race-safe reservation insert. |
| `service/PricingService.java` | Service | Resolves hourly rate. |
| `service/TurfService.java` | Service | `requireActiveTurf`. |
| `service/ArenaSettingsService.java` | Service | Booking window / max hours settings. |
| `service/NotificationService.java` | Service | Builds WhatsApp deep-link + logs it. |
| `service/AuditService.java` | Service | Audit trail on status changes. |
| `domain/entity/Booking.java` | Entity | `bookings` (has `@Version` optimistic lock). |
| `domain/entity/SlotReservation.java` | Entity | `slot_reservations` (one row per occupied hour). |
| `domain/entity/BookingStatusHistory.java` | Entity | `booking_status_history`. |
| `domain/entity/SlotBlock.java` | Entity | Manual blocks (source of some reservations). |
| `domain/repository/BookingRepository.java` | Repository | CRUD + `Specification` search + `existsByBookingCode`. |
| `domain/repository/SlotReservationRepository.java` | Repository | Active reservations, `releaseBySource`. |
| `domain/repository/BookingStatusHistoryRepository.java` | Repository | History reads/writes. |
| `dto/request/CreateBookingRequest.java` | DTO | `{turfId, date, startSlotIndex, hours, name, mobile}`. |
| `dto/response/BookingResponse.java` | DTO | Public booking result (+ `whatsappUrl`). |
| `dto/response/AvailabilityResponse.java` | DTO | Booked/blocked/availableStarts, price, weekend. |
| `dto/mapper/BookingMapper.java` | Mapper | Entity → response. |
| `util/SlotTimeUtil.java` | Util | Slot index ↔ label, window fitting. |
| `util/BookingCodeGenerator.java` | Util | Unique booking code. |
| `domain/enums/*` | Enums | `BookingStatus`, `PaymentStatus`, `BookingSource`, `ReservationSourceType`, `ReservationStatus`. |

---

## 3. Availability + Create Booking — Sequence Diagram

```mermaid
sequenceDiagram
    autonumber
    actor U as Customer (signed in)
    participant BJSX as Booking.jsx
    participant BC as BookingContext
    participant BS as bookingService.js
    participant TC as TurfController
    participant AVS as AvailabilityService
    participant BKC as BookingController
    participant BKS as BookingService
    participant TS as TurfService
    participant PS as PricingService
    participant SRC as SlotReservationCoordinator
    participant BR as BookingRepository
    participant SRR as SlotReservationRepository
    participant NS as NotificationService
    participant DB as PostgreSQL

    rect rgb(235,245,255)
    note over BJSX,DB: Live availability (on load + every 30s)
    BJSX->>BC: fetchAvailability(slug, date)
    BC->>BS: getAvailability(slug, date)
    BS->>TC: GET /turfs/{slug}/availability?date=
    TC->>AVS: getAvailability(slug, date)
    AVS->>SRR: findByTurfIdAndSlotDateAndStatus(ACTIVE)
    SRR->>DB: SELECT slot_reservations
    AVS->>PS: resolveHourlyRate(turfId, date)
    AVS-->>TC: AvailabilityResponse(booked, blocked, availableStarts, price)
    TC-->>BJSX: JSON → render slot grid
    end

    rect rgb(235,255,240)
    note over U,DB: Create booking
    U->>BJSX: pick slot + confirm
    BJSX->>BC: createBooking({turfId,date,startSlotIndex,hours,name,mobile})
    BC->>BS: createBooking(payload)
    BS->>BKC: POST /api/v1/bookings
    BKC->>BKS: createBooking(request, WEB)
    BKS->>TS: requireActiveTurf(turfId)
    BKS->>BKS: validateBookingWindow(date)
    BKS->>AVS: assertRangeAvailable(turfId, date, start, hours)
    AVS->>SRR: bookedIndices(turfId, date)
    alt any slot taken / out of window
        AVS-->>BKS: throw ApiException(SLOT_UNAVAILABLE / SLOT_OUT_OF_RANGE)
        BKS-->>BKC: error → 4xx ProblemDetail
    else all free
        BKS->>PS: resolveHourlyRate(turfId, date)
        BKS->>BR: save(Booking{PENDING, UNPAID, code})
        BR->>DB: INSERT bookings
        BKS->>SRC: reserve(turfId, date, start, hours, BOOKING, bookingId)
        SRC->>SRR: saveAll(reservations) + flush()
        SRR->>DB: INSERT slot_reservations (uq_slot_res_active)
        alt DataIntegrityViolation (race lost)
            SRC-->>BKS: throw ApiException(SLOT_UNAVAILABLE)
        else reserved
            BKS->>BKS: recordHistory(null→PENDING)
            BKS->>NS: logBookingNotification(booking, turf)
            NS->>DB: INSERT notification_logs
            NS-->>BKS: wa.me deep-link URL
            BKS-->>BKC: BookingResponse(+whatsappUrl)
            BKC-->>BS: 201 Created JSON
            BS-->>BJSX: response
            BJSX->>U: show modal + window.open(whatsappUrl)
            BJSX->>BC: refresh availability
        end
    end
    end
```

---

## 4. Step-by-Step

### 4.1 Availability

`TurfController` exposes availability (defaulting to today):

```33:38:backend/src/main/java/in/maturfpark/controller/publicapi/TurfController.java
	@GetMapping("/{slug}/availability")
	public AvailabilityResponse getAvailability(@PathVariable String slug,
			@RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate date) {
		LocalDate target = (date != null) ? date : DateTimeUtil.today();
		return availabilityService.getAvailability(slug, target);
	}
```

`AvailabilityService.getAvailability` reads **active** reservations, splits them into *booked* (source `BOOKING`) vs *blocked* (source `MANUAL_BLOCK` / `TOURNAMENT`), and precomputes valid start labels per duration (1..maxHours):

```72:104:backend/src/main/java/in/maturfpark/service/AvailabilityService.java
	public AvailabilityResponse getAvailability(String slug, LocalDate date) {
		Turf turf = turfService.requireActiveTurf(slug);
		ArenaSettings settings = arenaSettingsService.get();

		List<SlotReservation> active = slotReservationRepository.findByTurfIdAndSlotDateAndStatus(turf.getId(), date,
				ReservationStatus.ACTIVE);
		Set<Integer> occupied = active.stream().map(SlotReservation::getSlotIndex).map(Short::intValue)
				.collect(Collectors.toCollection(TreeSet::new));

		Map<Integer, String> blocked = blockedIndicesWithReason(turf.getId(), date, active);
		...
		Map<Integer, List<String>> availableStarts = new LinkedHashMap<>();
		int maxHours = settings.getMaxBookingHours();
		for (int hours = 1; hours <= maxHours; hours++) {
			availableStarts.put(hours, computeStarts(occupied, hours));
		}
		return AvailabilityResponse.builder()...build();
	}
```

The frontend polls this every 30s (paused while the tab is hidden) and colours slots Available / Booked / Blocked. It also greys out **past** hours for *today* on the client.

### 4.2 Booking creation

`BookingController.createBooking` (source `WEB`):

```19:23:backend/src/main/java/in/maturfpark/controller/publicapi/BookingController.java
	@PostMapping
	@ResponseStatus(HttpStatus.CREATED)
	public BookingResponse createBooking(@Valid @RequestBody CreateBookingRequest request) {
		return bookingService.createBooking(request, BookingSource.WEB);
	}
```

`BookingService.createBooking` — the transactional heart of the flow:

```73:96:backend/src/main/java/in/maturfpark/service/BookingService.java
	public BookingResponse createBooking(CreateBookingRequest request, BookingSource source) {
		Turf turf = turfService.requireActiveTurf(request.turfId());
		validateBookingWindow(request.date());
		int startIndex = request.startSlotIndex();
		int hours = request.hours();

		availabilityService.assertRangeAvailable(turf.getId(), request.date(), startIndex, hours);

		BigDecimal rate = pricingService.resolveHourlyRate(turf.getId(), request.date());
		BigDecimal total = rate.multiply(BigDecimal.valueOf(hours));

		Booking booking = Booking.builder().bookingCode(generateUniqueCode()).turfId(turf.getId())
				.customerName(request.name().trim()).customerMobile(request.mobile()).bookingDate(request.date())
				.startSlotIndex((short) startIndex).durationHours((short) hours).hourlyRate(rate).totalAmount(total)
				.status(BookingStatus.PENDING).paymentStatus(PaymentStatus.UNPAID).source(source).build();
		booking = bookingRepository.save(booking);

		persistReservations(turf.getId(), request.date(), startIndex, hours, booking.getId());
		recordHistory(booking.getId(), null, BookingStatus.PENDING, "Booking created");

		String whatsappUrl = notificationService.logBookingNotification(booking, turf);
		return BookingMapper.toPublicResponse(booking, turf, whatsappUrl);
	}
```

### 4.3 Two-layer availability guarantee (why double-booking can't happen)

1. **Optimistic check** — `AvailabilityService.assertRangeAvailable` throws `SLOT_UNAVAILABLE`/`SLOT_OUT_OF_RANGE` if any requested index is taken or exceeds the window.
2. **Authoritative check** — `SlotReservationCoordinator.reserve` inserts one row per hour and relies on the DB **partial unique index `uq_slot_res_active`**. If a concurrent request grabbed the slot between the check and insert, the `DataIntegrityViolationException` is caught and translated to `SLOT_UNAVAILABLE`:

```29:41:backend/src/main/java/in/maturfpark/service/SlotReservationCoordinator.java
	public void reserve(Long turfId, LocalDate date, int startIndex, int hours, ReservationSourceType sourceType,
			Long sourceId, String conflictMessage) {
		List<SlotReservation> reservations = SlotTimeUtil.occupiedIndices(startIndex, hours).stream()
				.map(index -> SlotReservation.builder().turfId(turfId).slotDate(date).slotIndex(index.shortValue())
						.sourceType(sourceType).sourceId(sourceId).status(ReservationStatus.ACTIVE).build())
				.toList();
		try {
			slotReservationRepository.saveAll(reservations);
			slotReservationRepository.flush();
		} catch (DataIntegrityViolationException ex) {
			throw new ApiException(ErrorCode.SLOT_UNAVAILABLE, conflictMessage);
		}
	}
```

The `Booking` entity also carries an `@Version` column for optimistic locking on subsequent updates (surfaced as `CONCURRENT_UPDATE` by the exception handler).

### 4.4 Booking window validation

```273:283:backend/src/main/java/in/maturfpark/service/BookingService.java
	private void validateBookingWindow(LocalDate date) {
		LocalDate today = DateTimeUtil.today();
		if (date.isBefore(today)) {
			throw new ApiException(ErrorCode.DATE_IN_PAST, "Booking date cannot be in the past.");
		}
		int windowDays = arenaSettingsService.get().getBookingWindowDays();
		if (date.isAfter(today.plusDays(windowDays))) {
			throw new ApiException(ErrorCode.DATE_OUT_OF_RANGE,
					"Bookings are only allowed up to " + windowDays + " days ahead.");
		}
	}
```

### 4.5 WhatsApp hand-off

`NotificationService.logBookingNotification` builds a `https://wa.me/<number>?text=<encoded message>` deep-link, logs it in `notification_logs`, and returns it. The browser opens it (`window.open(res.whatsappUrl, ...)`) so the customer finalizes over WhatsApp. Bookings remain `PENDING` until an admin confirms.

---

## 5. Booking Status Lifecycle

```mermaid
stateDiagram-v2
    [*] --> PENDING: createBooking (WEB)
    PENDING --> CONFIRMED: admin approve
    PENDING --> REJECTED: admin reject (frees slots)
    PENDING --> CANCELLED: admin/customer cancel (frees slots)
    CONFIRMED --> CANCELLED: cancel (frees slots)
    REJECTED --> [*]
    CANCELLED --> [*]
```

Allowed transitions are enforced in `BookingService.ALLOWED_TRANSITIONS`; terminal `CANCELLED`/`REJECTED` call `slotReservationRepository.releaseBySource(BOOKING, bookingId)` to free the hours. Every change writes `BookingStatusHistory` and an `AuditService` record.

Customer self-cancel (`UserBookingController` → `BookingService.cancelOwnBooking`) verifies **mobile ownership**, that status is `PENDING`/`CONFIRMED`, and that **> 2 hours** remain before slot start.

---

## 6. Live Tracking

```mermaid
sequenceDiagram
    autonumber
    actor U as Customer
    participant D as Dashboard.jsx / MyBookings.jsx
    participant BS as bookingService.js
    participant UBC as UserBookingController
    participant BKS as BookingService
    participant BR as BookingRepository

    loop every 15s (visible tab)
        D->>BS: getMyBookings(customerJWT)
        BS->>UBC: GET /api/v1/user/bookings (Bearer)
        UBC->>BKS: listForMobile(principal.mobileNumber)
        BKS->>BR: findByCustomerMobileOrderBy...Desc
        BR-->>BKS: bookings
        BKS-->>UBC: List<BookingResponse> (rejection note surfaced)
        UBC-->>D: JSON → refresh cards/badges
    end
```

`GET /user/bookings` requires `ROLE_USER`; `UserBookingController.requireUser()` pulls the `UserPrincipal` via `SecurityUtil.currentUser()` and scopes results by the token's mobile number — customers only ever see their own bookings.

---

## 7. Data Model Highlights

**`bookings`** — `booking_code` (unique), `turf_id`, `customer_name/mobile`, `booking_date`, `start_slot_index`, `duration_hours`, `hourly_rate`, `total_amount`, `status`, `payment_status`, `source`, `@Version version`, timestamps, `cancelled_at`.

**`slot_reservations`** — one row per occupied hour: `turf_id`, `slot_date`, `slot_index`, `source_type` (`BOOKING`/`MANUAL_BLOCK`/`TOURNAMENT`), `source_id`, `status` (`ACTIVE`/released). The **partial unique index on active (turf, date, index)** is the concurrency backstop.

---

## 8. Key Takeaways

1. Availability is **public + polled**; the slot grid reflects bookings, manual blocks, and tournaments.
2. Double-booking is prevented by a **check-then-insert** strategy backed by a **DB partial unique index** (`uq_slot_res_active`).
3. Bookings are `PENDING` until admin action; the WhatsApp deep-link is the confirmation hand-off.
4. Reservations are the single source of truth for occupancy and are **released** on cancel/reject.
5. Customers track and self-cancel their own bookings via the authenticated `/user/bookings` API.
