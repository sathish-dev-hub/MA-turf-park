# 14 — Spring Boot & JPA Annotations (as used in MA Turf Park)

> **Scope:** Every annotation actually used in `backend/`, verified by scanning the source. Each entry gives **Purpose**, **Syntax**, a **real example from this project** (with the class), and an **interview question**. Annotations from the requested list that are **not** used are collected in §7 with a short explanation.

**Legend of packages:** `org.springframework.*` (Spring), `jakarta.persistence.*` (JPA), `jakarta.validation.*` (Bean Validation), `lombok.*` (Lombok), `org.hibernate.annotations.*` (Hibernate).

---

## 1. Application bootstrap & scheduling

### `@SpringBootApplication`
- **Purpose:** Marks the main class; a meta-annotation combining `@Configuration`, `@EnableAutoConfiguration`, and `@ComponentScan`.
- **Syntax:** `@SpringBootApplication` on the class with `main()`.
- **Example — `MaTurfParkApplication`:**
```java
@SpringBootApplication
@EnableScheduling
public class MaTurfParkApplication {
    public static void main(String[] args) {
        SpringApplication.run(MaTurfParkApplication.class, args);
    }
}
```
- **Interview Q:** *What three annotations does `@SpringBootApplication` bundle, and what does each do?*

### `@EnableScheduling`
- **Purpose:** Turns on Spring's scheduled-task execution so `@Scheduled` methods run.
- **Syntax:** on a `@Configuration`/`@SpringBootApplication` class.
- **Example:** `MaTurfParkApplication` (above).
- **Interview Q:** *If you add `@Scheduled` but forget `@EnableScheduling`, what happens?* (The method never fires.)

### `@Scheduled`
- **Purpose:** Runs a method on a fixed schedule (cron / fixedRate / fixedDelay).
- **Syntax:** `@Scheduled(cron = "...", zone = "...")`.
- **Example — `EventLifecycleScheduler`:**
```java
@Scheduled(cron = "0 5 0 * * *", zone = "Asia/Kolkata")
public void expireOverdueEvents() { ... }
```
- **Interview Q:** *Difference between `fixedRate` and `fixedDelay`, and why use `cron` with a `zone` here?*

---

## 2. Stereotype & component annotations

### `@RestController`
- **Purpose:** `@Controller` + `@ResponseBody`; every handler returns data serialized (JSON), not a view name.
- **Example — `BookingController`:**
```java
@RestController
@RequestMapping("/api/v1/bookings")
@RequiredArgsConstructor
public class BookingController { ... }
```
- **Interview Q:** *`@Controller` vs `@RestController`?*

### `@Service`
- **Purpose:** Marks a business-logic bean (a `@Component` specialization).
- **Example — `BookingService`, `OtpService`, `EventService`, `MediaService` …** (24 services).
```java
@Slf4j @Service @RequiredArgsConstructor
public class BookingService { ... }
```
- **Interview Q:** *Is `@Service` functionally different from `@Component`, or is it purely semantic?*

### `@Repository`
- **Purpose:** Marks a data-access bean; also enables Spring's persistence-exception translation. **Note:** this project's Spring Data interfaces don't need `@Repository` (they extend `JpaRepository`, which is detected automatically). `@Repository` therefore appears via the JPA stereotype role — the repositories are *effectively* repositories through `JpaRepository`.
- **Example — `BookingRepository`:**
```java
public interface BookingRepository extends JpaRepository<Booking, Long>, JpaSpecificationExecutor<Booking> { ... }
```
- **Interview Q:** *Why don't Spring Data JPA repository interfaces need the `@Repository` annotation?*

### `@Component`
- **Purpose:** Generic Spring-managed bean, discovered by component scanning.
- **Example — `AdminSeeder`, `EventLifecycleScheduler`:**
```java
@Slf4j @Component @RequiredArgsConstructor
@EnableConfigurationProperties(AdminSeedProperties.class)
public class AdminSeeder implements CommandLineRunner { ... }
```
- **Interview Q:** *`@Component` vs `@Service` vs `@Repository` vs `@Controller`?*

### `@Configuration`
- **Purpose:** Declares a class of bean definitions (methods annotated `@Bean`).
- **Example — `SecurityConfig`, `AuthConfig`, `RequestLoggingConfig`.**
- **Interview Q:** *What does the CGLIB proxying of `@Configuration` classes guarantee about `@Bean` method calls?*

### `@Bean`
- **Purpose:** Registers the method's return value as a container-managed bean.
- **Example — `SecurityConfig`:**
```java
@Bean
public PasswordEncoder passwordEncoder() { return new BCryptPasswordEncoder(); }

@Bean
public SecurityFilterChain filterChain(HttpSecurity http) throws Exception { ... }
```
- **Interview Q:** *When do you use `@Bean` instead of a stereotype like `@Service`?* (For third-party types you can't annotate — e.g. `BCryptPasswordEncoder`, `RestClient`.)

---

## 3. Lombok annotations

### `@RequiredArgsConstructor`
- **Purpose:** Generates a constructor for all `final` fields — the project's **constructor-injection** mechanism (no `@Autowired` needed).
- **Example — `BookingController`, every `@Service`:**
```java
@RestController @RequiredArgsConstructor
public class BookingController {
    private final BookingService bookingService;   // injected via generated constructor
}
```
- **Interview Q:** *Why is constructor injection (via `@RequiredArgsConstructor`) preferred over field injection?*

### `@Getter` / `@Setter`
- **Purpose:** Generate accessors/mutators. Used on all `@Entity` classes.
- **Example — `Turf`, `Booking`, etc.**
- **Interview Q:** *What are the risks of `@Data` on JPA entities, and why might a team use `@Getter/@Setter` instead?*

### `@NoArgsConstructor`
- **Purpose:** Generates a no-arg constructor — **required by JPA/Hibernate** to instantiate entities.
- **Example — every entity, e.g. `User`, `Event`.**
- **Interview Q:** *Why does every JPA entity need a no-arg constructor?*

### `@AllArgsConstructor`
- **Purpose:** Generates a constructor with every field — pairs with `@Builder`.
- **Example — every entity.**
- **Interview Q:** *Why do `@Builder` classes usually also carry `@AllArgsConstructor`?*

### `@Builder`
- **Purpose:** Fluent builder API for object creation.
- **Example — `AdminSeeder` building an entity, and `OtpService`:**
```java
AdminUser.builder().username(...).passwordHash(...).role(AdminRole.SUPER_ADMIN).active(true).build();
```
- **Interview Q:** *How does `@Builder.Default` interact with default field values?* (Without it, builder-created objects ignore the field initializer.)

### `@Builder.Default`
- **Purpose:** Preserve a field's default value when using the builder.
- **Example — `Turf`, `Booking`, `Event`:**
```java
@Builder.Default private Boolean active = true;
@Builder.Default private BookingStatus status = BookingStatus.PENDING;
```
- **Interview Q:** *What bug does `@Builder.Default` prevent?*

### `@Slf4j`
- **Purpose:** Generates an SLF4J `log` field.
- **Example — `BookingService`, `AdminSeeder`, `GlobalExceptionHandler`, `EventLifecycleScheduler`.**
- **Interview Q:** *What's the advantage of SLF4J as a logging facade?*

---

## 4. JPA / Hibernate persistence annotations

### `@Entity`
- **Purpose:** Marks a class as a persistent JPA entity mapped to a table.
- **Example — all 18 entities, e.g. `Booking`.**
- **Interview Q:** *What's the minimum a class needs to be a valid JPA entity?* (`@Entity`, a no-arg ctor, an `@Id`.)

### `@Table`
- **Purpose:** Specifies the mapped table name (and optionally schema/constraints).
- **Example — `@Table(name = "bookings")` on `Booking`; `@Table(name = "otp_verifications")` on `OtpVerification`.**
- **Interview Q:** *What happens if you omit `@Table`?* (The table name defaults from the entity name.)

### `@Id`
- **Purpose:** Marks the primary-key field.
- **Example — `private Long id;` in every entity; `private Short id;` in `ArenaSettings`.**
- **Interview Q:** *Can an entity have a composite key, and how?* (`event_display_locations` uses a composite key via the collection table.)

### `@GeneratedValue`
- **Purpose:** Configures PK generation strategy.
- **Syntax:** `@GeneratedValue(strategy = GenerationType.IDENTITY)`.
- **Example — `Booking`, `Turf`, `User`:**
```java
@Id @GeneratedValue(strategy = GenerationType.IDENTITY)
private Long id;
```
- Maps to Postgres `BIGSERIAL` (identity column). **`ArenaSettings` deliberately has no `@GeneratedValue`** — it's a singleton with a fixed id of 1.
- **Interview Q:** *`IDENTITY` vs `SEQUENCE` — how do they differ in batching behaviour?*

### `@Column`
- **Purpose:** Maps a field to a column, with metadata (name, nullability, length, precision, `columnDefinition`).
- **Example — `Booking`, `Turf`:**
```java
@Column(name = "booking_code", nullable = false, unique = true, length = 12)
private String bookingCode;

@Column(name = "hourly_rate", nullable = false, precision = 10, scale = 2)
private BigDecimal hourlyRate;

@Column(columnDefinition = "text")
private String notes;
```
- **Interview Q:** *When do you need `columnDefinition`, and what's the downside of using it?*

### `@Enumerated`
- **Purpose:** Maps a Java enum to a DB column. This project always uses `EnumType.STRING` (stores the name, not the ordinal).
- **Example — `Booking`, `PricingRule`, `OtpVerification`:**
```java
@Enumerated(EnumType.STRING)
@Column(nullable = false, length = 20)
private BookingStatus status = BookingStatus.PENDING;
```
- Used on 10 entities and aligns with the DB `CHECK (... IN (...))` constraints.
- **Interview Q:** *Why is `EnumType.STRING` safer than `EnumType.ORDINAL`?* (Reordering/inserting enum constants doesn't corrupt existing rows.)

### `@ElementCollection`
- **Purpose:** Maps a collection of **basic/embeddable** values (not entities) to a separate table.
- **Syntax:** `@ElementCollection(fetch = ...)` + `@CollectionTable` + `@Column`.
- **Example — `Event.displayLocations` (the only one in the project):**
```java
@ElementCollection(fetch = FetchType.EAGER)
@CollectionTable(name = "event_display_locations", joinColumns = @JoinColumn(name = "event_id"))
@Column(name = "location", length = 30)
@Enumerated(EnumType.STRING)
@Builder.Default
private Set<EventDisplayLocation> displayLocations = new LinkedHashSet<>();
```
- **Interview Q:** *`@ElementCollection` vs `@OneToMany` — when do you choose each?* (Element collection = values with no identity of their own, fully owned by the parent.)

### `@CollectionTable`
- **Purpose:** Names the table and join column backing an `@ElementCollection`.
- **Example:** see `Event` above → table `event_display_locations`, join column `event_id`.
- **Interview Q:** *What is the primary key of an element-collection table?* (Typically all columns together — here `(event_id, location)`.)

### `@JoinColumn`
- **Purpose:** Names the foreign-key column of an association/collection.
- **Example:** `@JoinColumn(name = "event_id")` inside `Event`'s `@CollectionTable`. (This is the **only** `@JoinColumn` in the codebase, because entities otherwise model FKs as plain `Long` fields.)
- **Interview Q:** *Where does `@JoinColumn` go for a unidirectional collection?*

### `@Version`
- **Purpose:** Enables JPA **optimistic locking**; Hibernate increments it on each update and detects concurrent modifications.
- **Example — `Booking`:**
```java
@Version
@Column(nullable = false)
private Integer version;
```
- A stale write throws `ObjectOptimisticLockingFailureException` → HTTP 409 (`GlobalExceptionHandler`).
- **Interview Q:** *Optimistic vs pessimistic locking — when would you pick each?*

### `@Transient`
- **Purpose:** Excludes a field/method from persistence.
- **Example — `OtpVerification`:**
```java
@Transient
public boolean isExpired() { return expiresAt != null && OffsetDateTime.now().isAfter(expiresAt); }
```
- **Interview Q:** *Difference between JPA `@Transient` and Java's `transient` keyword?*

### `@PrePersist` / `@PreUpdate` (JPA lifecycle callbacks)
- **Purpose:** Run logic before insert/update. Used to stamp `createdAt`/`updatedAt`.
- **Example — `Turf`, `Booking`, `User`, `Event`:**
```java
@PrePersist void onCreate() { OffsetDateTime now = OffsetDateTime.now(); if (createdAt == null) createdAt = now; updatedAt = now; }
@PreUpdate  void onUpdate() { updatedAt = OffsetDateTime.now(); }
```
- **Interview Q:** *Name the JPA entity lifecycle callbacks and when each fires.*

### `@JdbcTypeCode` (Hibernate 6)
- **Purpose:** Overrides the JDBC type Hibernate uses for a column — here to map Java objects to Postgres **`jsonb`**.
- **Example — `Turf.highlights`, `AuditLog.payload`:**
```java
@JdbcTypeCode(SqlTypes.JSON)
@Column(columnDefinition = "jsonb")
private List<String> highlights = new ArrayList<>();
```
- **Interview Q:** *How do you persist a JSON document to Postgres with Hibernate 6?*

---

## 5. Spring Web (REST) annotations

### `@RequestMapping`
- **Purpose:** Base URL mapping for a controller (or method).
- **Example — `@RequestMapping("/api/v1/bookings")` on `BookingController`; `@RequestMapping("/api/v1/admin/events")` on `AdminEventController`.**
- **Interview Q:** *`@RequestMapping` at class level vs method level?*

### `@GetMapping` / `@PostMapping` / `@PutMapping` / `@PatchMapping` / `@DeleteMapping`
- **Purpose:** Shortcuts for `@RequestMapping` with a specific HTTP verb.
- **Examples:**
```java
// AdminEventController
@GetMapping                 public List<EventResponse> list() { ... }
@GetMapping("/{id}")        public EventResponse get(@PathVariable Long id) { ... }
@PostMapping                public EventResponse create(@Valid @RequestBody EventRequest r) { ... }
@PutMapping("/{id}")        public EventResponse update(@PathVariable Long id, @Valid @RequestBody EventRequest r) { ... }
@DeleteMapping("/{id}")     public void delete(@PathVariable Long id) { ... }

// AdminUserController
@PatchMapping("/{id}/active") public AdminUserResponse setActive(@PathVariable Long id, @RequestParam boolean active) { ... }

// MediaController — consumes multipart
@PostMapping(value = "/api/v1/admin/media", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
public MediaResponse upload(@RequestParam("file") MultipartFile file) { ... }
```
- **Interview Q:** *When is `PATCH` the right verb versus `PUT`?* (Partial update — e.g. toggling `active` — vs full replacement.)

### `@PathVariable`
- **Purpose:** Binds a URI template segment to a method parameter.
- **Example — `BookingController`:**
```java
@GetMapping("/{bookingCode}")
public BookingResponse getBooking(@PathVariable String bookingCode) { ... }
```
- **Interview Q:** *What if the variable name differs from the placeholder?* (Specify `@PathVariable("name")`.)

### `@RequestParam`
- **Purpose:** Binds a query/form parameter; supports `required`, `defaultValue`, and validation.
- **Example — `AdminBookingController` search:**
```java
public PagedResponse<AdminBookingResponse> search(
    @RequestParam(required = false) BookingStatus status,
    @RequestParam(required = false, name = "q") String query,
    @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate dateFrom,
    @RequestParam(defaultValue = "0") @Min(0) int page,
    @RequestParam(defaultValue = "20") @Min(1) @Max(200) int size) { ... }
```
- **Interview Q:** *`@RequestParam` vs `@PathVariable` — when to use each?*

### `@RequestBody`
- **Purpose:** Deserializes the JSON request body into an object.
- **Example — `BookingController`:**
```java
@PostMapping @ResponseStatus(HttpStatus.CREATED)
public BookingResponse createBooking(@Valid @RequestBody CreateBookingRequest request) { ... }
```
- **Interview Q:** *Which component converts the body, and how do you customize it?* (`HttpMessageConverter` / Jackson.)

### `@ResponseStatus`
- **Purpose:** Sets the HTTP status of a successful response (or of an exception).
- **Example — `BookingController` (`201 CREATED`), `MediaController.delete` / `AdminEventController.delete` (`204 NO_CONTENT`):**
```java
@PostMapping @ResponseStatus(HttpStatus.CREATED)
```
- **Interview Q:** *How would you return `201 Created` with a `Location` header instead?* (Return `ResponseEntity`.)

### `@Valid`
- **Purpose:** Triggers Bean Validation on the annotated argument (typically a `@RequestBody` DTO).
- **Example — `AdminEventController.create(@Valid @RequestBody EventRequest ...)`.**
- Validation failures raise `MethodArgumentNotValidException`, handled centrally (see §6).
- **Interview Q:** *`@Valid` vs `@Validated` — what does each enable?*

### `@Validated` (Spring)
- **Purpose:** Enables method-level constraint validation (e.g. on `@RequestParam`) and validation groups.
- **Example — class-level on `AdminBookingController`; also on config records `JwtProperties`, `CorsProperties`.**
```java
@RestController @RequestMapping("/api/v1/admin/bookings") @RequiredArgsConstructor @Validated
public class AdminBookingController { ... }
```
- **Interview Q:** *Why do `@Min`/`@Max` on `@RequestParam` require `@Validated` on the class?*

### Validation constraints — `@NotBlank`, `@Positive`, `@Min`, `@Max`, `@Size`
- **Purpose:** Declarative field/parameter constraints (`jakarta.validation`).
- **Examples:** `@NotBlank String secret` in `JwtProperties`; `@Min(0) int page`, `@Max(200) int size`, `@Size(max = 200) String reason` in `AdminBookingController`.
- **Interview Q:** *Where are constraint violations turned into a 400 response?* (`GlobalExceptionHandler`.)

### `@DateTimeFormat` (Spring)
- **Purpose:** Parses request date strings into `LocalDate` etc.
- **Example — `AdminBookingController` / `TurfController`:** `@DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate dateFrom`.
- **Interview Q:** *How does Spring bind an ISO date query param to `LocalDate`?*

---

## 6. Exception handling annotations

### `@RestControllerAdvice`
- **Purpose:** Global exception handling across all `@RestController`s; = `@ControllerAdvice` + `@ResponseBody`.
- **Example — `GlobalExceptionHandler`:**
```java
@Slf4j @RestControllerAdvice
public class GlobalExceptionHandler { ... }
```
- > The project uses `@RestControllerAdvice`, **not** the plain `@ControllerAdvice` (see §7).
- **Interview Q:** *`@ControllerAdvice` vs `@RestControllerAdvice`?*

### `@ExceptionHandler`
- **Purpose:** Maps an exception type to a handler method.
- **Example — `GlobalExceptionHandler`:**
```java
@ExceptionHandler(MethodArgumentNotValidException.class)
public ProblemDetail handleValidation(MethodArgumentNotValidException ex) { ... }

@ExceptionHandler(ObjectOptimisticLockingFailureException.class)
public ProblemDetail handleOptimisticLock(...) { ... }   // → 409

@ExceptionHandler(DataIntegrityViolationException.class)
public ProblemDetail handleDataIntegrityViolation(...) { ... } // → 409
```
- Returns RFC 7807 `ProblemDetail`. Covers validation, malformed body, type mismatch, constraint violation, data-integrity (double-booking), optimistic lock, upload-too-large, access-denied, and a catch-all.
- **Interview Q:** *How does `@ExceptionHandler` resolution pick a handler when multiple could match?* (Most specific exception type wins.)

---

## 7. Transaction annotation

### `@Transactional` (Spring)
- **Purpose:** Declarative transaction boundary on service methods.
- **Syntax:** `@Transactional`, `@Transactional(readOnly = true)`, `@Transactional(propagation = Propagation.REQUIRES_NEW)`.
- **Example — `OtpService`:**
```java
@Transactional
public void generateAndSend(String mobileNumber, OtpPurpose purpose) { ... }

@Transactional(propagation = Propagation.REQUIRES_NEW)
public OtpVerifyResult verify(String mobileNumber, OtpPurpose purpose, String code) { ... }
```
- Details in `11-Database-Queries.md §5`.
- **Interview Q:** *What does `REQUIRES_NEW` do, and why does OTP verification use it?*

---

## 8. Configuration-properties & profile annotations

### `@ConfigurationProperties`
- **Purpose:** Binds a group of external properties to a typed object (here, immutable **records**).
- **Example — `JwtProperties`:**
```java
@Validated
@ConfigurationProperties(prefix = "app.security.jwt")
public record JwtProperties(@NotBlank String secret, @Positive long expirationSeconds, @NotBlank String issuer) {}
```
- Also `OtpProperties`, `WhatsAppProperties`, `GoogleProperties`, `CorsProperties`, `AdminSeedProperties`.
- **Interview Q:** *`@ConfigurationProperties` vs `@Value` — why prefer the former for grouped config?*

### `@EnableConfigurationProperties`
- **Purpose:** Registers `@ConfigurationProperties` classes as beans.
- **Example — `SecurityConfig`, `AuthConfig`, `AdminSeeder`:**
```java
@Configuration @EnableConfigurationProperties({ JwtProperties.class, CorsProperties.class })
public class SecurityConfig { ... }
```
- **Interview Q:** *Two ways to make a `@ConfigurationProperties` class a bean?* (`@EnableConfigurationProperties`, or `@ConfigurationPropertiesScan`, or adding a stereotype.)

### `@Profile`
- **Purpose:** Registers a bean only for certain active profiles.
- **Example — `RequestLoggingConfig`:**
```java
@Configuration @Profile("dev")
public class RequestLoggingConfig { ... }
```
- **Interview Q:** *How do profiles let you have different beans in dev vs prod?*

---

## 9. Spring Security annotations

### `@EnableMethodSecurity`
- **Purpose:** Enables method-level security (e.g. `@PreAuthorize`) — turned on here even though route-based rules do most of the work.
- **Example — `SecurityConfig`.**
- **Interview Q:** *What does `@EnableMethodSecurity` add over URL-based authorization?*

> Route authorization is expressed **fluently** in `SecurityConfig.filterChain(...)` via `authorizeHttpRequests(...)` (e.g. `/api/v1/admin/**` → `hasRole("ADMIN")`), not via `@PreAuthorize` annotations. CORS is configured with a `CorsConfigurationSource` bean, not `@CrossOrigin` (see §10).

---

## 10. Requested annotations that are **NOT used** in this project

| Annotation | Used? | Explanation |
|------------|:-----:|-------------|
| `@ManyToMany` | ❌ | No many-to-many relationships exist. The nearest structure, `event_display_locations`, is an `@ElementCollection` of enums, not a join between two entities. |
| `@ManyToOne` / `@OneToMany` / `@OneToOne` | ❌ | **By design**, entities model foreign keys as plain scalar fields (`Long turfId`, `Long customerId`, …) instead of JPA associations. This avoids lazy-proxy pitfalls with `open-in-view=false` and prevents accidental N+1. Relationships are resolved with explicit repository calls. |
| `@CrossOrigin` | ❌ | CORS is configured globally in `SecurityConfig` via a `CorsConfigurationSource` bean (origin patterns from `CorsProperties`), which is cleaner than per-controller `@CrossOrigin`. |
| `@PostConstruct` | ❌ | Startup initialization (admin seeding) uses a `CommandLineRunner` bean (`AdminSeeder`) instead of an `@PostConstruct` hook. |
| `@Value` | ❌ | All external configuration is bound through typed `@ConfigurationProperties` records; there is no field-level `@Value` injection. |
| `@Autowired` | ❌ | Dependencies are injected via constructors generated by Lombok's `@RequiredArgsConstructor`, so explicit `@Autowired` is unnecessary. |
| `@ControllerAdvice` (plain) | ❌ | The project uses `@RestControllerAdvice` (which adds `@ResponseBody`) since all responses are JSON. |
| `@Query(nativeQuery = true)` | ❌ | All custom queries are JPQL; no native SQL (see `11-Database-Queries.md`). |
| `@Qualifier` / `@Primary` / `@Lazy` / `@Order` | ❌ | Not needed — there are no ambiguous bean types requiring disambiguation or ordering. |

**What these unused annotations do (brief):**
- **`@ManyToOne`/`@OneToMany`/`@ManyToMany`/`@OneToOne`** — declare JPA entity associations and their cardinality/fetch/cascade behaviour.
- **`@CrossOrigin`** — enables CORS for a specific controller/handler.
- **`@PostConstruct`** — runs an init method after dependency injection completes.
- **`@Value`** — injects a single property/SpEL expression into a field or parameter.
- **`@Autowired`** — marks an injection point for Spring dependency injection.
- **`@ControllerAdvice`** — shares `@ExceptionHandler`/`@ModelAttribute`/`@InitBinder` across controllers (without implicit `@ResponseBody`).

---

## 11. Quick reference — annotation → representative class

| Annotation | Representative real usage |
|------------|---------------------------|
| `@SpringBootApplication`, `@EnableScheduling` | `MaTurfParkApplication` |
| `@Scheduled` | `EventLifecycleScheduler` |
| `@RestController`, `@RequestMapping`, `@PostMapping`, `@GetMapping`, `@PathVariable`, `@RequestBody`, `@ResponseStatus`, `@Valid` | `BookingController` |
| `@PutMapping`, `@DeleteMapping` | `AdminEventController` |
| `@PatchMapping`, `@RequestParam` | `AdminUserController` |
| `@Validated`, `@Min`, `@Max`, `@Size`, `@DateTimeFormat` | `AdminBookingController` |
| `@Service`, `@Transactional(...)`, `@Slf4j`, `@RequiredArgsConstructor` | `BookingService`, `OtpService` |
| `@Configuration`, `@Bean`, `@EnableMethodSecurity`, `@EnableConfigurationProperties` | `SecurityConfig` |
| `@Component`, `CommandLineRunner` | `AdminSeeder` |
| `@Profile` | `RequestLoggingConfig` |
| `@ConfigurationProperties`, `@NotBlank`, `@Positive` | `JwtProperties` |
| `@RestControllerAdvice`, `@ExceptionHandler` | `GlobalExceptionHandler` |
| `@Entity`, `@Table`, `@Id`, `@GeneratedValue`, `@Column`, `@Enumerated`, `@Version`, `@PrePersist`, `@PreUpdate` | `Booking` |
| `@ElementCollection`, `@CollectionTable`, `@JoinColumn` | `Event` |
| `@JdbcTypeCode` | `Turf`, `AuditLog` |
| `@Transient` | `OtpVerification` |
| `@Builder`, `@Builder.Default`, `@Getter`, `@Setter`, `@NoArgsConstructor`, `@AllArgsConstructor` | all entities |
