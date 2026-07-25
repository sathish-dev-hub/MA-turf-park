# 11 — Database Queries & Data Access

> **Scope:** How the `backend/` service reads and writes data.
> **Stack:** Spring Data JPA (Hibernate 6, via `spring-boot-starter-data-jpa`) over PostgreSQL. All 18 repositories live in `backend/src/main/java/in/maturfpark/domain/repository/`.
> Every repository extends `JpaRepository<Entity, Id>`; `BookingRepository` additionally extends `JpaSpecificationExecutor<Booking>`.

---

## 1. The four data-access styles used here

| Style | Used? | Where |
|-------|-------|-------|
| CRUD from `JpaRepository` | ✅ heavily | all 18 repositories (`save`, `findById`, `findAll`, `deleteById`, `count`, …) |
| Derived query methods (method-name parsing) | ✅ heavily | most repositories |
| `@Query` (JPQL) | ✅ | `EventRepository`, `BookingRepository`, `SlotReservationRepository`, `OtpVerificationRepository` |
| `@Query` (native SQL) | ❌ **not used** | no `nativeQuery = true` anywhere in the codebase |
| Criteria API via **Specifications** | ✅ | `BookingRepository` + `BookingService.search(...)` |
| Raw JDBC / `EntityManager` / MyBatis | ❌ not used | — |

A useful interview soundbite: *"This project uses the full Spring Data JPA toolbox except native SQL — derived queries for the simple reads, JPQL `@Query` for aggregations and bulk updates, and the Criteria API through `JpaSpecificationExecutor` for the one screen (admin booking search) that needs dynamic, optional filters."*

---

## 2. Derived (method-name) queries

Spring Data parses the method name into a query at boot time. Examples straight from the code:

```java
// TurfRepository
Optional<Turf> findBySlugAndActiveTrue(String slug);
List<Turf> findByActiveTrueOrderBySortOrderAsc();

// BookingRepository
Optional<Booking> findByBookingCode(String bookingCode);
boolean existsByBookingCode(String bookingCode);
List<Booking> findByBookingDateAndStatusNot(LocalDate bookingDate, BookingStatus status);
List<Booking> findByCustomerMobileOrderByBookingDateDescStartSlotIndexDesc(String customerMobile);
long countByStatus(BookingStatus status);

// SlotReservationRepository
List<SlotReservation> findByTurfIdAndSlotDateAndStatus(Long turfId, LocalDate slotDate, ReservationStatus status);

// OtpVerificationRepository
Optional<OtpVerification> findFirstByMobileNumberAndPurposeOrderByCreatedAtDesc(String mobileNumber, OtpPurpose purpose);
Optional<OtpVerification> findFirstByMobileNumberAndPurposeAndUsedFalseOrderByCreatedAtDesc(String mobileNumber, OtpPurpose purpose);

// UserRepository
Optional<User> findByMobileNumber(String mobileNumber);
boolean existsByMobileNumber(String mobileNumber);
List<User> findByActiveTrueAndMobileVerifiedTrue();
```

**Keywords in play:** `And`, `Not`, `True` (boolean-property shortcut, e.g. `ActiveTrue`, `UsedFalse`), `OrderBy…Asc/Desc`, `findFirst`/`findTop` (limit 1), `existsBy`, `countBy`. Return types drive fetch semantics: `Optional<T>` (0..1), `List<T>` (0..N), `boolean`, `long`.

**Pagination** is also derived, e.g.:

```java
// NotificationLogRepository / ContactInquiryRepository
Page<NotificationLog> findAllByOrderByCreatedAtDesc(Pageable pageable);
```
The controller supplies a `PageRequest.of(page, size)`, and the repository returns a `Page` (rows + total count).

---

## 3. `@Query` — JPQL

All custom queries are written in **JPQL** (entity-oriented), never native SQL.

### 3.1 Read queries — `EventRepository`
```java
/** Published events currently within their display window, newest first. */
@Query("""
        SELECT e FROM Event e
        WHERE e.status = :status
          AND e.displayFrom <= :today
          AND e.displayUntil >= :today
        ORDER BY e.eventDate ASC, e.id ASC
        """)
List<Event> findActive(@Param("status") EventStatus status, @Param("today") LocalDate today);

@Query("""
        SELECT e FROM Event e
        WHERE e.status = :status
          AND e.displayUntil < :today
        """)
List<Event> findExpirable(@Param("status") EventStatus status, @Param("today") LocalDate today);
```
`findActive` powers the public "current events" surface; `findExpirable` feeds the nightly scheduler (see §7). Named parameters are bound with `@Param`.

### 3.2 Aggregation with interface projections — `BookingRepository`
```java
@Query("""
        SELECT b.bookingDate AS bookingDate,
               COALESCE(SUM(b.totalAmount), 0) AS revenue,
               COUNT(b) AS bookingCount
        FROM Booking b
        WHERE b.status IN :statuses
          AND b.bookingDate BETWEEN :start AND :end
        GROUP BY b.bookingDate
        ORDER BY b.bookingDate
        """)
List<DailyRevenueRow> aggregateDailyRevenue(@Param("statuses") List<BookingStatus> statuses,
        @Param("start") LocalDate start, @Param("end") LocalDate end);

interface DailyRevenueRow {
    LocalDate getBookingDate();
    java.math.BigDecimal getRevenue();
    long getBookingCount();
}
```
This is an **interface-based projection**: Spring maps each row's aliases (`AS bookingDate`, `AS revenue`, `AS bookingCount`) to the getters of `DailyRevenueRow`. `aggregateTurfRevenue(...)` follows the same pattern with `TurfRevenueRow`. These back the admin dashboard without loading full `Booking` entities.

### 3.3 Bulk updates — `@Modifying @Query`
Two repositories issue set-based UPDATEs instead of load-mutate-save loops:

```java
// SlotReservationRepository — release all active reservations for a source
@Modifying
@Query("""
        UPDATE SlotReservation r
        SET r.status = in.maturfpark.domain.enums.ReservationStatus.RELEASED
        WHERE r.sourceType = :sourceType
          AND r.sourceId = :sourceId
          AND r.status = in.maturfpark.domain.enums.ReservationStatus.ACTIVE
        """)
int releaseBySource(@Param("sourceType") ReservationSourceType sourceType, @Param("sourceId") Long sourceId);

// OtpVerificationRepository — invalidate outstanding codes before issuing a new one
@Modifying
@Query("UPDATE OtpVerification o SET o.used = true "
     + "WHERE o.mobileNumber = :mobileNumber AND o.purpose = :purpose AND o.used = false")
void invalidateActive(@Param("mobileNumber") String mobileNumber, @Param("purpose") OtpPurpose purpose);
```
`@Modifying` tells Spring Data the statement is a DML write (not a SELECT). Both run inside a transaction started by the calling service. `releaseBySource` returns the affected-row count.

> **Interview point:** bulk `@Modifying` updates bypass the persistence context (they don't update already-loaded entities in the first-level cache). That's fine here because these are fire-and-forget state transitions performed at the start/end of a service method.

---

## 4. Criteria API (dynamic queries via Specifications)

The Criteria API **is** used — indirectly, the idiomatic Spring Data way, through `JpaSpecificationExecutor`.

```java
public interface BookingRepository
        extends JpaRepository<Booking, Long>, JpaSpecificationExecutor<Booking> { … }
```

`BookingService.search(...)` builds a dynamic `Specification<Booking>` from the optional admin filter parameters (turf, status, free-text query, date range) and calls `bookingRepository.findAll(spec, pageable)`. Under the hood Spring Data compiles the specification into a JPA `CriteriaQuery` (using `jakarta.persistence.criteria.Predicate`, imported in `BookingService`). This is the right tool because the admin booking screen has **several independent, optional filters** — expressing that as derived methods would need a combinatorial explosion of method names.

> If asked "do you hand-write `CriteriaBuilder`/`CriteriaQuery`?" — no. The project uses the higher-level `Specification` abstraction, which is the Criteria API wrapped in a composable functional interface.

---

## 5. Transactions (`@Transactional`)

Transactions are declared on the **service layer** (never on controllers or repositories). 24 service methods across the codebase are annotated. Patterns actually used:

| Variant | Meaning | Example |
|---------|---------|---------|
| `@Transactional` | read-write unit of work | `BookingService.createBooking(...)`, `EventService.publish(...)` |
| `@Transactional(readOnly = true)` | read-only hint (Hibernate skips dirty-checking / flush) | `TurfService.*`, `AvailabilityService.*`, dashboard reads |
| `@Transactional(propagation = Propagation.REQUIRES_NEW)` | run in an independent inner transaction | `OtpService.verify(...)`, `AuditService.record(...)` |

Representative real code:

```java
// BookingService
@Transactional
public BookingResponse createBooking(CreateBookingRequest request, BookingSource source) { … }

// OtpService — its own transaction so the attempt counter / used flag persist
// even if the calling flow later rolls back
@Transactional(propagation = Propagation.REQUIRES_NEW)
public OtpVerifyResult verify(String mobileNumber, OtpPurpose purpose, String code) { … }
```

**Why `REQUIRES_NEW` for OTP verify and audit logging?** Both must commit *regardless* of the outer transaction's fate. If a login flow fails after an OTP check, we still want the attempt count / audit entry recorded, so those run in a suspended, independent transaction that commits on its own.

**`open-in-view: false`** is set in `application.yml`. This means the persistence context is **not** kept open for the whole HTTP request — every DB interaction must happen inside a service `@Transactional` boundary, and lazy loading outside that boundary would throw. This is a deliberate, production-grade choice that keeps DB connections short-lived. It's the main reason DTO mapping happens inside the transactional service methods.

**Rollback semantics:** Spring rolls back on unchecked (`RuntimeException`) exceptions. The app's `ApiException` (and framework exceptions like `ObjectOptimisticLockingFailureException`) are runtime exceptions, so a failure mid-method rolls the whole unit of work back automatically.

---

## 6. Lazy vs. eager loading

This is where the project's **"FK-as-scalar-Long"** modelling choice matters most.

Because the entities do **not** declare `@ManyToOne` / `@OneToMany` associations (they store `Long turfId`, `Long customerId`, etc.), there are almost **no lazy proxies to trigger**. Related data is fetched with explicit repository calls in the service layer (e.g. a service loads a `Booking`, then separately loads its `Turf` by `turfId`). Benefits: no accidental N+1 from proxy traversal, no `LazyInitializationException` surprises with `open-in-view=false`. Trade-off: joins/aggregation are done in JPQL or in the service, not by walking an object graph.

**The one real fetch type in the model** is on `Event`:

```java
@ElementCollection(fetch = FetchType.EAGER)
@CollectionTable(name = "event_display_locations", joinColumns = @JoinColumn(name = "event_id"))
@Column(name = "location", length = 30)
@Enumerated(EnumType.STRING)
@Builder.Default
private Set<EventDisplayLocation> displayLocations = new LinkedHashSet<>();
```

- `@ElementCollection` defaults to **LAZY**; here it is explicitly **EAGER**. So whenever an `Event` is loaded, its `display_locations` rows are fetched immediately (an extra select, or a join). That's intentional: the set is tiny (0–4 enum values) and virtually every place that reads an `Event` also needs to know where it should display, so eager loading avoids a `LazyInitializationException` once the entity leaves the transaction.

> **Interview framing of eager vs lazy:** default JPA rules are *to-one = EAGER, to-many/element-collection = LAZY*. This project overrides the element collection to EAGER for a small, always-needed set, and otherwise sidesteps the whole lazy/eager debate by not using associations at all.

---

## 7. Scheduled / background data access

`EventLifecycleScheduler` runs a cron job that drives a bulk state transition through the service + JPQL layers:

```java
@Scheduled(cron = "0 5 0 * * *", zone = "Asia/Kolkata")
public void expireOverdueEvents() {
    int expired = eventService.expireOverdue();   // uses EventRepository.findExpirable(...)
    ...
}
```
`expireOverdue()` finds PUBLISHED events past their `display_until` via `findExpirable` and flips them to `EXPIRED` inside a `@Transactional` method.

---

## 8. Concurrency & correctness in queries

| Mechanism | How it appears in data access |
|-----------|-------------------------------|
| **No double-booking** | Insert into `slot_reservations` relies on the DB **partial unique index** `uq_slot_res_active`; a concurrent duplicate insert fails and surfaces as `DataIntegrityViolationException` → HTTP 409 |
| **Optimistic locking** | `Booking.version` (`@Version`); a stale update throws `ObjectOptimisticLockingFailureException` → HTTP 409 (`GlobalExceptionHandler.handleOptimisticLock`) |
| **Latest-record reads** | `findFirst…OrderByCreatedAtDesc` / `findTop…OrderByChangedAtDesc` fetch the newest row without loading the whole history |
| **Set-based writes** | `@Modifying` UPDATEs (`releaseBySource`, `invalidateActive`) avoid read-modify-write races and round-trips |

---

## 9. Common interview questions (with this project's answers)

**Q: Derived query vs `@Query` — when do you use each?**
Derived methods for straightforward single-entity reads (readable, compile-checked names). `@Query` (JPQL) when you need aggregation (`SUM`/`COUNT`/`GROUP BY`), bulk `UPDATE`, or a shape that a method name can't express cleanly — see `aggregateDailyRevenue` and `releaseBySource`.

**Q: Why no native queries?**
The schema uses Postgres-specific features, but all *runtime* queries are expressible in JPQL, keeping the code database-portable and refactor-safe. Postgres-only features live in the Flyway DDL, not in query code.

**Q: What does `@Modifying` do and what's a gotcha?**
It marks a `@Query` as DML (UPDATE/DELETE). Gotcha: it doesn't synchronize the persistence context, so entities already loaded in the session may be stale afterward.

**Q: What is `JpaSpecificationExecutor` for?**
Dynamic, composable queries built with the Criteria API. Used for the admin booking search where filters are all optional.

**Q: Explain `open-in-view=false` here.**
The OSIV anti-pattern is disabled. The persistence context closes when the service transaction ends, so all loading/mapping must occur within `@Transactional` methods — short DB connection hold time and no lazy loading in the view layer.

**Q: Interface projection vs entity return?**
`aggregateDailyRevenue` returns `List<DailyRevenueRow>` (a projection) rather than entities, so only the three aggregated columns are selected — lighter and avoids materializing `Booking` objects.

**Q: How is N+1 avoided?**
Mostly by *not* using lazy associations. Where a collection exists (`Event.displayLocations`) it's a small EAGER element collection, and dashboards use aggregate JPQL rather than looping entity graphs.
