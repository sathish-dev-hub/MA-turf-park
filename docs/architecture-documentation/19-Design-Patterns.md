# 19 — Design Patterns

> **Scope:** Patterns *actually present* in the MA Turf Park backend, each with a real example, plus an honest list of what is **not** used. No aspirational claims.

---

## 1. At a Glance

| Pattern | Present? | Where |
| --- | --- | --- |
| Layered / MVC architecture | ✅ Yes | Controller → Service → Repository |
| DTO | ✅ Yes | `dto.request.*`, `dto.response.*` (records) |
| Repository | ✅ Yes | Spring Data `JpaRepository` interfaces |
| Service layer | ✅ Yes | `service.*` (`@Service`, `@Transactional`) |
| Dependency Injection (constructor) | ✅ Yes | `@RequiredArgsConstructor` + `final` |
| Builder | ✅ Yes | Lombok `@Builder` on entities/DTOs |
| Mapper / Assembler | ✅ Yes | `BookingMapper`, `UserMapper` |
| Singleton (Spring bean scope) | ✅ Yes | All `@Component/@Service/@Configuration` beans |
| Factory (static factory method) | ✅ Yes | `ProblemDetailFactory`, `PagedResponse.from`, mapper statics |
| Specification (query object) | ✅ Yes | `BookingService#buildSpec` (JPA Criteria) |
| Strategy (lightweight) | ⚠ Partial | Token-type branch in `JwtAuthFilter`; transition map in `BookingService` |
| Template Method | ✅ Yes (framework) | `OncePerRequestFilter` subclass (`JwtAuthFilter`) |
| Facade | ⚠ Partial | Services act as facades over repos + external clients |
| Adapter | ⚠ Partial | `WhatsAppClient`, `GooglePlacesService` adapt external APIs |
| Cache-aside | ✅ Yes | `GooglePlacesService` in-memory TTL cache |
| Abstract Factory / Prototype / Decorator / Observer / Visitor | ❌ No | Not present in app code |

---

## 2. Confirmed Patterns (with evidence)

### 2.1 Layered Architecture + MVC

Strict separation: `@RestController` handles HTTP and delegates immediately; `@Service` holds business rules and transactions; `JpaRepository` handles persistence. No business logic in controllers, no HTTP concerns in services.

```18:29:backend/src/main/java/in/maturfpark/controller/publicapi/AuthController.java
@RestController
@RequestMapping("/api/v1/auth")
@RequiredArgsConstructor
public class AuthController {

	private final UserAuthService userAuthService;

	@PostMapping("/register")
	@ResponseStatus(HttpStatus.CREATED)
	public OtpChallengeResponse register(@Valid @RequestBody RegisterRequest request) {
		return userAuthService.register(request);
	}
```

### 2.2 DTO (Data Transfer Object)

Dedicated immutable records for requests and responses; entities never cross the controller boundary. Requests carry validation; responses are read models.

```10:12:backend/src/main/java/in/maturfpark/dto/response/AuthResponse.java
@Builder
public record AuthResponse(String accessToken, long expiresIn, UserSummary user) {
```

### 2.3 Repository

Spring Data interfaces — no hand-written DAO/JDBC. Derived query methods express intent declaratively.

```9:22:backend/src/main/java/in/maturfpark/domain/repository/UserRepository.java
public interface UserRepository extends JpaRepository<User, Long> {

	Optional<User> findByMobileNumber(String mobileNumber);

	Optional<User> findByEmail(String email);

	boolean existsByMobileNumber(String mobileNumber);

	boolean existsByEmail(String email);

	List<User> findByActiveTrueAndMobileVerifiedTrue();

	List<User> findAllByOrderByCreatedAtDesc();
}
```

### 2.4 Service Layer + Transaction boundary

Business rules and transaction scope live in `@Service` classes; `@Transactional(readOnly = true)` for reads.

```39:56:backend/src/main/java/in/maturfpark/service/UserAuthService.java
	@Transactional
	public OtpChallengeResponse register(RegisterRequest request) {
		String mobile = request.mobile().trim();

		User user = userRepository.findByMobileNumber(mobile).orElse(null);
		...
		user.setPasswordHash(passwordEncoder.encode(request.password()));
		userRepository.save(user);
```

### 2.5 Dependency Injection (constructor injection)

No `@Autowired` field injection. Lombok `@RequiredArgsConstructor` generates a constructor over the `final` collaborators, so dependencies are explicit, final, and testable.

```45:71:backend/src/main/java/in/maturfpark/service/BookingService.java
@Slf4j
@Service
@RequiredArgsConstructor
public class BookingService {
	...
	private final BookingRepository bookingRepository;
	private final BookingStatusHistoryRepository statusHistoryRepository;
	private final SlotReservationRepository slotReservationRepository;
	private final SlotReservationCoordinator slotReservationCoordinator;
	...
```

### 2.6 Builder (Lombok `@Builder`)

Used pervasively for entities and response DTOs — readable, order-independent construction with `@Builder.Default` for defaults.

```38:41:backend/src/main/java/in/maturfpark/config/AdminSeeder.java
			AdminUser admin = AdminUser.builder().username(seedProperties.defaultMobile())
					.passwordHash(passwordEncoder.encode(seedProperties.defaultPassword()))
					.fullName("MA Turf Park Admin").role(AdminRole.SUPER_ADMIN).active(true).build();
```

### 2.7 Mapper / Assembler

Entity ↔ DTO translation is isolated in stateless final mapper classes with private constructors and static methods — keeps services free of mapping noise.

```13:30:backend/src/main/java/in/maturfpark/dto/mapper/BookingMapper.java
public final class BookingMapper {

	private BookingMapper() {
	}

	public static BookingResponse toPublicResponse(Booking booking, Turf turf, String whatsappUrl) {
		return toPublicResponse(booking, turf, whatsappUrl, null);
	}
	...
```

### 2.8 Factory (static factory methods)

`ProblemDetailFactory` centralizes error-body construction; `PagedResponse.from(page)` and the mapper statics are also static-factory style — a single, named creation point per concept.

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

### 2.9 Specification (Query Object)

Dynamic admin booking search is composed with the JPA `Specification` API rather than an explosion of finder methods — a textbook Query Object.

```240:263:backend/src/main/java/in/maturfpark/service/BookingService.java
	private Specification<Booking> buildSpec(Long turfId, BookingStatus status, String query, LocalDate dateFrom,
			LocalDate dateTo) {
		return (root, cq, cb) -> {
			List<Predicate> predicates = new ArrayList<>();
			if (turfId != null) {
				predicates.add(cb.equal(root.get("turfId"), turfId));
			}
			...
			return cb.and(predicates.toArray(new Predicate[0]));
		};
	}
```

### 2.10 Template Method (framework)

`JwtAuthFilter extends OncePerRequestFilter` and implements the `doFilterInternal` hook — the classic Template Method provided by Spring, guaranteeing once-per-request semantics.

```27:36:backend/src/main/java/in/maturfpark/security/JwtAuthFilter.java
public class JwtAuthFilter extends OncePerRequestFilter {
	...
	@Override
	protected void doFilterInternal(@NonNull HttpServletRequest request, @NonNull HttpServletResponse response,
			@NonNull FilterChain filterChain) throws ServletException, IOException {
```

### 2.11 Singleton (Spring-managed)

Every `@Service`, `@Component`, `@Configuration` bean and the `PasswordEncoder`/`RestClient` `@Bean`s are container-managed singletons — the Spring flavor of the Singleton pattern (one shared, stateless instance).

### 2.12 Cache-Aside

`GooglePlacesService` implements a hand-rolled TTL cache-aside with double-checked locking around the refresh — read cache, on miss/expiry refresh and repopulate.

```44:61:backend/src/main/java/in/maturfpark/service/GooglePlacesService.java
	public GoogleReviewsResponse getReviews() {
		GoogleReviewsResponse snapshot = cached;
		if (snapshot != null && cachedAt != null && Instant.now().isBefore(cachedAt.plus(CACHE_TTL))) {
			return snapshot;
		}
		return refresh();
	}

	private synchronized GoogleReviewsResponse refresh() {
		// Another thread may have refreshed while we waited on the lock.
		if (cached != null && cachedAt != null && Instant.now().isBefore(cachedAt.plus(CACHE_TTL))) {
			return cached;
		}
		...
```

---

## 3. Partial / Lightweight Patterns

### 3.1 Strategy (lightweight)

Two places choose behavior at runtime without a formal `Strategy` interface:

- **Token-type dispatch** — `JwtAuthFilter` selects the principal builder by the `type` claim:

```45:47:backend/src/main/java/in/maturfpark/security/JwtAuthFilter.java
				UsernamePasswordAuthenticationToken authentication = JwtTokenProvider.TYPE_USER.equals(type)
						? buildUserAuthentication(id, claims)
						: buildAdminAuthentication(id, claims);
```

- **State-transition table** — `BookingService.ALLOWED_TRANSITIONS` is a data-driven strategy (a `Map<BookingStatus, Set<BookingStatus>>`) that encodes a small **State-machine** for legal booking transitions:

```52:55:backend/src/main/java/in/maturfpark/service/BookingService.java
	private static final Map<BookingStatus, Set<BookingStatus>> ALLOWED_TRANSITIONS = new EnumMap<>(Map.of(
			BookingStatus.PENDING, Set.of(BookingStatus.CONFIRMED, BookingStatus.REJECTED, BookingStatus.CANCELLED),
			BookingStatus.CONFIRMED, Set.of(BookingStatus.CANCELLED), BookingStatus.REJECTED, Set.of(),
			BookingStatus.CANCELLED, Set.of()));
```

### 3.2 Adapter

`WhatsAppClient` and `GooglePlacesService` adapt third-party HTTP APIs (Meta WhatsApp Cloud, Google Places) into the app's own method/DTO vocabulary, translating payloads and failures into domain types (`ApiException`, `GoogleReviewsResponse`). They are adapters in spirit rather than implementing a shared target interface.

### 3.3 Facade

`SlotReservationCoordinator` is a small facade over the reservation-insert + conflict-translation logic, reused by both `BookingService` and `EventService`:

```29:41:backend/src/main/java/in/maturfpark/service/SlotReservationCoordinator.java
	public void reserve(Long turfId, LocalDate date, int startIndex, int hours, ReservationSourceType sourceType,
			Long sourceId, String conflictMessage) {
		...
		try {
			slotReservationRepository.saveAll(reservations);
			slotReservationRepository.flush();
		} catch (DataIntegrityViolationException ex) {
			throw new ApiException(ErrorCode.SLOT_UNAVAILABLE, conflictMessage);
		}
	}
```

Higher-level services (e.g. `BookingService`) also act as facades, orchestrating multiple collaborators (turf, pricing, availability, reservations, notifications, audit) behind one method.

---

## 4. Related Idioms Worth Noting

| Idiom | Evidence |
| --- | --- |
| **Immutable value objects** | Principals and DTOs are `record`s (`UserPrincipal`, `AdminPrincipal`, all DTOs) |
| **Externalized configuration** | `@ConfigurationProperties` records: `JwtProperties`, `OtpProperties`, `CorsProperties`, `WhatsAppProperties`, `GoogleProperties` |
| **Result object over exception** | `OtpService.OtpVerifyResult` returns a status instead of throwing, so the caller maps errors (`ensureSuccess`) |
| **Null-object / graceful degradation** | `GooglePlacesService.unavailable()` returns a safe fallback payload instead of failing |
| **Command runner (bootstrap)** | `AdminSeeder implements CommandLineRunner` |
| **Scheduled task** | `EventLifecycleScheduler` with `@Scheduled(cron=...)` |

---

## 5. Patterns Deliberately NOT Present (and that's fine)

- **Abstract Factory / Prototype / Decorator / Observer / Visitor / Chain-of-Responsibility (app-level).** None appear in application code. The Servlet filter chain is a framework-level Chain-of-Responsibility, but the app doesn't build its own.
- **Generic base service / abstract CRUD superclass.** Each service is concrete; no shared abstract service. Reasonable at this size.
- **CQRS / event sourcing / mediator.** Not used; a straightforward layered design fits the domain.

Introducing more GoF patterns here would be over-engineering; the current set is proportionate to a focused booking app.

---

## 6. Interview Q&A

**Q1. What architectural style does the backend follow?**
Classic Spring layered/MVC: thin `@RestController` → `@Service` (business + transactions) → Spring Data `Repository`, with DTOs at the boundary and mappers for translation.

**Q2. How is dependency injection done and why that way?**
Constructor injection via Lombok `@RequiredArgsConstructor` over `final` fields. It makes dependencies explicit and immutable, prevents partially-constructed beans, and is trivially unit-testable without a container.

**Q3. Give a real example of a creational pattern.**
Lombok `@Builder` (Builder) on entities/DTOs, and static factories like `ProblemDetailFactory.build(...)` and `PagedResponse.from(...)`.

**Q4. Is there any Strategy/State pattern?**
Lightweight: `JwtAuthFilter` branches behavior on the token `type` claim, and `BookingService.ALLOWED_TRANSITIONS` is a data-driven state machine validating booking status changes.

**Q5. How are external integrations structured?**
As adapter-style clients (`WhatsAppClient`, `GooglePlacesService`) that translate third-party HTTP APIs into domain methods/DTOs and convert failures into `ApiException` or safe fallbacks. `GooglePlacesService` adds a cache-aside TTL cache.

**Q6. Any patterns you'd say are intentionally absent?**
No GoF Abstract Factory/Decorator/Observer/Visitor and no abstract base service — the app is small and a plain layered design is the right call; adding them would be over-engineering.
