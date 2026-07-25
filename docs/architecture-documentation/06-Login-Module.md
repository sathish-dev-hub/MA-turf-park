# 06 — Login Module

> **Scope:** End-to-end sign-in for **customers** (mobile + password) and **admins** (mobile/username + password). Traced from the React login screen through the Spring Boot security stack to PostgreSQL and back.
>
> **Verified against source** — every class, file, endpoint, and storage key named below exists in the repository.

---

## 1. Confirmed Authentication Mechanism

MA Turf Park uses **classic password authentication** (BCrypt-hashed passwords), **not** OTP-based login.

| Actor | Identifier | Credential | Endpoint | Token type claim |
| --- | --- | --- | --- | --- |
| Customer | 10-digit `mobileNumber` | Password (BCrypt) | `POST /api/v1/auth/login` | `type = USER` |
| Admin | `username` (seeded as a mobile number) | Password (BCrypt) | `POST /api/v1/admin/auth/login` | `type = ADMIN` |

OTP (WhatsApp) is used **only** for *registration mobile verification* and *forgot-password reset* — never as the primary login factor. See [`07-Registration-Module.md`](./07-Registration-Module.md).

A notable UX detail: the public login screen (`Auth.jsx`) tries the **customer** login first; if that fails it transparently retries the **admin** login with the same credentials, so a single form serves both audiences.

Sessions are **stateless JWT** (`SessionCreationPolicy.STATELESS`) — no server-side session, no cookies. The token travels in the `Authorization: Bearer <jwt>` header.

---

## 2. Components Involved

### Frontend (`frontend/src/`)

| File | Responsibility |
| --- | --- |
| `pages/Auth.jsx` | Login/Register/Verify/Forgot/Reset UI. Handles the customer→admin fallback. |
| `pages/admin/AdminLogin.jsx` | Dedicated admin login route (`/admin/login`). |
| `context/AuthContext.jsx` | Customer session state; persists token in `localStorage` (`maturf_user_token`, `maturf_user`). |
| `context/BookingContext.jsx` | Admin session state; persists admin token via `lib/api.js` (`ssa_admin_token`). |
| `services/authService.js` | Customer auth HTTP calls (`login`, `register`, `verifyOtp`, …). |
| `services/adminService.js` | Admin auth + admin data HTTP calls (`login`, …). |
| `lib/api.js` | `apiFetch` wrapper (base URL, JSON, bearer, RFC 7807 errors). |
| `components/RequireAuth.jsx` | Route guard for customer-only pages. |
| `components/RequireAdmin.jsx` | Route guard for the admin area. |

### Backend (`backend/src/main/java/in/maturfpark/`)

| File | Layer | Responsibility |
| --- | --- | --- |
| `controller/publicapi/AuthController.java` | Controller | `/api/v1/auth/**` customer auth endpoints. |
| `controller/admin/AdminAuthController.java` | Controller | `/api/v1/admin/auth/login`. |
| `service/UserAuthService.java` | Service | Customer login/register/reset business logic. |
| `service/AdminAuthService.java` | Service | Admin login business logic. |
| `security/JwtTokenProvider.java` | Security | Builds & parses HS256 JWTs. |
| `security/JwtAuthFilter.java` | Security | Per-request bearer parsing → `SecurityContext`. |
| `security/UserPrincipal.java` / `AdminPrincipal.java` | Security | Authenticated principals. |
| `security/SecurityUtil.java` | Security | Reads the current principal from the context. |
| `security/RestAuthenticationEntryPoint.java` | Security | 401 responder (RFC 7807). |
| `security/RestAccessDeniedHandler.java` | Security | 403 responder. |
| `config/SecurityConfig.java` | Config | Filter chain, route authorization, CORS, `BCryptPasswordEncoder`. |
| `config/AuthConfig.java` | Config | Wires OTP/WhatsApp/Google props + WhatsApp `RestClient` (not login itself). |
| `config/JwtProperties.java` | Config | `app.security.jwt.*` (secret, expirationSeconds, issuer). |
| `config/AdminSeeder.java` | Config | Seeds the default admin on startup. |
| `domain/entity/User.java` | Entity | `users` table. |
| `domain/entity/AdminUser.java` | Entity | `admin_users` table. |
| `domain/repository/UserRepository.java` | Repository | `findByMobileNumber`. |
| `domain/repository/AdminUserRepository.java` | Repository | `findByUsername`, `existsByUsername`. |
| `dto/request/UserLoginRequest.java` / `AdminLoginRequest.java` | DTO | Request bodies. |
| `dto/response/AuthResponse.java` / `AdminLoginResponse.java` | DTO | Response bodies (`accessToken`, `expiresIn`, `user`). |
| `dto/mapper/UserMapper.java` | Mapper | `User` → `AuthResponse.UserSummary`. |
| `exception/GlobalExceptionHandler.java` | Cross-cutting | Maps exceptions → RFC 7807 `ProblemDetail`. |

---

## 3. Customer Login — Sequence Diagram

```mermaid
sequenceDiagram
    autonumber
    actor U as Customer
    participant AJSX as Auth.jsx
    participant AS as authService.js
    participant API as lib/api.js (apiFetch)
    participant JF as JwtAuthFilter
    participant SC as SecurityConfig chain
    participant AC as AuthController
    participant UAS as UserAuthService
    participant PE as BCryptPasswordEncoder
    participant UR as UserRepository
    participant DB as PostgreSQL (users)
    participant JTP as JwtTokenProvider
    participant CTX as AuthContext.jsx

    U->>AJSX: Enter mobile + password, submit
    AJSX->>AS: login(mobile, password)
    AS->>API: apiFetch('/auth/login', POST, body)
    API->>JF: HTTP POST /api/v1/auth/login (no bearer)
    JF->>SC: no token → continue (route permitAll)
    SC->>AC: login(UserLoginRequest)
    AC->>UAS: login(request)
    UAS->>UR: findByMobileNumber(mobile) + filter(active)
    UR->>DB: SELECT * FROM users WHERE mobile_number = ?
    DB-->>UR: User row
    UR-->>UAS: User
    UAS->>PE: matches(rawPassword, passwordHash)
    PE-->>UAS: true / false
    alt password mismatch or inactive
        UAS-->>AC: throw ApiException(UNAUTHORIZED)
        AC-->>API: 401 ProblemDetail
        API-->>AJSX: throw ApiError(401)
    else mobile not verified
        UAS-->>AC: throw ApiException(MOBILE_NOT_VERIFIED)
        AC-->>API: 401 (code=MOBILE_NOT_VERIFIED)
        API-->>AJSX: ApiError → switch to OTP verify view
    else success
        UAS->>UAS: user.setLastLoginAt(now)
        UAS->>JTP: generateUserToken(id, mobile, fullName)
        JTP-->>UAS: signed JWT (type=USER)
        UAS-->>AC: AuthResponse(accessToken, expiresIn, user)
        AC-->>API: 200 JSON
        API-->>AS: parsed body
        AS-->>AJSX: AuthResponse
        AJSX->>CTX: applyAuth(res) → persist token+user
        CTX-->>AJSX: session set (isAuthenticated=true)
        AJSX->>U: navigate to destination (home / requested page)
    end
```

---

## 4. Step-by-Step Flow (Customer)

### 4.1 React → Frontend service

`Auth.jsx` `handleLogin` validates the mobile (`/^[6-9]\d{9}$/`) and a non-empty password client-side, then calls `login()` from `AuthContext`:

```62:65:frontend/src/context/AuthContext.jsx
  const login = useCallback(
    async (mobile, password) => applyAuth(await authService.login(mobile, password)),
    [applyAuth],
  )
```

`authService.login` issues the request through `apiFetch`:

```14:15:frontend/src/services/authService.js
export const login = (mobile, password) =>
  apiFetch('/auth/login', { method: 'POST', body: { mobile, password } })
```

`apiFetch` prepends `VITE_API_BASE_URL` (default `http://localhost:8080/api/v1`), serializes JSON, and — on a non-2xx — throws an `ApiError` carrying `status` and the backend `code`.

### 4.2 Security chain

The request hits `JwtAuthFilter` first (registered via `addFilterBefore` in `SecurityConfig`). With no bearer token present, the filter simply continues. `SecurityConfig` permits `/api/v1/auth/**` for everyone:

```43:50:backend/src/main/java/in/maturfpark/config/SecurityConfig.java
				.authorizeHttpRequests(auth -> auth.requestMatchers("/api/v1/admin/auth/**").permitAll()
						.requestMatchers("/api/v1/admin/**").hasRole("ADMIN").requestMatchers("/api/v1/auth/**")
						.permitAll().requestMatchers("/api/v1/user/**").hasRole("USER")
						.requestMatchers(HttpMethod.GET, "/api/v1/**").permitAll()
						...
				.addFilterBefore(jwtAuthFilter, UsernamePasswordAuthenticationFilter.class);
```

### 4.3 Controller → Service

`AuthController.login` delegates straight to `UserAuthService.login`. The service performs the **password check** and status guards:

```112:127:backend/src/main/java/in/maturfpark/service/UserAuthService.java
	public AuthResponse login(UserLoginRequest request) {
		String mobile = request.mobile().trim();
		User user = userRepository.findByMobileNumber(mobile).filter(u -> Boolean.TRUE.equals(u.getActive()))
				.orElseThrow(() -> new ApiException(ErrorCode.UNAUTHORIZED, "Invalid mobile or password"));

		if (!passwordEncoder.matches(request.password(), user.getPasswordHash())) {
			throw new ApiException(ErrorCode.UNAUTHORIZED, "Invalid mobile or password");
		}
		if (!Boolean.TRUE.equals(user.getMobileVerified())) {
			throw new ApiException(ErrorCode.MOBILE_NOT_VERIFIED, "Please verify your mobile number before logging in");
		}

		user.setLastLoginAt(OffsetDateTime.now());
		return buildAuthResponse(user);
	}
```

**Password check:** `PasswordEncoder.matches(raw, hash)` — the bean is a `BCryptPasswordEncoder` from `SecurityConfig`. Passwords are stored only as BCrypt hashes in `users.password_hash`.

### 4.4 Repository → DB

`UserRepository.findByMobileNumber(String)` is a Spring Data JPA derived query against the `users` table. `mobile_number` is `NOT NULL UNIQUE (length 10)`, so it maps 1:1 to an account.

### 4.5 JWT generation

`buildAuthResponse` calls `JwtTokenProvider.generateUserToken`:

```33:42:backend/src/main/java/in/maturfpark/security/JwtTokenProvider.java
	public String generateUserToken(Long userId, String mobileNumber, String fullName) {
		return buildToken(userId, TYPE_USER, Map.of("mobile", mobileNumber, "fullName", fullName));
	}

	private String buildToken(Long subjectId, String type, Map<String, Object> extraClaims) {
		Date now = new Date();
		Date expiry = new Date(now.getTime() + properties.expirationSeconds() * 1000);
		return Jwts.builder().subject(String.valueOf(subjectId)).issuer(properties.issuer()).claim("type", type)
				.claims(extraClaims).issuedAt(now).expiration(expiry).signWith(key, Jwts.SIG.HS256).compact();
	}
```

| JWT element | Value |
| --- | --- |
| `sub` | User id |
| `iss` | `app.security.jwt.issuer` |
| `type` | `USER` (or `ADMIN`) — how `JwtAuthFilter` picks the principal |
| `mobile`, `fullName` | Customer claims (`username`, `role` for admin) |
| `iat` / `exp` | Now / now + `expirationSeconds` |
| Signature | HS256 with key derived from Base64-decoded `app.security.jwt.secret` |

### 4.6 Response → Frontend session

The controller serializes `AuthResponse`:

```11:17:backend/src/main/java/in/maturfpark/dto/response/AuthResponse.java
public record AuthResponse(String accessToken, long expiresIn, UserSummary user) {

	@Builder
	public record UserSummary(Long id, String fullName, String email, String mobileNumber, boolean mobileVerified,
			Long profileImageId, OffsetDateTime memberSince) {
	}
}
```

`AuthContext.applyAuth` stores the token and user summary:

```43:48:frontend/src/context/AuthContext.jsx
  const applyAuth = useCallback((res) => {
    setToken(res.accessToken)
    setUser(res.user)
    persistSession(res.accessToken, res.user)
    return res
  }, [])
```

### 4.7 Token storage (important nuance)

There are **two independent token stores** in `localStorage`:

| Key | Written by | Used for |
| --- | --- | --- |
| `maturf_user_token` | `AuthContext.jsx` | Customer JWT. Passed explicitly as `apiFetch(..., { token })` for `/user/**` calls. |
| `maturf_user` | `AuthContext.jsx` | Cached customer profile summary. |
| `ssa_admin_token` | `lib/api.js` (`setToken`) | Admin JWT. Auto-attached when a call uses `{ auth: true }`. |

`apiFetch` resolves the bearer as: explicit `token` wins, else `auth:true` falls back to the admin token:

```36:39:frontend/src/lib/api.js
  // An explicit `token` (e.g. the customer JWT) wins; otherwise `auth: true`
  // falls back to the stored admin token.
  const bearer = token || (auth ? getToken() : null)
  if (bearer) headers.Authorization = `Bearer ${bearer}`
```

---

## 5. Admin Login

`AdminLogin.jsx` (route `/admin/login`) posts to `POST /api/v1/admin/auth/login`. `BookingContext.login` stores the returned token via `setToken` (`ssa_admin_token`).

```25:42:backend/src/main/java/in/maturfpark/service/AdminAuthService.java
	public AdminLoginResponse login(AdminLoginRequest request) {
		AdminUser admin = adminUserRepository.findByUsername(request.username()).filter(AdminUser::getActive)
				.orElseThrow(() -> new ApiException(ErrorCode.UNAUTHORIZED, "Invalid username or password"));

		if (!passwordEncoder.matches(request.password(), admin.getPasswordHash())) {
			throw new ApiException(ErrorCode.UNAUTHORIZED, "Invalid username or password");
		}

		admin.setLastLoginAt(OffsetDateTime.now());

		String token = tokenProvider.generateToken(admin.getId(), admin.getUsername(), admin.getRole().name());
		...
	}
```

The default admin is created at boot by `AdminSeeder` from `app.admin.default-mobile` / `default-password` (role `SUPER_ADMIN`), and logs a warning to change the password.

### Customer→Admin fallback in the shared login form

```158:167:frontend/src/pages/Auth.jsx
      // Not a customer — the same mobile + password may be an ADMIN account.
      // Fall back to the admin login and route to the control center.
      try {
        await adminLogin(form.mobile.trim(), form.password)
        toast.success('Welcome, admin!')
        navigate('/admin/dashboard', { replace: true })
        return
      } catch {
```

---

## 6. Authenticated Request Validation (every subsequent call)

Once logged in, protected calls carry the JWT. `JwtAuthFilter` parses it and installs the principal:

```45:57:backend/src/main/java/in/maturfpark/security/JwtAuthFilter.java
				UsernamePasswordAuthenticationToken authentication = JwtTokenProvider.TYPE_USER.equals(type)
						? buildUserAuthentication(id, claims)
						: buildAdminAuthentication(id, claims);

				authentication.setDetails(new WebAuthenticationDetailsSource().buildDetails(request));
				SecurityContextHolder.getContext().setAuthentication(authentication);
			} catch (ExpiredJwtException ex) {
				log.debug("Rejected expired JWT for request {}", request.getRequestURI());
				SecurityContextHolder.clearContext();
			} catch (JwtException | IllegalArgumentException ex) {
				log.warn("Rejected invalid JWT for request {}: {}", request.getRequestURI(), ex.getMessage());
```

- `type=USER` → `UserPrincipal` with authority `ROLE_USER`.
- `type=ADMIN` → `AdminPrincipal` with `ROLE_ADMIN` + `ROLE_<role>`.
- Expired/invalid tokens clear the context (request proceeds unauthenticated → 401 at the entry point for protected routes).

`SecurityUtil.currentUser()` / `currentAdmin()` later read these principals inside controllers/services.

---

## 7. Error Handling

`GlobalExceptionHandler` (`@RestControllerAdvice`) converts exceptions to RFC 7807 `ProblemDetail` JSON. `ApiException` carries an `ErrorCode` whose `status()` and `name()` become the HTTP status and machine `code`. The frontend `ApiError` surfaces `detail`/`title` as the message and `code` for branching (e.g. `MOBILE_NOT_VERIFIED` triggers the OTP path).

| Scenario | ErrorCode | HTTP |
| --- | --- | --- |
| Wrong mobile/password, inactive | `UNAUTHORIZED` | 401 |
| Account exists but unverified | `MOBILE_NOT_VERIFIED` | 401 |
| Missing/invalid bearer on protected route | (entry point) | 401 |
| Wrong role for route | `FORBIDDEN` | 403 |

---

## 8. Key Takeaways

1. **Password-based login** with BCrypt; JWT (HS256) issued on success; fully stateless.
2. **Two token stores** in the browser (`maturf_user_token` for customers, `ssa_admin_token` for admins) — the same `apiFetch` handles both via the `token` vs `auth` options.
3. A single public form supports both audiences via a **customer→admin fallback**.
4. OTP is **verification/reset only**, never the login credential.
