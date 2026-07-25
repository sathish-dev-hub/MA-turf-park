# 16 — REST API Design

> **Scope:** Controller conventions, HTTP verbs/status codes, DTO design, validation and error contract for the MA Turf Park backend. All examples cite real controllers and DTOs.

---

## 1. Design Conventions (observed)

| Convention | How it's applied | Evidence |
| --- | --- | --- |
| Versioned base path | Everything under `/api/v1/**` (public reviews under `/api/public`) | Every `@RequestMapping` |
| Package-by-audience | `controller.publicapi`, `controller.user`, `controller.admin`, plus root `controller` | Package layout |
| Thin controllers | Controllers only bind/validate input and delegate to a service; no business logic | e.g. `AuthController`, `BookingController` |
| Constructor injection | `@RequiredArgsConstructor` + `final` fields (no field injection) | All controllers |
| DTO-only I/O | Requests/responses are dedicated `record` DTOs, never entities | `dto.request.*`, `dto.response.*` |
| `@RestController` | JSON bodies by default (`@ResponseBody` implied) | All REST controllers |
| Bean validation at the edge | `@Valid @RequestBody` on writes; `@Validated` on param-validated controllers | `AuthController`, `AdminBookingController` |
| RFC-7807 errors | Uniform `ProblemDetail` shape via `GlobalExceptionHandler` | See `17-Exception-Handling.md` |
| Slug-based public refs | Turfs referenced by public `slug`, not internal DB id | `TurfController`, `AdminBookingController` comment |

Example of the canonical thin controller:

```25:54:backend/src/main/java/in/maturfpark/controller/publicapi/AuthController.java
	@PostMapping("/register")
	@ResponseStatus(HttpStatus.CREATED)
	public OtpChallengeResponse register(@Valid @RequestBody RegisterRequest request) {
		return userAuthService.register(request);
	}

	@PostMapping("/verify-otp")
	public AuthResponse verifyOtp(@Valid @RequestBody VerifyOtpRequest request) {
		return userAuthService.verifyRegistrationOtp(request);
	}
	...
	@PostMapping("/login")
	public AuthResponse login(@Valid @RequestBody UserLoginRequest request) {
		return userAuthService.login(request);
	}
```

---

## 2. HTTP Methods & Status Codes (as actually used)

| Verb | Usage in codebase | Success status |
| --- | --- | --- |
| `GET` | Reads/lists (turfs, availability, events, bookings, dashboard, media serve) | `200 OK` (default) |
| `POST` (create) | Create a resource | `201 CREATED` via `@ResponseStatus(HttpStatus.CREATED)` |
| `POST` (action) | State transitions (approve/reject/publish/cancel/broadcast) | `200 OK` (default) |
| `PUT` | Full replace of a resource (profile, settings, event) | `200 OK` |
| `PATCH` | Partial update (booking status, admin active flag) | `200 OK` |
| `DELETE` | Delete a resource | `204 NO_CONTENT` via `@ResponseStatus(HttpStatus.NO_CONTENT)` |

### `201 Created` (explicit)

```19:23:backend/src/main/java/in/maturfpark/controller/publicapi/BookingController.java
	@PostMapping
	@ResponseStatus(HttpStatus.CREATED)
	public BookingResponse createBooking(@Valid @RequestBody CreateBookingRequest request) {
		return bookingService.createBooking(request, BookingSource.WEB);
	}
```

### `204 No Content` (explicit)

```71:75:backend/src/main/java/in/maturfpark/controller/admin/AdminBookingController.java
    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void deleteBooking(@PathVariable Long id) {
        bookingService.deleteBooking(id);
    }
```

### Verb mix on one resource (`PATCH` + `POST` actions)

```53:69:backend/src/main/java/in/maturfpark/controller/admin/AdminBookingController.java
    @PatchMapping("/{id}/status")
    public AdminBookingResponse updateStatus(@PathVariable Long id,
                                             @Valid @RequestBody UpdateBookingStatusRequest request) {
        return bookingService.updateStatus(id, request);
    }

    @PostMapping("/{id}/approve")
    public AdminBookingResponse approve(@PathVariable Long id,
                                        @RequestParam(required = false) @Size(max = 200) String reason) {
        return bookingService.approve(id, reason);
    }

    @PostMapping("/{id}/reject")
    public AdminBookingResponse reject(@PathVariable Long id,
                                       @RequestParam(required = false) @Size(max = 200) String reason) {
        return bookingService.reject(id, reason);
    }
```

Error statuses are **not** hard-coded in controllers; they come from `ErrorCode` via thrown `ApiException`s (e.g. `404 NOT_FOUND`, `409 CONFLICT`, `429 TOO_MANY_REQUESTS`) — see `17-Exception-Handling.md`.

---

## 3. Request / Response DTO Design

- **Immutable `record`s.** Requests are Java `record`s carrying `jakarta.validation` constraints inline. Responses are `record`s built with Lombok `@Builder`.
- **No entity leakage.** Controllers never accept or return JPA entities; mappers (`BookingMapper`, `UserMapper`) or service builders convert entity ↔ DTO.
- **Naming.** `*Request` for inbound, `*Response` for outbound; paginated lists wrapped in `PagedResponse<T>`.

### Request DTO example (validated record)

```10:17:backend/src/main/java/in/maturfpark/dto/request/RegisterRequest.java
public record RegisterRequest(

		@NotBlank(message = "fullName is required") @Size(min = 3, max = 120, message = "fullName must be 3-120 characters") String fullName,

		@NotBlank(message = "mobile is required") @Pattern(regexp = "^[6-9]\\d{9}$", message = "mobile must be a valid 10-digit Indian number") String mobile,

		@NotBlank(message = "password is required") @Size(min = 8, max = 72, message = "password must be 8-72 characters") String password) {
}
```

### Response DTO example (Lombok builder + nested record)

```11:18:backend/src/main/java/in/maturfpark/dto/response/AuthResponse.java
@Builder
public record AuthResponse(String accessToken, long expiresIn, UserSummary user) {

	@Builder
	public record UserSummary(Long id, String fullName, String email, String mobileNumber, boolean mobileVerified,
			Long profileImageId, OffsetDateTime memberSince) {
	}
}
```

---

## 4. Validation

Two complementary layers of `jakarta.validation`:

### 4.1 Body validation — `@Valid @RequestBody`

Triggers on the DTO's field constraints; a failure raises `MethodArgumentNotValidException`, mapped to `400 VALIDATION_ERROR` with a per-field detail string.

Constraints seen in DTOs include: `@NotBlank`, `@NotNull`, `@Size`, `@Pattern`, `@Min`, `@Max`, `@FutureOrPresent`.

```7:21:backend/src/main/java/in/maturfpark/dto/request/CreateSlotBlockRequest.java
public record CreateSlotBlockRequest(

		@NotBlank(message = "turfId is required") String turfId,

		@NotNull(message = "date is required") @FutureOrPresent(message = "date cannot be in the past") LocalDate date,

		@NotNull(message = "startSlotIndex is required") @Min(value = 0, message = "startSlotIndex must be between 0 and 15") @Max(value = 15, message = "startSlotIndex must be between 0 and 15") Integer startSlotIndex,

		@NotNull(message = "hours is required") @Min(value = 1, message = "hours must be between 1 and 4") @Max(value = 4, message = "hours must be between 1 and 4") Integer hours,

		@NotBlank(message = "reason is required") @Size(max = 200, message = "reason must be at most 200 characters") String reason,
		...
```

### 4.2 Query/path-param validation — `@Validated` on the controller

For method-parameter constraints (pagination bounds, `@Size` on request params), the controller is annotated `@Validated`; a failure raises `ConstraintViolationException`, also mapped to `400 VALIDATION_ERROR`.

```26:38:backend/src/main/java/in/maturfpark/controller/admin/AdminBookingController.java
@Validated
public class AdminBookingController {
    ...
            @RequestParam(defaultValue = "0") @Min(0) int page,
            @RequestParam(defaultValue = "20") @Min(1) @Max(200) int size) {
```

### 4.3 Business validation

Cross-field / stateful rules that annotations can't express live in the service layer and throw `ApiException(ErrorCode.*)` — e.g. booking window (`BookingService#validateBookingWindow`), status-transition legality (`ALLOWED_TRANSITIONS`), and event date coherence (`EventService#validate`).

---

## 5. Pagination

Admin list endpoints accept `page`/`size` params (bounded via `@Min`/`@Max`), build a `PageRequest`, and return a `PagedResponse<T>` wrapper:

```30:46:backend/src/main/java/in/maturfpark/controller/admin/AdminBookingController.java
    @GetMapping
    public PagedResponse<AdminBookingResponse> search(
            @RequestParam(required = false) String turfId,
            @RequestParam(required = false) BookingStatus status,
            @RequestParam(required = false, name = "q") String query,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate dateFrom,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate dateTo,
            @RequestParam(defaultValue = "0") @Min(0) int page,
            @RequestParam(defaultValue = "20") @Min(1) @Max(200) int size) {

        Page<AdminBookingResponse> result = bookingService.search(
                turfId, status, query, dateFrom, dateTo,
                PageRequest.of(page, size, Sort.by(Sort.Direction.DESC, "createdAt")));
        return PagedResponse.from(result);
    }
```

Filtering uses a JPA `Specification` (`BookingService#buildSpec`) — clean composable predicates rather than a proliferation of repository finder methods.

---

## 6. How Errors Are Returned

- All errors surface as an RFC-7807 `application/problem+json` `ProblemDetail` (see `17-Exception-Handling.md` for the full shape).
- Controllers **do not** try/catch — they let exceptions propagate to `GlobalExceptionHandler` (`@RestControllerAdvice`) or, for security failures, to the REST entry-point/handler.
- `server.error.include-message: always` in base config surfaces messages; **prod overrides** to `never` for both message and stacktrace (`application-prod.yml`).

---

## 7. Endpoint Reference

Auth column reflects the effective rule from `SecurityConfig` (see `15-Security-Flow.md §4`).

### 7.1 Public — Customer Auth (`/api/v1/auth`, `permitAll`)

| Method | Path | Purpose | Success | Auth |
| --- | --- | --- | --- | --- |
| POST | `/api/v1/auth/register` | Start registration, send OTP | 201 | Public |
| POST | `/api/v1/auth/verify-otp` | Verify OTP, auto-login | 200 | Public |
| POST | `/api/v1/auth/resend-otp` | Resend OTP (cool-down) | 200 | Public |
| POST | `/api/v1/auth/login` | Password login | 200 | Public |
| POST | `/api/v1/auth/forgot-password` | Send reset OTP | 200 | Public |
| POST | `/api/v1/auth/reset-password` | Reset password with OTP | 200 | Public |

### 7.2 Public — Content & Booking

| Method | Path | Purpose | Success | Auth |
| --- | --- | --- | --- | --- |
| GET | `/api/v1/turfs` | List active turfs | 200 | Public (GET) |
| GET | `/api/v1/turfs/{slug}` | Turf detail | 200 | Public (GET) |
| GET | `/api/v1/turfs/{slug}/availability` | Slot availability for a date | 200 | Public (GET) |
| GET | `/api/v1/config/slots` | Arena slot config | 200 | Public (GET) |
| GET | `/api/v1/facilities` | List facilities | 200 | Public (GET) |
| GET | `/api/v1/events/active` | Active events feed | 200 | Public (GET) |
| GET | `/api/v1/events/{id}` | Active event detail | 200 | Public (GET) |
| GET | `/api/v1/gallery` | Public gallery images | 200 | Public (GET) |
| GET | `/api/v1/media/{id}` | Serve image bytes | 200 | Public (GET) |
| GET | `/api/public/google-reviews` | Live Google reviews | 200 | Public |
| POST | `/api/v1/bookings` | Create a booking (guest) | 201 | Public (explicit POST) |
| GET | `/api/v1/bookings/{bookingCode}` | Booking lookup by code | 200 | Public (GET) |
| POST | `/api/v1/contact` | Submit contact inquiry | 201 | Public (explicit POST) |

### 7.3 Customer (`/api/v1/user`, `ROLE_USER`)

| Method | Path | Purpose | Success | Auth |
| --- | --- | --- | --- | --- |
| GET | `/api/v1/user/profile` | Own profile | 200 | USER |
| PUT | `/api/v1/user/profile` | Update own profile | 200 | USER |
| POST | `/api/v1/user/profile/image` | Upload profile image (multipart) | 200 | USER |
| POST | `/api/v1/user/change-mobile/send-otp` | Send OTP to new mobile | 200 | USER |
| POST | `/api/v1/user/change-mobile/verify-otp` | Verify new-mobile OTP | 200 | USER |
| GET | `/api/v1/user/bookings` | My bookings (live tracking) | 200 | USER |
| POST | `/api/v1/user/bookings/{code}/cancel` | Self-cancel booking | 200 | USER |

### 7.4 Admin (`/api/v1/admin`, `ROLE_ADMIN`; `/admin/auth` public)

| Method | Path | Purpose | Success | Auth |
| --- | --- | --- | --- | --- |
| POST | `/api/v1/admin/auth/login` | Admin login | 200 | Public |
| GET | `/api/v1/admin/dashboard/stats` | Dashboard stats | 200 | ADMIN |
| GET | `/api/v1/admin/bookings` | Search bookings (paged) | 200 | ADMIN |
| GET | `/api/v1/admin/bookings/{id}` | Booking detail | 200 | ADMIN |
| PATCH | `/api/v1/admin/bookings/{id}/status` | Change status | 200 | ADMIN |
| POST | `/api/v1/admin/bookings/{id}/approve` | Approve (→ CONFIRMED) | 200 | ADMIN |
| POST | `/api/v1/admin/bookings/{id}/reject` | Reject (→ REJECTED) | 200 | ADMIN |
| DELETE | `/api/v1/admin/bookings/{id}` | Delete booking | 204 | ADMIN |
| GET | `/api/v1/admin/slot-blocks` | List active blocks | 200 | ADMIN |
| POST | `/api/v1/admin/slot-blocks` | Create block | 201 | ADMIN |
| DELETE | `/api/v1/admin/slot-blocks/{id}` | Release block | 204 | ADMIN |
| GET | `/api/v1/admin/events` | List all events | 200 | ADMIN |
| GET | `/api/v1/admin/events/{id}` | Event detail | 200 | ADMIN |
| POST | `/api/v1/admin/events` | Create event | 201 | ADMIN |
| PUT | `/api/v1/admin/events/{id}` | Update event | 200 | ADMIN |
| POST | `/api/v1/admin/events/{id}/publish` | Publish event | 200 | ADMIN |
| POST | `/api/v1/admin/events/{id}/unpublish` | Unpublish event | 200 | ADMIN |
| DELETE | `/api/v1/admin/events/{id}` | Delete event | 204 | ADMIN |
| GET | `/api/v1/admin/gallery` | List gallery images | 200 | ADMIN |
| POST | `/api/v1/admin/gallery` | Add gallery image | 201 | ADMIN |
| DELETE | `/api/v1/admin/gallery/{id}` | Delete gallery image | 204 | ADMIN |
| GET | `/api/v1/admin/settings` | Get arena settings | 200 | ADMIN |
| PUT | `/api/v1/admin/settings` | Update arena settings | 200 | ADMIN |
| GET | `/api/v1/admin/turfs` | List all turfs | 200 | ADMIN |
| GET | `/api/v1/admin/users` | List admin users | 200 | ADMIN |
| PATCH | `/api/v1/admin/users/{id}/active` | Enable/disable admin | 200 | ADMIN |
| GET | `/api/v1/admin/notifications` | Notification log (paged) | 200 | ADMIN |
| POST | `/api/v1/admin/notifications/broadcast` | Broadcast WhatsApp message | 200 | ADMIN |
| GET | `/api/v1/admin/contact-inquiries` | Contact inquiries (paged) | 200 | ADMIN |
| POST | `/api/v1/admin/media` | Upload media (multipart) | 201 | ADMIN |
| DELETE | `/api/v1/admin/media/{id}` | Delete media | 204 | ADMIN |

### 7.5 SPA Forwarding (not an API)

`SpaForwardingController` forwards React-Router paths (`/`, `/admin/**`, `/profile`, ...) to `forward:/index.html` so the bundled SPA handles client routing; `/api/**` and static files are excluded.

---

## 8. Interview Q&A

**Q1. How do you decide POST vs PUT vs PATCH here?**
POST creates (`201`) or triggers an action; PUT fully replaces a resource (profile/settings/event); PATCH applies a partial change (booking status, admin active flag). This matches REST semantics and is used consistently.

**Q2. Where does input validation happen?**
At the controller edge: `@Valid @RequestBody` for body DTOs (`MethodArgumentNotValidException`) and `@Validated` for query/path params (`ConstraintViolationException`). Stateful/cross-field rules live in services as `ApiException`.

**Q3. Why records for DTOs?**
Immutability, conciseness, and free `equals/hashCode/toString`. Validation annotations sit directly on record components; Lombok `@Builder` gives ergonomic construction for responses.

**Q4. How is a turf identified in the API?**
By its public `slug`, not the internal numeric id — even in admin search (`turfId` param is the slug). This avoids exposing DB ids and keeps URLs stable.

**Q5. How are large lists handled?**
Spring Data `Pageable` with bounded `page`/`size` params, returned as a `PagedResponse<T>` wrapper, with filtering via JPA `Specification`.
