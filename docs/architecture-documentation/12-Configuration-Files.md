# 12 — Configuration Files

> **Scope:** All Spring configuration files under `backend/src/main/resources/`.
> **Files present:** `application.yml`, `application-dev.yml`, `application-prod.yml`.
> **Files absent (intentionally):** `bootstrap.yml`, `application.properties`, `logback-spring.xml`, `logback.xml`. See §6.

---

## 1. Configuration model & profile resolution

Spring Boot loads a **base** `application.yml` and then **overlays** the file for the active profile (`application-<profile>.yml`). Profile-specific values win; anything not overridden falls back to the base.

`application.yml` sets the default active profile:

```yaml
spring:
  profiles:
    active: ${SPRING_PROFILES_ACTIVE:dev}
```
- `${VAR:default}` = "use env var `SPRING_PROFILES_ACTIVE`, else `dev`". So a bare `mvn spring-boot:run` boots in **dev**; production sets `SPRING_PROFILES_ACTIVE=prod`.

Custom `app.*` properties are bound to typed `@ConfigurationProperties` **records** (see `13`/`14` docs and `backend/.../config/`): `JwtProperties`, `CorsProperties`, `OtpProperties`, `WhatsAppProperties`, `GoogleProperties`, `AdminSeedProperties`. There is **no** `@Value` usage — configuration is strongly typed.

---

## 2. `application.yml` (base) — property by property

### spring.* core

| Property | Value / default | Meaning |
|----------|-----------------|---------|
| `spring.profiles.active` | `${SPRING_PROFILES_ACTIVE:dev}` | Active profile; defaults to `dev` |
| `spring.application.name` | `maturfpark-backend` | App name (logs, actuator) |
| `spring.threads.virtual.enabled` | `true` | Enables **Java 21 virtual threads** for request handling — cheap concurrency for the mostly-blocking JDBC workload |

### spring.datasource.* (JDBC / PostgreSQL)

| Property | Value / default | Meaning |
|----------|-----------------|---------|
| `spring.datasource.url` | `${DB_URL:jdbc:postgresql://localhost:5432/maturfpark}` | JDBC URL; env-overridable |
| `spring.datasource.username` | `${DB_USERNAME:maturfpark}` | DB user |
| `spring.datasource.password` | `${DB_PASSWORD:maturfpark}` | DB password (override via env everywhere real) |
| `spring.datasource.driver-class-name` | `org.postgresql.Driver` | Postgres JDBC driver |

> The connection pool is HikariCP (Spring Boot default); its tuning appears only in the prod overlay (§4).

### spring.jpa.* (Hibernate)

| Property | Value | Meaning |
|----------|-------|---------|
| `spring.jpa.hibernate.ddl-auto` | `validate` | Hibernate **only validates** the schema against entities; Flyway owns DDL. Never auto-creates/alters |
| `spring.jpa.open-in-view` | `false` | Disables OSIV — persistence context closes with the service transaction (see `11-Database-Queries.md §5`) |
| `spring.jpa.properties.hibernate.jdbc.time_zone` | `Asia/Kolkata` | Hibernate reads/writes `TIMESTAMPTZ` in IST |
| `spring.jpa.properties.hibernate.format_sql` | `false` | No pretty-printed SQL (base) |
| `spring.jpa.show-sql` | `false` | No SQL echo to console (base) |

### spring.flyway.* (migrations)

| Property | Value | Meaning |
|----------|-------|---------|
| `spring.flyway.enabled` | `true` | Run migrations on startup |
| `spring.flyway.locations` | `classpath:db/migration` | Location of `V*.sql` scripts |
| `spring.flyway.baseline-on-migrate` | `true` | Baseline an existing non-empty DB on first run (base/dev) |

### spring.servlet.multipart.* (file uploads)

| Property | Value / default | Meaning |
|----------|-----------------|---------|
| `spring.servlet.multipart.max-file-size` | `${MAX_UPLOAD_SIZE:6MB}` | Per-file upload cap (image assets → BYTEA) |
| `spring.servlet.multipart.max-request-size` | `${MAX_REQUEST_SIZE:12MB}` | Total multipart request cap |

> Exceeding these throws `MaxUploadSizeExceededException`, mapped to HTTP 413 by `GlobalExceptionHandler`.

### server.*

| Property | Value / default | Meaning |
|----------|-----------------|---------|
| `server.port` | `${SERVER_PORT:8080}` | HTTP port |
| `server.error.include-message` | `always` | Include the error message in error responses (base) |

### app.* (application-specific, typed via @ConfigurationProperties)

| Property | Value / default | Bound to | Meaning |
|----------|-----------------|----------|---------|
| `app.timezone` | `Asia/Kolkata` | — | App-level timezone reference |
| `app.cors.allowed-origins` | `${CORS_ORIGINS:http://localhost:5173}` | `CorsProperties` | Comma-separated allowed origin patterns; consumed by `SecurityConfig.corsConfigurationSource()` |
| `app.admin.default-mobile` | `${APP_ADMIN_DEFAULT_MOBILE:}` (blank) | `AdminSeedProperties` | Seed SUPER_ADMIN username; blank ⇒ seeding skipped |
| `app.admin.default-password` | `${APP_ADMIN_DEFAULT_PASSWORD:}` (blank) | `AdminSeedProperties` | Seed admin password; blank ⇒ seeding skipped |
| `app.security.jwt.secret` | `${JWT_SECRET:}` (blank) | `JwtProperties` | Base64 256-bit HMAC key; **`@NotBlank` — blank fails startup** |
| `app.security.jwt.expiration-seconds` | `${JWT_EXPIRATION_SECONDS:28800}` | `JwtProperties` | Token TTL (8h); `@Positive` |
| `app.security.jwt.issuer` | `maturfpark` | `JwtProperties` | JWT `iss` claim; `@NotBlank` |
| `app.otp.length` | `${OTP_LENGTH:6}` | `OtpProperties` | OTP digit count |
| `app.otp.ttl-seconds` | `${OTP_TTL_SECONDS:300}` | `OtpProperties` | OTP validity (5 min) |
| `app.otp.max-attempts` | `${OTP_MAX_ATTEMPTS:3}` | `OtpProperties` | Max verify attempts |
| `app.otp.resend-cooldown-seconds` | `${OTP_RESEND_COOLDOWN_SECONDS:60}` | `OtpProperties` | Resend cool-down |
| `app.whatsapp.enabled` | `${WHATSAPP_ENABLED:false}` | `WhatsAppProperties` | When false, OTP is logged instead of sent (testable without Meta creds) |
| `app.whatsapp.api-base-url` | `${WHATSAPP_API_BASE_URL:https://graph.facebook.com}` | `WhatsAppProperties` | Meta Graph API base |
| `app.whatsapp.api-version` | `${WHATSAPP_API_VERSION:v21.0}` | `WhatsAppProperties` | Graph API version |
| `app.whatsapp.phone-number-id` | `${WHATSAPP_PHONE_NUMBER_ID:}` | `WhatsAppProperties` | Sender phone-number id; **required when enabled=true** |
| `app.whatsapp.access-token` | `${WHATSAPP_ACCESS_TOKEN:}` | `WhatsAppProperties` | Meta token; **required when enabled=true** |
| `app.whatsapp.template-name` | `${WHATSAPP_TEMPLATE_NAME:otp_verification}` | `WhatsAppProperties` | Message template |
| `app.whatsapp.template-language` | `${WHATSAPP_TEMPLATE_LANGUAGE:en_US}` | `WhatsAppProperties` | Template locale |
| `app.whatsapp.default-country-code` | `${WHATSAPP_DEFAULT_COUNTRY_CODE:91}` | `WhatsAppProperties` | Prefix for bare mobile numbers |
| `app.google.api-key` | `${GOOGLE_API_KEY:}` | `GoogleProperties` | Google Places key; blank ⇒ reviews "unavailable" |
| `app.google.place-id` | `${GOOGLE_PLACE_ID:}` | `GoogleProperties` | Google Place id |

### logging.*

| Property | Value | Meaning |
|----------|-------|---------|
| `logging.level.in.maturfpark` | `INFO` | App package log level (base) |
| `logging.level.org.flywaydb` | `INFO` | Flyway migration logging |

> **Mail / SMTP:** There is **no** `spring.mail.*` configuration. This project does not send email; its notification channel is **WhatsApp** (`app.whatsapp.*`) plus a WhatsApp deep-link fallback. The notification enum (`NotificationChannel`) only contains `WHATSAPP`.

---

## 3. `application-dev.yml` — developer overlay

Overrides only what differs from base for local development.

| Property | Value | Why |
|----------|-------|-----|
| `spring.datasource.url/username/password` | localhost `maturfpark` defaults | Local Postgres |
| `spring.jpa.show-sql` | `true` | Echo SQL to console |
| `spring.jpa.properties.hibernate.format_sql` | `true` | Pretty-print that SQL |
| `spring.flyway.baseline-on-migrate` | `true` | Tolerate a pre-existing dev DB |
| `server.error.include-message` | `always` | Full messages in dev |
| `server.error.include-stacktrace` | `on_param` | Include stacktrace only when `?trace=true` |
| `app.cors.allowed-origins` | `${CORS_ORIGINS:http://localhost:*,http://127.0.0.1:*}` | Allow any localhost port (Vite may pick 5173/5174/…) |
| `app.security.jwt.secret` | `${JWT_SECRET:<base64 dev fallback>}` | Dev-only fallback so a fresh clone runs with zero setup — **never used in prod** |
| `app.admin.default-mobile` | `${APP_ADMIN_DEFAULT_MOBILE:9655042238}` | Working admin login out-of-the-box |
| `app.admin.default-password` | `${APP_ADMIN_DEFAULT_PASSWORD:Admin@123}` | Dev admin password |
| `logging.level.in.maturfpark` | `DEBUG` | Verbose app logs |
| `logging.level.org.hibernate.SQL` | `DEBUG` | Log generated SQL |
| `logging.level.org.springframework.web` | `DEBUG` | MVC request logs |
| `logging.level.…CommonsRequestLoggingFilter` | `DEBUG` | Full request logging (see `RequestLoggingConfig`, `@Profile("dev")`) |

> The RequestLoggingConfig bean itself is `@Profile("dev")`, so incoming-request logging only exists in dev.

---

## 4. `application-prod.yml` — production overlay

Hardened: secrets **must** come from the environment (no defaults), errors are opaque, logs are quiet.

| Property | Value | Why |
|----------|-------|-----|
| `spring.datasource.url` | `${DB_URL}` (**no default**) | Fails fast if unset in prod |
| `spring.datasource.username` | `${DB_USERNAME}` | Required |
| `spring.datasource.password` | `${DB_PASSWORD}` | Required |
| `spring.datasource.hikari.maximum-pool-size` | `${DB_POOL_MAX:20}` | HikariCP max connections |
| `spring.datasource.hikari.minimum-idle` | `${DB_POOL_MIN:5}` | HikariCP idle floor |
| `spring.jpa.show-sql` | `false` | No SQL echo |
| `spring.jpa.properties.hibernate.format_sql` | `false` | — |
| `spring.flyway.baseline-on-migrate` | `false` | Prod DB is managed from V1; no baselining |
| `server.error.include-message` | `never` | Don't leak internals to clients |
| `server.error.include-stacktrace` | `never` | No stacktraces in responses |
| `app.cors.allowed-origins` | `${CORS_ORIGINS}` (**no default**) | Must be set to the real domain |
| `app.security.jwt.secret` | `${JWT_SECRET}` (**no default**) | Must be a real secret; `@NotBlank` enforces it |
| `logging.level.in.maturfpark` | `INFO` | Normal app logging |
| `logging.level.org.flywaydb` | `INFO` | Migration logging |
| `logging.level.root` | `WARN` | Quiet third-party logs |

**Base vs prod contrast (interview-ready):**

| Concern | dev | prod |
|---------|-----|------|
| Secrets (JWT, DB, CORS) | have dev fallbacks | **no defaults — required env vars** |
| SQL logging | on | off |
| Error detail to client | full message + optional trace | none |
| Connection pool tuning | Hikari defaults | explicit min/max |
| Flyway baseline | true | false |

---

## 5. Environment-variable override pattern

Every environment-sensitive value uses `${ENV_VAR:default}`:
- **12-factor friendly** — the same jar runs in every environment; only env vars change.
- **Secure by default** — sensitive base values (`JWT_SECRET`, admin creds) default to **blank**; the app either fails startup (JWT, validated by `@NotBlank`) or skips the action (admin seeding logs an error and skips) rather than shipping a weak default into production.

---

## 6. Files that are intentionally ABSENT

| File | Present? | Why not needed |
|------|----------|----------------|
| `bootstrap.yml` | ❌ | Only required with Spring **Cloud** Config; this is a plain Spring Boot app, so ordinary `application.yml` is loaded directly |
| `application.properties` | ❌ | The project standardizes on YAML |
| `logback-spring.xml` / `logback.xml` | ❌ | Logging is configured via `logging.level.*` in YAML; Boot's default Logback setup is sufficient |
| `messages.properties` (i18n) | ❌ | No server-side internationalization |

Because these don't exist, all configuration lives in the three YAML files plus the typed `@ConfigurationProperties` records — a single, discoverable source of truth.
