# 17 — Exception Handling

> **Scope:** The centralized error-handling design: the global handler, custom exception, error-code catalog, validation handling, and the wire format. All claims cite real source.

---

## 1. Design Overview

The backend uses a **single, centralized** exception strategy built on Spring's RFC-7807 `ProblemDetail`:

| Element | Type | File |
| --- | --- | --- |
| Custom exception | `ApiException extends RuntimeException` | `exception/ApiException.java` |
| Error catalog | `ErrorCode` enum (status + default message) | `exception/ErrorCode.java` |
| Response factory | `ProblemDetailFactory` (uniform shape) | `exception/ProblemDetailFactory.java` |
| Global handler | `GlobalExceptionHandler` (`@RestControllerAdvice`) | `exception/GlobalExceptionHandler.java` |
| Security-layer mirrors | `RestAuthenticationEntryPoint` (401), `RestAccessDeniedHandler` (403) | `security/*` |

**Principle:** services throw a typed `ApiException(ErrorCode)`; controllers stay try/catch-free; the advice translates everything into a consistent JSON body. Framework/validation exceptions are handled explicitly so clients always get the same shape.

---

## 2. Custom Exception — `ApiException`

A lightweight unchecked exception carrying an `ErrorCode`. Two constructors: one using the code's default message, one with a caller-supplied message override.

```5:24:backend/src/main/java/in/maturfpark/exception/ApiException.java
@Getter
public class ApiException extends RuntimeException {

	private static final long serialVersionUID = -1145175761820686480L;

	private final ErrorCode errorCode;

	public ApiException(ErrorCode errorCode) {
		super(errorCode.defaultMessage());
		this.errorCode = errorCode;
	}

	public ApiException(ErrorCode errorCode, String message) {
		super(message);
		this.errorCode = errorCode;
	}
}
```

Typical usage in services:

```99:101:backend/src/main/java/in/maturfpark/service/BookingService.java
		Booking booking = bookingRepository.findByBookingCode(bookingCode)
				.orElseThrow(() -> new ApiException(ErrorCode.BOOKING_NOT_FOUND, "Booking not found: " + bookingCode));
```

Being a `RuntimeException`, it needs no `throws` clauses and rolls back `@Transactional` service methods by default.

---

## 3. Error Catalog — `ErrorCode`

Each constant binds an `HttpStatus` to a human default message, so the HTTP status is defined **once, centrally**, and reused by both the exception and the two security handlers.

```5:23:backend/src/main/java/in/maturfpark/exception/ErrorCode.java
public enum ErrorCode {

	TURF_NOT_FOUND(HttpStatus.NOT_FOUND, "Turf not found"),
	BOOKING_NOT_FOUND(HttpStatus.NOT_FOUND, "Booking not found"),
	SLOT_BLOCK_NOT_FOUND(HttpStatus.NOT_FOUND, "Slot block not found"),

	DATE_IN_PAST(HttpStatus.BAD_REQUEST, "Booking date cannot be in the past"),
	...
	SLOT_UNAVAILABLE(HttpStatus.CONFLICT, "One or more slots are already reserved"),
	DUPLICATE_BOOKING(HttpStatus.CONFLICT, "A booking already exists for these details"),

	UNAUTHORIZED(HttpStatus.UNAUTHORIZED, "Invalid credentials"), FORBIDDEN(HttpStatus.FORBIDDEN, "Access denied"),
```

### Status distribution (selected)

| HTTP | Example codes |
| --- | --- |
| 400 Bad Request | `DATE_IN_PAST`, `INVALID_DURATION`, `VALIDATION_ERROR`, `OTP_INVALID`, `OTP_EXPIRED`, `PASSWORD_MISMATCH` |
| 401 Unauthorized | `UNAUTHORIZED` |
| 403 Forbidden | `FORBIDDEN`, `MOBILE_NOT_VERIFIED` |
| 404 Not Found | `TURF_NOT_FOUND`, `BOOKING_NOT_FOUND`, `USER_NOT_FOUND`, `EVENT_NOT_FOUND`, `MEDIA_NOT_FOUND` |
| 409 Conflict | `SLOT_UNAVAILABLE`, `DUPLICATE_BOOKING`, `MOBILE_ALREADY_EXISTS`, `MEDIA_IN_USE` |
| 413 Payload Too Large | `MEDIA_TOO_LARGE` |
| 415 Unsupported Media Type | `MEDIA_UNSUPPORTED_TYPE` |
| 429 Too Many Requests | `OTP_MAX_ATTEMPTS`, `OTP_RESEND_TOO_SOON` |
| 502 Bad Gateway | `WHATSAPP_SEND_FAILED` |
| 500 Internal Server Error | `INTERNAL_ERROR` |

---

## 4. Response Shape — `ProblemDetailFactory`

Every error (from the advice *and* from the security handlers) is built here, guaranteeing a single wire format. It extends the standard `ProblemDetail` with `code` and `timestamp` properties and a stable `type` URI.

```16:23:backend/src/main/java/in/maturfpark/exception/ProblemDetailFactory.java
	public static ProblemDetail build(HttpStatus status, String code, String detail) {
		ProblemDetail pd = ProblemDetail.forStatusAndDetail(status, detail);
		pd.setTitle(code);
		pd.setType(URI.create(TYPE_BASE + code.toLowerCase().replace('_', '-')));
		pd.setProperty("code", code);
		pd.setProperty("timestamp", OffsetDateTime.now().toString());
		return pd;
	}
```

### Real JSON body (media type `application/problem+json`)

```json
{
  "type": "https://api.maturfpark.in/errors/booking-not-found",
  "title": "BOOKING_NOT_FOUND",
  "status": 404,
  "detail": "Booking not found: MATP-8F3K",
  "code": "BOOKING_NOT_FOUND",
  "timestamp": "2026-07-25T12:31:00.123+05:30"
}
```

- `title` / `code` = the `ErrorCode` name (machine-friendly, stable).
- `detail` = the specific message (may be the default or a caller override such as the booking code).
- `type` = a dereferenceable-looking URI derived from the code.

---

## 5. Global Handler — `GlobalExceptionHandler`

A `@RestControllerAdvice` (also `@Slf4j`) with focused `@ExceptionHandler`s. Order of responsibility, from most specific to catch-all:

| Handler | Exception | Result |
| --- | --- | --- |
| `handleApi` | `ApiException` | `ErrorCode.status()` + code + message |
| `handleValidation` | `MethodArgumentNotValidException` (`@Valid` body) | 400 `VALIDATION_ERROR`, field errors joined |
| `handleMalformedBody` | `HttpMessageNotReadableException` | 400 `VALIDATION_ERROR`, "Malformed request body" |
| `handleTypeMismatch` | `MethodArgumentTypeMismatchException` | 400 `VALIDATION_ERROR`, bad param name |
| `handleConstraintViolation` | `ConstraintViolationException` (`@Validated` params) | 400 `VALIDATION_ERROR`, path + message |
| `handleDataIntegrityViolation` | `DataIntegrityViolationException` | 409 `DATA_CONFLICT` (logged at WARN) |
| `handleOptimisticLock` | `ObjectOptimisticLockingFailureException` | 409 `CONCURRENT_UPDATE` |
| `handleUploadTooLarge` | `MaxUploadSizeExceededException` | 413 `MEDIA_TOO_LARGE` |
| `handleAccessDenied` | `AccessDeniedException` | 403 `FORBIDDEN` |
| `handleGeneric` | `Exception` (catch-all) | 500 `INTERNAL_ERROR` (logged at ERROR with stack) |

### The typed-exception handler (the common path)

```23:27:backend/src/main/java/in/maturfpark/exception/GlobalExceptionHandler.java
	@ExceptionHandler(ApiException.class)
	public ProblemDetail handleApi(ApiException ex) {
		ErrorCode code = ex.getErrorCode();
		return ProblemDetailFactory.build(code.status(), code.name(), ex.getMessage());
	}
```

### The catch-all (no stack traces leak to clients)

```81:86:backend/src/main/java/in/maturfpark/exception/GlobalExceptionHandler.java
	@ExceptionHandler(Exception.class)
	public ProblemDetail handleGeneric(Exception ex) {
		log.error("Unhandled exception", ex);
		return ProblemDetailFactory.build(HttpStatus.INTERNAL_SERVER_ERROR, ErrorCode.INTERNAL_ERROR.name(),
				ErrorCode.INTERNAL_ERROR.defaultMessage());
	}
```

The full stack is **logged** server-side but the client only sees the generic `INTERNAL_ERROR` message — good security hygiene.

---

## 6. Validation Exception Handling

Two distinct Bean-Validation failure types are both normalized to `400 VALIDATION_ERROR`, but with tailored detail extraction:

### 6.1 Body validation (`@Valid`)

```29:35:backend/src/main/java/in/maturfpark/exception/GlobalExceptionHandler.java
	@ExceptionHandler(MethodArgumentNotValidException.class)
	public ProblemDetail handleValidation(MethodArgumentNotValidException ex) {
		String detail = ex.getBindingResult().getFieldErrors().stream().map(this::formatFieldError)
				.collect(Collectors.joining("; "));
		return ProblemDetailFactory.build(HttpStatus.BAD_REQUEST, ErrorCode.VALIDATION_ERROR.name(),
				detail.isBlank() ? "Validation failed" : detail);
	}
```

Each field error is rendered as `field: message` and joined with `; `, e.g.:

```
"mobile: mobile must be a valid 10-digit Indian number; password: password must be 8-72 characters"
```

### 6.2 Param validation (`@Validated`)

```49:54:backend/src/main/java/in/maturfpark/exception/GlobalExceptionHandler.java
	@ExceptionHandler(ConstraintViolationException.class)
	public ProblemDetail handleConstraintViolation(ConstraintViolationException ex) {
		String detail = ex.getConstraintViolations().stream().map(v -> v.getPropertyPath() + ": " + v.getMessage())
				.collect(Collectors.joining("; "));
		return ProblemDetailFactory.build(HttpStatus.BAD_REQUEST, ErrorCode.VALIDATION_ERROR.name(), detail);
	}
```

---

## 7. Business vs Technical Exceptions

| Category | Source | How raised | Example |
| --- | --- | --- | --- |
| **Business/domain** | Service layer | `throw new ApiException(ErrorCode.X, msg)` | Invalid status transition, slot unavailable, OTP expired |
| **Validation** | Framework (edge) | Bean Validation | `@Pattern` on mobile, `@Min/@Max` on page size |
| **Data/technical** | Spring/JPA | Framework throws | `DataIntegrityViolationException` → 409, optimistic lock → 409 |
| **Security** | Filter chain | `AuthenticationException` / `AccessDeniedException` | 401 / 403 |
| **Unexpected** | Anywhere | Uncaught | Catch-all → 500 (logged) |

Concurrency example — the DB partial unique index is the source of truth; a lost race is translated to a friendly 409 in the service, not left as a raw data exception:

```35:40:backend/src/main/java/in/maturfpark/service/SlotReservationCoordinator.java
		try {
			slotReservationRepository.saveAll(reservations);
			slotReservationRepository.flush();
		} catch (DataIntegrityViolationException ex) {
			throw new ApiException(ErrorCode.SLOT_UNAVAILABLE, conflictMessage);
		}
```

---

## 8. Handling Outside the DispatcherServlet

Authentication/authorization failures are rejected **inside the security filter chain**, before the `DispatcherServlet`, so `@RestControllerAdvice` never sees them. To keep the contract uniform, the two security handlers reuse `ProblemDetailFactory` and serialize with the shared `ObjectMapper`:

```31:36:backend/src/main/java/in/maturfpark/security/RestAccessDeniedHandler.java
		var pd = ProblemDetailFactory.build(ErrorCode.FORBIDDEN.status(), ErrorCode.FORBIDDEN.name(),
				ErrorCode.FORBIDDEN.defaultMessage());
		response.setStatus(pd.getStatus());
		response.setContentType(MediaType.APPLICATION_JSON_VALUE);
		objectMapper.writeValue(response.getWriter(), pd);
```

> `GlobalExceptionHandler` also declares a fallback `AccessDeniedException` handler for the case where the exception is thrown *after* dispatch (e.g. by method security), giving full coverage.

---

## 9. End-to-End Flow

```mermaid
flowchart TD
    A[HTTP Request] --> B{Security filter chain}
    B -- "no/invalid token" --> C[RestAuthenticationEntryPoint\n401 ProblemDetail]
    B -- "wrong role" --> D[RestAccessDeniedHandler\n403 ProblemDetail]
    B -- authorized --> E[DispatcherServlet → Controller]
    E --> F{@Valid / @Validated}
    F -- invalid body --> G[MethodArgumentNotValidException]
    F -- invalid param --> H[ConstraintViolationException]
    F -- ok --> I[Service layer]
    I -- business rule fails --> J[throw ApiException ErrorCode]
    I -- DB conflict --> K[DataIntegrityViolationException]
    I -- unexpected --> L[Exception]
    G & H & J & K & L --> M[GlobalExceptionHandler\n@RestControllerAdvice]
    M --> N[ProblemDetailFactory.build\nstatus + code + detail + timestamp]
    C & D & N --> O[application/problem+json to client]
    style M fill:#e3f2fd,stroke:#1565c0
    style N fill:#e8f5e9,stroke:#2e7d32
```

---

## 10. Strengths & Notes

**Strengths**
- Single wire format across dispatcher and filter-chain errors (RFC-7807).
- Status codes centralized in one enum → no scattered `ResponseEntity.status(...)`.
- Controllers are clean (no try/catch); services throw typed exceptions.
- No stack traces or internal messages leak (`handleGeneric` returns generic text; prod sets `include-message: never`).

**Minor notes**
- `DATA_CONFLICT` and `CONCURRENT_UPDATE` are raw string codes in the handler rather than `ErrorCode` constants — a small consistency gap (see `21-Code-Review.md`).
- `ErrorCode` carries `DUPLICATE_BOOKING`, `INVALID_NAME`, etc. Verify each is actually thrown; unused codes are cheap but add noise.

---

## 11. Interview Q&A

**Q1. What is the standard error contract?**
An RFC-7807 `ProblemDetail` (`application/problem+json`) with `type`, `title`, `status`, `detail`, plus custom `code` and `timestamp`. Built centrally by `ProblemDetailFactory`.

**Q2. How does a service signal a "not found"?**
It throws `new ApiException(ErrorCode.X_NOT_FOUND, "…")`. `ErrorCode` maps it to `404`, and `GlobalExceptionHandler#handleApi` renders the body.

**Q3. Why is there error handling in the security package if there's already a `@RestControllerAdvice`?**
Because auth failures are rejected by the filter chain *before* the DispatcherServlet, so the advice never runs for them. `RestAuthenticationEntryPoint`/`RestAccessDeniedHandler` reuse the same factory to keep 401/403 identical in shape.

**Q4. How are validation errors surfaced?**
Body validation (`@Valid`) → `MethodArgumentNotValidException`; param validation (`@Validated`) → `ConstraintViolationException`. Both become `400 VALIDATION_ERROR` with a `field: message` (or `path: message`) detail string.

**Q5. Do internal errors leak sensitive data?**
No. The catch-all logs the full stack server-side but returns only the generic `INTERNAL_ERROR` message. Prod additionally disables `include-message`/`include-stacktrace`.

**Q6. How is a concurrent double-booking handled?**
A DB partial unique index rejects the second insert; `SlotReservationCoordinator` catches the `DataIntegrityViolationException` and rethrows `ApiException(SLOT_UNAVAILABLE)` → 409.
