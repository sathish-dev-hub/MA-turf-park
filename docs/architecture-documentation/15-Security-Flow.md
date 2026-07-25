# 15 — Security Flow

> **Scope:** Spring Security configuration for the MA Turf Park backend (`backend/`).
> Everything below is derived from the real source; file/line citations are given so each claim is verifiable.

---

## 1. Executive Summary

| Concern | Implementation (confirmed from code) |
| --- | --- |
| Framework | Spring Boot 3.3.4, Spring Security 6 (`pom.xml`) |
| Authentication style | **Stateless JWT** (no server session) — `SessionCreationPolicy.STATELESS` |
| Token library | `io.jsonwebtoken:jjwt` 0.12.6 (`JwtTokenProvider`) |
| Signing algorithm | **HS256** (HMAC-SHA256) with a Base64-decoded shared secret |
| Token transport | `Authorization: Bearer <token>` header |
| Password hashing | **BCrypt** — `BCryptPasswordEncoder` bean (`SecurityConfig#passwordEncoder`) |
| OTP hashing | Also BCrypt (same encoder, `OtpService`) |
| Authorization model | Two principals — `ROLE_USER` (customers) and `ROLE_ADMIN` (+ role-specific authority) |
| Method security | `@EnableMethodSecurity` enabled (annotation-based checks available) |
| CSRF | Disabled (stateless token API) |
| CORS | Explicit `CorsConfigurationSource` with origin **patterns** + credentials |

**Confirmed:** password encryption is **BCrypt**, and authentication is **stateless JWT (HS256) via a custom `JwtAuthFilter`**.

---

## 2. Key Classes

| Class | Path | Responsibility |
| --- | --- | --- |
| `SecurityConfig` | `config/SecurityConfig.java` | Filter chain, URL authorization rules, CORS, `PasswordEncoder` bean |
| `JwtAuthFilter` | `security/JwtAuthFilter.java` | Per-request JWT extraction → authentication population |
| `JwtTokenProvider` | `security/JwtTokenProvider.java` | Token generation & parsing (HS256) |
| `UserPrincipal` / `AdminPrincipal` | `security/*.java` | Immutable authenticated identities (Java `record`) |
| `SecurityUtil` | `security/SecurityUtil.java` | Static accessors for the current principal |
| `RestAuthenticationEntryPoint` | `security/RestAuthenticationEntryPoint.java` | 401 JSON body (unauthenticated) |
| `RestAccessDeniedHandler` | `security/RestAccessDeniedHandler.java` | 403 JSON body (authorized failure) |
| `AdminSeeder` | `config/AdminSeeder.java` | Seeds the first SUPER_ADMIN on startup |
| `JwtProperties` | `config/JwtProperties.java` | `secret`, `expirationSeconds`, `issuer` (validated) |

---

## 3. The Filter Chain

`SecurityConfig#filterChain` builds the chain:

```37:53:backend/src/main/java/in/maturfpark/config/SecurityConfig.java
	@Bean
	public SecurityFilterChain filterChain(HttpSecurity http) throws Exception {
		http.csrf(csrf -> csrf.disable()).cors(cors -> cors.configurationSource(corsConfigurationSource()))
				.sessionManagement(sm -> sm.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
				.exceptionHandling(ex -> ex.authenticationEntryPoint(restAuthenticationEntryPoint)
						.accessDeniedHandler(restAccessDeniedHandler))
				.authorizeHttpRequests(auth -> auth.requestMatchers("/api/v1/admin/auth/**").permitAll()
						.requestMatchers("/api/v1/admin/**").hasRole("ADMIN").requestMatchers("/api/v1/auth/**")
						.permitAll().requestMatchers("/api/v1/user/**").hasRole("USER")
						.requestMatchers(HttpMethod.GET, "/api/v1/**").permitAll()
						.requestMatchers(HttpMethod.GET, "/api/public/**").permitAll()
						.requestMatchers(HttpMethod.POST, "/api/v1/bookings", "/api/v1/contact").permitAll()
						.requestMatchers("/actuator/health").permitAll().anyRequest().authenticated())
				.addFilterBefore(jwtAuthFilter, UsernamePasswordAuthenticationFilter.class);

		return http.build();
	}
```

Key points:

- The custom `JwtAuthFilter` is added **before** `UsernamePasswordAuthenticationFilter`, so it can populate the `SecurityContext` before authorization runs.
- Because `JwtAuthFilter` is a `@Component`, Spring Boot would normally auto-register it as a *servlet* filter (running twice). `SecurityConfig#jwtAuthFilterRegistration` deliberately disables that servlet registration so the filter only runs inside the security chain:

```55:60:backend/src/main/java/in/maturfpark/config/SecurityConfig.java
	@Bean
	public FilterRegistrationBean<JwtAuthFilter> jwtAuthFilterRegistration(JwtAuthFilter filter) {
		FilterRegistrationBean<JwtAuthFilter> registration = new FilterRegistrationBean<>(filter);
		registration.setEnabled(false);
		return registration;
	}
```

---

## 4. URL Authorization Matrix

Rules are evaluated **top-to-bottom** (first match wins). Order matters — the `permitAll()` entries for `/admin/auth/**` and `/auth/**` are listed **before** the broader `hasRole(...)` rules so login endpoints stay public.

| # | Matcher | Access | Purpose |
| --- | --- | --- | --- |
| 1 | `/api/v1/admin/auth/**` | `permitAll` | Admin login (must stay open) |
| 2 | `/api/v1/admin/**` | `hasRole("ADMIN")` | All admin management APIs |
| 3 | `/api/v1/auth/**` | `permitAll` | Customer register / OTP / login / reset |
| 4 | `/api/v1/user/**` | `hasRole("USER")` | Customer self-service (profile, my-bookings) |
| 5 | `GET /api/v1/**` | `permitAll` | Public read APIs (turfs, availability, events, gallery, config, media) |
| 6 | `GET /api/public/**` | `permitAll` | Public Google reviews feed |
| 7 | `POST /api/v1/bookings`, `POST /api/v1/contact` | `permitAll` | Guest booking + contact form |
| 8 | `/actuator/health` | `permitAll` | Health probe |
| 9 | `anyRequest()` | `authenticated` | Default-deny fallback |

> **Note (defense-in-depth gap):** Rule 5 permits **all** `GET /api/v1/**`. This means any *new* admin `GET` endpoint under `/api/v1/admin/...` is still protected by rule 2 (which appears earlier and is not method-scoped), but any future non-admin `GET` is public by default. This is discussed further in `21-Code-Review.md`.

---

## 5. JWT Structure

Tokens are built in `JwtTokenProvider#buildToken`:

```37:42:backend/src/main/java/in/maturfpark/security/JwtTokenProvider.java
	private String buildToken(Long subjectId, String type, Map<String, Object> extraClaims) {
		Date now = new Date();
		Date expiry = new Date(now.getTime() + properties.expirationSeconds() * 1000);
		return Jwts.builder().subject(String.valueOf(subjectId)).issuer(properties.issuer()).claim("type", type)
				.claims(extraClaims).issuedAt(now).expiration(expiry).signWith(key, Jwts.SIG.HS256).compact();
	}
```

### Claims

| Claim | User token | Admin token | Meaning |
| --- | --- | --- | --- |
| `sub` | user id | admin id | Subject (numeric id) |
| `iss` | `maturfpark` | `maturfpark` | Issuer (verified on parse) |
| `type` | `USER` | `ADMIN` | Selects which principal to build |
| `mobile`, `fullName` | ✔ | — | User display info |
| `username`, `role` | — | ✔ | Admin display + role (e.g. `SUPER_ADMIN`) |
| `iat` / `exp` | ✔ | ✔ | Issued-at / expiry (default 28800s = 8h) |

The secret is a **Base64-encoded 256-bit key** decoded once at construction; `Keys.hmacShaKeyFor(...)` enforces the minimum key length for HS256:

```24:27:backend/src/main/java/in/maturfpark/security/JwtTokenProvider.java
	public JwtTokenProvider(JwtProperties properties) {
		this.properties = properties;
		this.key = Keys.hmacShaKeyFor(Base64.getDecoder().decode(properties.secret()));
	}
```

Parsing verifies **both** the signature and the required issuer:

```44:47:backend/src/main/java/in/maturfpark/security/JwtTokenProvider.java
	public Claims parse(String token) {
		return Jwts.parser().verifyWith(key).requireIssuer(properties.issuer()).build().parseSignedClaims(token)
				.getPayload();
	}
```

---

## 6. Per-Request Authentication (`JwtAuthFilter`)

`JwtAuthFilter extends OncePerRequestFilter`. For each request it:

1. Extracts the bearer token from `Authorization`.
2. Only proceeds if a token is present **and** the context is not already authenticated.
3. Parses the token, reads the `type` claim, and builds the matching principal + authorities.
4. On `ExpiredJwtException` / any `JwtException` / `IllegalArgumentException`, it clears the context and continues (the request then hits the authorization rules → 401/403 via the REST handlers). It never throws.

```45:60:backend/src/main/java/in/maturfpark/security/JwtAuthFilter.java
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
				SecurityContextHolder.clearContext();
			}
		}
		filterChain.doFilter(request, response);
```

### Authority mapping

| Token `type` | Principal | Granted authorities |
| --- | --- | --- |
| `USER` | `UserPrincipal(id, mobile, fullName)` | `ROLE_USER` |
| `ADMIN` | `AdminPrincipal(id, username, role)` | `ROLE_ADMIN` **and** `ROLE_<role>` (e.g. `ROLE_SUPER_ADMIN`) |

Because admins receive both `ROLE_ADMIN` and `ROLE_<role>`, `hasRole("ADMIN")` covers all admin routes while `ROLE_SUPER_ADMIN` remains available for finer method-level checks in future.

---

## 7. Sequence Diagram — Secured Request Through the Filter

```mermaid
sequenceDiagram
    autonumber
    participant C as Client (React SPA)
    participant FC as Security FilterChain
    participant JF as JwtAuthFilter
    participant TP as JwtTokenProvider
    participant AZ as Authorization (authorizeHttpRequests)
    participant H as Controller/Handler
    participant EP as RestAuthenticationEntryPoint / RestAccessDeniedHandler

    C->>FC: GET /api/v1/user/profile\nAuthorization: Bearer <jwt>
    FC->>JF: doFilterInternal(request)
    JF->>JF: resolveToken() (strip "Bearer ")
    alt token present & context empty
        JF->>TP: parse(token)
        alt valid signature + issuer + not expired
            TP-->>JF: Claims (sub, type, ...)
            JF->>JF: build UserPrincipal / AdminPrincipal + authorities
            JF->>FC: SecurityContext.setAuthentication(...)
        else invalid / expired
            TP-->>JF: throws JwtException / ExpiredJwtException
            JF->>FC: SecurityContextHolder.clearContext()
        end
    end
    FC->>AZ: evaluate URL rules for path
    alt authenticated & role satisfied
        AZ->>H: dispatch to controller
        H-->>C: 200 OK (DTO JSON)
    else not authenticated
        AZ->>EP: commence()
        EP-->>C: 401 ProblemDetail (UNAUTHORIZED)
    else authenticated but wrong role
        AZ->>EP: handle()
        EP-->>C: 403 ProblemDetail (FORBIDDEN)
    end
```

---

## 8. Login / Token Issuance Flows

### 8.1 Admin login (`POST /api/v1/admin/auth/login`)

`AdminAuthService#login` looks up the admin by username, filters on `active`, verifies the password with BCrypt, then issues an admin token:

```26:36:backend/src/main/java/in/maturfpark/service/AdminAuthService.java
	public AdminLoginResponse login(AdminLoginRequest request) {
		AdminUser admin = adminUserRepository.findByUsername(request.username()).filter(AdminUser::getActive)
				.orElseThrow(() -> new ApiException(ErrorCode.UNAUTHORIZED, "Invalid username or password"));

		if (!passwordEncoder.matches(request.password(), admin.getPasswordHash())) {
			throw new ApiException(ErrorCode.UNAUTHORIZED, "Invalid username or password");
		}

		admin.setLastLoginAt(OffsetDateTime.now());

		String token = tokenProvider.generateToken(admin.getId(), admin.getUsername(), admin.getRole().name());
```

> Note the deliberately generic `"Invalid username or password"` message (no user-enumeration leak).

### 8.2 Customer login (`POST /api/v1/auth/login`)

`UserAuthService#login` verifies password (BCrypt) **and** that the mobile is verified before issuing a user token (`UserAuthService.java:112-127`). Registration is a two-step WhatsApp-OTP flow (`register` → `verify-otp`), and OTP codes themselves are stored only as BCrypt hashes (`OtpService`).

### 8.3 Admin seeding

On first startup `AdminSeeder` (a `CommandLineRunner`) creates a `SUPER_ADMIN` from `app.admin.default-mobile/password` **only if** those are configured and the user does not already exist — the password is BCrypt-encoded before persistence:

```38:43:backend/src/main/java/in/maturfpark/config/AdminSeeder.java
			AdminUser admin = AdminUser.builder().username(seedProperties.defaultMobile())
					.passwordHash(passwordEncoder.encode(seedProperties.defaultPassword()))
					.fullName("MA Turf Park Admin").role(AdminRole.SUPER_ADMIN).active(true).build();
			adminUserRepository.save(admin);
			log.warn("Seeded default admin login (mobile '{}'). Change the password immediately.",
					seedProperties.defaultMobile());
```

---

## 9. Error Responses From the Security Layer

Failures rejected *inside the filter chain* never reach `@RestControllerAdvice`, so two handlers emit the **same** RFC-7807 `ProblemDetail` JSON shape as the global handler:

- **401** — `RestAuthenticationEntryPoint` → `ErrorCode.UNAUTHORIZED`.
- **403** — `RestAccessDeniedHandler` → `ErrorCode.FORBIDDEN`.

```29:36:backend/src/main/java/in/maturfpark/security/RestAuthenticationEntryPoint.java
	public void commence(HttpServletRequest request, HttpServletResponse response,
			AuthenticationException authException) throws IOException {
		var pd = ProblemDetailFactory.build(ErrorCode.UNAUTHORIZED.status(), ErrorCode.UNAUTHORIZED.name(),
				ErrorCode.UNAUTHORIZED.defaultMessage());
		response.setStatus(pd.getStatus());
		response.setContentType(MediaType.APPLICATION_JSON_VALUE);
		objectMapper.writeValue(response.getWriter(), pd);
	}
```

---

## 10. CORS Configuration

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

- Uses **origin patterns** (not exact origins), so a single `http://localhost:*` dev entry covers whichever Vite port is used.
- `allowCredentials(true)` is set — safe as long as `app.cors.allowed-origins` is never `*` in production (it is env-driven; default dev value is `http://localhost:5173`).

---

## 11. Interview Q&A

**Q1. Is the API stateful or stateless? How is that enforced?**
Stateless. `SessionCreationPolicy.STATELESS` disables the `HttpSession`; every request re-authenticates from the `Authorization: Bearer` JWT via `JwtAuthFilter`.

**Q2. What signs the JWTs, and how is the key protected?**
HS256 (HMAC-SHA256) with a symmetric key. The Base64-encoded 256-bit secret comes from `app.security.jwt.secret` (env/secret manager). `JwtProperties` is `@Validated @NotBlank`, so the app **fails to start** if the secret is missing.

**Q3. How do you tell an admin token from a customer token?**
A custom `type` claim (`USER` / `ADMIN`). `JwtAuthFilter` branches on it to build either a `UserPrincipal` (→ `ROLE_USER`) or an `AdminPrincipal` (→ `ROLE_ADMIN` + `ROLE_<role>`).

**Q4. Which password encoder is used, and where?**
`BCryptPasswordEncoder` (bean in `SecurityConfig`). It encodes admin/customer passwords **and** OTP codes, and verifies via `matches(...)` in `AdminAuthService`, `UserAuthService`, and `OtpService`.

**Q5. Why is the JWT filter added before `UsernamePasswordAuthenticationFilter`?**
So the `SecurityContext` is populated with the authentication *before* the authorization rules (`authorizeHttpRequests`) run; otherwise every request would be treated as anonymous.

**Q6. What happens on an expired or tampered token?**
`JwtTokenProvider.parse` throws; the filter catches it, clears the context, and continues. The request then fails authorization and the `RestAuthenticationEntryPoint`/`RestAccessDeniedHandler` returns a `ProblemDetail` (401/403). The filter never blocks the chain itself.

**Q7. How are login endpoints kept public while everything else is secured?**
Rule ordering: `/api/v1/admin/auth/**` and `/api/v1/auth/**` `permitAll()` matchers are declared *before* the broader `hasRole` matchers, and `anyRequest().authenticated()` is the default-deny fallback.

**Q8. Is CSRF a concern?**
CSRF protection is disabled because the API is a stateless token API (no cookies used for auth), so the classic CSRF vector does not apply. CORS is explicitly configured instead.

**Q9. How would you add "super-admin-only" endpoints?**
`@EnableMethodSecurity` is on, and admins already carry `ROLE_SUPER_ADMIN`, so `@PreAuthorize("hasRole('SUPER_ADMIN')")` on the target handler is sufficient — no filter-chain change needed.
