# 18 — Logging

> **Scope:** Honest assessment of the logging setup — framework, configuration, levels, where logging happens, and concrete improvement suggestions. Everything below is verified against the source.

---

## 1. Summary

| Aspect | Reality |
| --- | --- |
| Facade | **SLF4J** (the Spring Boot standard) |
| Implementation | **Logback** (bundled via `spring-boot-starter-web`; **no custom `logback-spring.xml`**) |
| Logger declaration | Mostly **Lombok `@Slf4j`**; one manual `LoggerFactory` in `JwtAuthFilter` |
| Config | Levels only, in `application*.yml` — no appenders/patterns/rolling files configured |
| Output | Default Spring Boot console appender (stdout) |
| Request logging | `CommonsRequestLoggingFilter`, **dev profile only** |
| Structured/JSON logs | ❌ None |
| Correlation/trace IDs | ❌ None (no MDC usage) |
| Log rotation / file output | ❌ None (relies on the platform/container to capture stdout) |

**Verdict:** logging is **intentionally minimal but reasonable** for a Phase-1 app. It uses the idiomatic Spring Boot defaults (SLF4J + Logback + `@Slf4j`) with sensible package-level thresholds. It is *not* production-grade for observability (no JSON, no correlation IDs, no explicit file/rotation policy). Recommendations are in §6.

---

## 2. Logger Declaration Patterns

### 2.1 Lombok `@Slf4j` (dominant pattern)

Most services/components use Lombok to synthesize a `private static final Logger log`:

```28:31:backend/src/main/java/in/maturfpark/service/UserAuthService.java
@Slf4j
@Service
@RequiredArgsConstructor
public class UserAuthService {
```

Other `@Slf4j` classes confirmed: `WhatsAppClient`, `OtpService`, `GooglePlacesService`, `NotificationService`(imports present), `EventLifecycleScheduler`, `AdminSeeder`, `BookingService`, and `GlobalExceptionHandler`.

### 2.2 Manual SLF4J logger (one place)

`JwtAuthFilter` declares the logger explicitly (it predates or opts out of Lombok here):

```29:29:backend/src/main/java/in/maturfpark/security/JwtAuthFilter.java
	private static final Logger log = LoggerFactory.getLogger(JwtAuthFilter.class);
```

> Minor inconsistency: mixing `@Slf4j` and manual `LoggerFactory`. Harmless, but standardizing on `@Slf4j` would be tidier.

---

## 3. Configuration (levels only)

There is **no** `logback-spring.xml` / `logback.xml` anywhere in `src/main/resources`. Logging is configured purely through Spring Boot's `logging.level.*` keys.

### Base — `application.yml`

```77:81:backend/src/main/resources/application.yml
logging:
  level:
    in.maturfpark: INFO
    org.flywaydb: INFO
```

### Production — `application-prod.yml` (tightens the root logger)

```29:33:backend/src/main/resources/application-prod.yml
logging:
  level:
    in.maturfpark: INFO
    org.flywaydb: INFO
    root: WARN
```

So in prod: application + Flyway log at `INFO`, everything else at `WARN`. SQL logging is explicitly off (`spring.jpa.show-sql: false`, `format_sql: false`) in both base and prod.

---

## 4. Request Logging (dev only)

`RequestLoggingConfig` registers a `CommonsRequestLoggingFilter` **only** under the `dev` profile (`@Profile("dev")`), logging method, URI, query string, client info and a bounded payload:

```16:27:backend/src/main/java/in/maturfpark/config/RequestLoggingConfig.java
@Configuration
@Profile("dev")
public class RequestLoggingConfig {

	@Bean
	public CommonsRequestLoggingFilter requestLoggingFilter() {
		CommonsRequestLoggingFilter filter = new CommonsRequestLoggingFilter();
		filter.setIncludeClientInfo(true);
		filter.setIncludeQueryString(true);
		filter.setIncludePayload(true);
		filter.setMaxPayloadLength(10_000);
		filter.setIncludeHeaders(false);
		filter.setAfterMessagePrefix("HTTP REQUEST: ");
		return filter;
	}
}
```

To actually see the output, `org.springframework.web.filter.CommonsRequestLoggingFilter` must be at `DEBUG` (as noted in the class Javadoc). Headers are intentionally excluded (avoids logging the `Authorization` header).

---

## 5. Where Logging Actually Happens

Logging is used at meaningful boundaries — auth events, external-call outcomes, scheduled jobs, and errors — rather than sprinkled everywhere.

| Area | Level | What's logged | Evidence |
| --- | --- | --- | --- |
| Auth | INFO | Registration OTP issued, password reset | `UserAuthService:59,153` |
| JWT filter | DEBUG / WARN | Expired token (debug), invalid token (warn) | `JwtAuthFilter:52,55` |
| WhatsApp | INFO / WARN / ERROR | Dispatch success, disabled-mode OTP dump, send failure | `WhatsAppClient:38,50,52` |
| Google reviews | WARN / ERROR | Non-OK status, fetch failure | `GooglePlacesService:72,86` |
| Scheduler | INFO | Count of expired events | `EventLifecycleScheduler:25` |
| Admin seeding | WARN / ERROR | Seed created / misconfig | `AdminSeeder:32,42` |
| Global errors | WARN / ERROR | Data-integrity conflict (warn), unhandled (error + stack) | `GlobalExceptionHandler:58,83` |

Good practices observed:
- **Parameterized logging** everywhere (`log.info("... {}", value)`), never string concatenation.
- **Appropriate levels**: DEBUG for expired tokens (expected/noisy), WARN for invalid tokens, ERROR only for genuine failures.
- The scheduler only logs when it actually did work (`if (expired > 0)`), keeping idle runs quiet.

```21:27:backend/src/main/java/in/maturfpark/scheduler/EventLifecycleScheduler.java
	@Scheduled(cron = "0 5 0 * * *", zone = "Asia/Kolkata")
	public void expireOverdueEvents() {
		int expired = eventService.expireOverdue();
		if (expired > 0) {
			log.info("Expired {} event(s) past their display window", expired);
		}
	}
```

### ⚠ Sensitive-data caveat (dev only, but worth flagging)

When WhatsApp is disabled, the **plaintext OTP** is written to the log so the flow is testable without live credentials:

```37:40:backend/src/main/java/in/maturfpark/service/WhatsAppClient.java
		if (!properties.enabled()) {
			log.warn("[WhatsApp DISABLED] OTP for {} [{}] = {} (enable app.whatsapp.enabled to dispatch)", mobileNumber,
					purpose, code);
			return;
		}
```

This is acceptable for local dev (WhatsApp is disabled by default), but **must never** run with `app.whatsapp.enabled=false` in production, or one-time codes land in logs. The broadcast path similarly logs full message bodies with recipient numbers when disabled. Recommendation: guard these behind a dev-profile check or downgrade to `DEBUG`.

---

## 6. Gaps & Recommendations

| # | Gap | Impact | Recommendation | Priority |
| --- | --- | --- | --- | --- |
| 1 | No JSON/structured logs | Hard to query in ELK/Datadog/Loki | Add `logback-spring.xml` with a JSON encoder (e.g. `logstash-logback-encoder`) activated by a `prod`/`json` profile | High |
| 2 | No correlation/request id | Can't trace one request across log lines | Add an MDC filter (or Micrometer Tracing) injecting a `traceId`/`requestId` into the pattern | High |
| 3 | Plaintext OTP/message logging in disabled mode | PII/secret leak risk if misconfigured in prod | Gate behind `@Profile("dev")` or `DEBUG`; never at WARN | High |
| 4 | No explicit file/rotation policy | Relies on container stdout capture only | Fine for containers; if writing files, configure rolling appender | Low–Med |
| 5 | Mixed logger declaration (`@Slf4j` vs manual) | Cosmetic inconsistency | Standardize on `@Slf4j` | Low |
| 6 | Sparse INFO on write operations | Limited audit trail in logs (DB `AuditService` exists, but no log breadcrumbs for admin actions) | Add concise INFO at start/finish of admin mutations | Medium |
| 7 | Actuator present but no metrics/log-level endpoint hardening noted | Ops visibility | Expose `loggers`/`metrics` actuator endpoints securely for runtime level changes | Low |

> Note: an `AuditService` (writes `AuditLog` rows via `REQUIRES_NEW`) already captures admin mutations to the DB, which partially compensates for the light INFO logging on writes — but DB audit and application logs serve different purposes.

---

## 7. Interview Q&A

**Q1. Which logging stack is used and how are loggers created?**
SLF4J over Logback (Spring Boot defaults). Loggers are created via Lombok `@Slf4j` in almost all classes, with one manual `LoggerFactory.getLogger(...)` in `JwtAuthFilter`.

**Q2. Is there a custom Logback config?**
No. There's no `logback-spring.xml`; only `logging.level.*` thresholds in `application*.yml`. Output uses Boot's default console appender.

**Q3. What are the log levels in prod?**
`in.maturfpark` and `org.flywaydb` at `INFO`, `root` at `WARN`. SQL logging is disabled.

**Q4. How is request logging handled?**
A `CommonsRequestLoggingFilter` registered only under the `dev` profile; it logs method/URI/query/payload (headers excluded) and requires the filter's package at `DEBUG` to emit.

**Q5. Any concerns with sensitive data in logs?**
Yes — when WhatsApp is disabled, OTP codes and broadcast bodies are logged at WARN. Safe in dev (default), but it should be gated so it can never fire in production.

**Q6. How would you make this production-observable?**
Add a `logback-spring.xml` with JSON encoding, MDC-based correlation IDs (or Micrometer Tracing), ship stdout to a central log store, and add concise INFO breadcrumbs around admin mutations.
