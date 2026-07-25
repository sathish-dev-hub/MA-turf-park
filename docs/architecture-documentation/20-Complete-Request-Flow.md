# 20 — Complete Request Flow (End to End)

> **Scope:** The generic lifecycle of any request in MA Turf Park, from a React component through the frontend HTTP client, across the Spring Boot security + MVC stack, into services, Spring Data JPA / Hibernate, PostgreSQL, and back out as JSON. Verified against source.

---

## 1. Confirmed HTTP Client

The frontend does **not** use Axios. It uses a **custom `apiFetch` wrapper over the native `fetch`** in `frontend/src/lib/api.js`, plus an `apiUpload` variant for multipart uploads.

Responsibilities of `apiFetch`:
- Prepends the base URL (`VITE_API_BASE_URL` or `http://localhost:8080/api/v1`).
- Sets `Accept: application/json`, and `Content-Type: application/json` only when a body is present.
- Attaches the bearer token: an explicit `token` (customer JWT) wins; otherwise `auth:true` falls back to the stored admin token (`ssa_admin_token`).
- Returns `null` for `204`, JSON-parses otherwise.
- On non-2xx, throws a typed `ApiError(message, status, code)` derived from the RFC 7807 body (`detail`/`title`/`code`).

```33:62:frontend/src/lib/api.js
export async function apiFetch(path, { method = 'GET', body, auth = false, token } = {}) {
  const headers = { Accept: 'application/json' }
  if (body !== undefined) headers['Content-Type'] = 'application/json'
  const bearer = token || (auth ? getToken() : null)
  if (bearer) headers.Authorization = `Bearer ${bearer}`

  let res
  try {
    res = await fetch(`${BASE_URL}${path}`, {
      method,
      headers,
      body: body !== undefined ? JSON.stringify(body) : undefined,
    })
  } catch (networkError) {
    throw new ApiError('Cannot reach the server. Is the backend running?', 0, 'NETWORK_ERROR')
  }

  if (res.status === 204) return null

  const text = await res.text()
  const data = text ? safeParse(text) : null

  if (!res.ok) {
    const message = data?.detail || data?.title || `Request failed (${res.status})`
    throw new ApiError(message, res.status, data?.code)
  }
  return data
}
```

---

## 2. Layered Architecture

```mermaid
flowchart TD
    subgraph Browser["React SPA (Vite)"]
        C[Component / Page]
        CTX[Context: Auth / Booking]
        SVC[services/*.js]
        API[lib/api.js apiFetch/apiUpload]
        LS[(localStorage tokens)]
        C --> CTX --> SVC --> API
        API <--> LS
    end

    API -->|HTTP + JSON + Bearer| CORS[CORS filter]

    subgraph Backend["Spring Boot"]
        CORS --> JWT[JwtAuthFilter]
        JWT --> AUTHZ[SecurityFilterChain authorizeHttpRequests]
        AUTHZ --> CTRL[@RestController]
        CTRL --> SERV[@Service business logic @Transactional]
        SERV --> REPO[Spring Data JPA Repository]
        REPO --> HIB[Hibernate / JPA]
        HIB --> DB[(PostgreSQL)]
        SERV --> MAP[DTO Mapper]
        CTRL --> ADVICE[GlobalExceptionHandler @RestControllerAdvice]
    end

    DB --> HIB --> REPO --> SERV --> MAP --> CTRL -->|JSON| API --> C
    ADVICE -->|RFC 7807 ProblemDetail| API
```

Package layout (backend): `controller/*` → `service/*` → `domain/repository/*` → `domain/entity/*`; DTOs in `dto/{request,response,mapper}`; security in `security/*`; config in `config/*`; errors in `exception/*`.

---

## 3. Full Request Lifecycle — Sequence Diagram

```mermaid
sequenceDiagram
    autonumber
    actor U as User
    participant Cmp as React Component
    participant Ctx as Context (Auth/Booking)
    participant Svc as services/*.js
    participant Api as lib/api.js (apiFetch)
    participant Net as fetch()
    participant Cors as CORS (SecurityConfig)
    participant Jwt as JwtAuthFilter
    participant Authz as authorizeHttpRequests
    participant Ctl as @RestController
    participant Val as Bean Validation (@Valid)
    participant Srv as @Service (@Transactional)
    participant Repo as JpaRepository
    participant Hib as Hibernate
    participant DB as PostgreSQL
    participant Map as DTO Mapper
    participant Adv as GlobalExceptionHandler

    U->>Cmp: interaction (click/submit)
    Cmp->>Ctx: call context action
    Ctx->>Svc: service function(args)
    Svc->>Api: apiFetch(path, {method, body, auth/token})
    Api->>Net: fetch(BASE_URL+path, headers+Bearer)
    Net->>Cors: HTTP request
    Cors->>Jwt: (CORS ok / preflight handled)
    Jwt->>Jwt: resolve Bearer → parse JWT → set SecurityContext
    Jwt->>Authz: continue filter chain
    Authz->>Authz: match route vs role rules
    alt not authorized
        Authz-->>Api: 401/403 (RestAuthEntryPoint / AccessDeniedHandler)
        Api-->>Svc: throw ApiError
    else authorized
        Authz->>Ctl: dispatch handler method
        Ctl->>Val: @Valid @RequestBody / params
        alt validation fails
            Val-->>Adv: MethodArgumentNotValidException
            Adv-->>Api: 400 ProblemDetail (VALIDATION_ERROR)
        else valid
            Ctl->>Srv: service call
            Srv->>Repo: repository method
            Repo->>Hib: JPQL/derived query / persist
            Hib->>DB: SQL (SELECT/INSERT/UPDATE)
            DB-->>Hib: rows / generated keys
            Hib-->>Repo: entities
            Repo-->>Srv: entities
            Srv->>Map: entity → DTO (record)
            Map-->>Srv: response DTO
            Srv-->>Ctl: DTO (tx commits on return)
            Ctl-->>Api: 2xx JSON (Jackson serialization)
            Api-->>Svc: parsed data
            Svc-->>Ctx: result
            Ctx-->>Cmp: state update → re-render
            Cmp-->>U: UI reflects result
        end
    end
    alt business error anywhere in service
        Srv-->>Adv: ApiException(ErrorCode)
        Adv-->>Api: mapped status + ProblemDetail(code, detail)
        Api-->>Cmp: ApiError → toast / branch
    end
```

---

## 4. Stage-by-Stage Detail

### Stage 1 — React component → context → service
Components call a context action (e.g. `useAuth().login`, `useBookings().createBooking`), which delegates to a thin service module in `services/*.js`. Services are the only place that know endpoint paths.

### Stage 2 — `apiFetch` transport
`apiFetch` (or `apiUpload` for files) builds the URL, headers, and bearer, then calls `fetch`. Network failures become `ApiError(..., 0, 'NETWORK_ERROR')`.

### Stage 3 — CORS
`SecurityConfig.corsConfigurationSource()` allows origin **patterns** (so any Vite dev port works), methods `GET/POST/PATCH/PUT/DELETE/OPTIONS`, all headers, with credentials:

```68:81:backend/src/main/java/in/maturfpark/config/SecurityConfig.java
	public CorsConfigurationSource corsConfigurationSource() {
		CorsConfiguration config = new CorsConfiguration();
		config.setAllowedOriginPatterns(
				Arrays.stream(corsProperties.allowedOrigins().split(",")).map(String::trim).toList());
		config.setAllowedMethods(List.of("GET", "POST", "PATCH", "PUT", "DELETE", "OPTIONS"));
		config.setAllowedHeaders(List.of("*"));
		config.setAllowCredentials(true);
		UrlBasedCorsConfigurationSource source = new UrlBasedCorsConfigurationSource();
		source.registerCorsConfiguration("/**", config);
		return source;
	}
```

### Stage 4 — `JwtAuthFilter`
A `OncePerRequestFilter` (registered via `addFilterBefore(..., UsernamePasswordAuthenticationFilter.class)`; its auto-registration is disabled by a `FilterRegistrationBean` so it only runs inside the chain). It extracts the `Bearer` token, parses it with `JwtTokenProvider`, and installs a `UserPrincipal` (`type=USER`) or `AdminPrincipal` (`type=ADMIN`) into the `SecurityContext`. Expired/invalid tokens clear the context.

### Stage 5 — Authorization
`authorizeHttpRequests` matches the path/method against role rules (see [`09-Admin-Module.md`](./09-Admin-Module.md) §1). Failures are answered by `RestAuthenticationEntryPoint` (401) or `RestAccessDeniedHandler` (403). The API is **stateless** (`SessionCreationPolicy.STATELESS`), CSRF disabled.

### Stage 6 — Controller + validation
`@RestController` handlers under `controller/**` receive `@Valid @RequestBody` DTOs and typed params. Bean-validation failures are turned into `400 VALIDATION_ERROR` by `GlobalExceptionHandler`.

### Stage 7 — Service (`@Transactional`)
Business logic lives in `service/*`. Methods are `@Transactional` (or `readOnly=true` for reads). Services orchestrate repositories, other services, mappers, and cross-cutting helpers (`AuditService`, `NotificationService`). The transaction commits when the method returns normally and rolls back on a runtime exception.

### Stage 8 — Repository + Hibernate + DB
`domain/repository/*` are Spring Data JPA interfaces (`JpaRepository`, `JpaSpecificationExecutor`). Hibernate translates derived/JPQL/Specification queries to SQL against PostgreSQL and maps `@Entity` rows back. Identity keys use `GenerationType.IDENTITY`; `Booking` uses an `@Version` column for optimistic locking.

### Stage 9 — DTO mapping + serialization
Entities are converted to response DTOs (Java `record`s, often Lombok `@Builder`) by mappers in `dto/mapper/*` (e.g. `BookingMapper`, `UserMapper`). Jackson serializes the DTO to JSON. `204 No Content` is returned for void deletes.

### Stage 10 — Error path
Any `ApiException(ErrorCode)` (or framework exception) is caught by `GlobalExceptionHandler` and rendered as an RFC 7807 `ProblemDetail` with `status`, `title`/machine `code`, and `detail`:

```23:35:backend/src/main/java/in/maturfpark/exception/GlobalExceptionHandler.java
	@ExceptionHandler(ApiException.class)
	public ProblemDetail handleApi(ApiException ex) {
		ErrorCode code = ex.getErrorCode();
		return ProblemDetailFactory.build(code.status(), code.name(), ex.getMessage());
	}

	@ExceptionHandler(MethodArgumentNotValidException.class)
	public ProblemDetail handleValidation(MethodArgumentNotValidException ex) {
		String detail = ex.getBindingResult().getFieldErrors().stream().map(this::formatFieldError)
				.collect(Collectors.joining("; "));
		return ProblemDetailFactory.build(HttpStatus.BAD_REQUEST, ErrorCode.VALIDATION_ERROR.name(),
				detail.isBlank() ? "Validation failed" : detail);
	}
```

Other handlers cover data-integrity (`409 DATA_CONFLICT`), optimistic-lock (`409 CONCURRENT_UPDATE`), oversized upload (`413`), access-denied (`403`), and a catch-all (`500 INTERNAL_ERROR`).

---

## 5. Worked Example — Create Booking (public POST)

| Stage | Concrete artifact |
| --- | --- |
| Component | `Booking.jsx` `handleSubmit` |
| Context | `BookingContext.createBooking` |
| Service | `bookingService.createBooking` → `apiFetch('/bookings', { method:'POST', body })` |
| Transport | `POST http://localhost:8080/api/v1/bookings` (no bearer — route is `permitAll`) |
| Filter/Authz | `JwtAuthFilter` no-ops; `POST /api/v1/bookings` permitted |
| Controller | `BookingController.createBooking(@Valid CreateBookingRequest)` |
| Service | `BookingService.createBooking(request, WEB)` (`@Transactional`) |
| Repos | `TurfRepository`, `BookingRepository`, `SlotReservationRepository` |
| DB | `INSERT bookings`, `INSERT slot_reservations` (unique index guards races) |
| Mapper | `BookingMapper.toPublicResponse` → `BookingResponse` |
| Response | `201 Created` JSON incl. `whatsappUrl` |
| Back in UI | modal shown, `window.open(whatsappUrl)`, availability refreshed |

## 6. Worked Example — My Bookings (authenticated GET)

| Stage | Concrete artifact |
| --- | --- |
| Component | `Dashboard.jsx` poll (`getMyBookings(token)`) |
| Transport | `GET /api/v1/user/bookings`, `Authorization: Bearer <customer JWT>` (explicit `token`) |
| Filter | `JwtAuthFilter` → `UserPrincipal` + `ROLE_USER` |
| Authz | `/api/v1/user/**` requires `ROLE_USER` |
| Controller | `UserBookingController.myBookings()` → `SecurityUtil.currentUser().mobileNumber()` |
| Service/Repo | `BookingService.listForMobile` → `BookingRepository.findByCustomerMobile...` |
| Response | `List<BookingResponse>` JSON → cards re-render |

---

## 7. Cross-Cutting Concerns

| Concern | Where |
| --- | --- |
| AuthN | `JwtAuthFilter`, `JwtTokenProvider`, `SecurityUtil` |
| AuthZ | `SecurityConfig.authorizeHttpRequests`, `@EnableMethodSecurity` |
| CORS | `SecurityConfig.corsConfigurationSource` (`CorsProperties`) |
| Validation | Jakarta Bean Validation (`@Valid`) + `GlobalExceptionHandler` |
| Errors | `ApiException` + `ErrorCode` → RFC 7807 `ProblemDetail` (`ProblemDetailFactory`) |
| Transactions | `@Transactional` on services (`REQUIRES_NEW` for OTP verify) |
| Concurrency | DB partial unique index (reservations) + `@Version` (bookings) |
| Auditing | `AuditService` → `audit_logs` |
| Notifications | `NotificationService` + `WhatsAppClient` (Meta Cloud API / logged in dev) |
| Logging | SLF4J/Lombok `@Slf4j`; `RequestLoggingConfig` |
| Scheduling | `EventLifecycleScheduler` (event expiry) |
| Static/SPA | `SpaForwardingController` forwards non-API routes to the SPA |

---

## 8. Key Takeaways

1. The HTTP client is a **custom `fetch` wrapper (`apiFetch`/`apiUpload`)** — no Axios.
2. Requests always pass **CORS → `JwtAuthFilter` → authorization → controller**; the API is **stateless JWT**.
3. Business logic and transactions live in **services**; DAOs are **Spring Data JPA repositories** over Hibernate.
4. Responses are **DTO records** serialized by Jackson; errors are **RFC 7807 ProblemDetail** surfaced to the UI as `ApiError`.
5. Consistency is protected by **DB unique indexes** and **optimistic `@Version` locking**.
