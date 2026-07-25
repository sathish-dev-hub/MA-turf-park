# JPA, Hibernate & Spring Data — 100 Interview Questions & Answers

A practical interview-preparation guide targeting Spring Boot 3.3.4 (Hibernate 6 as the JPA provider), PostgreSQL, Flyway-managed schema with `spring.jpa.hibernate.ddl-auto=validate`, and `spring.jpa.open-in-view=false`, illustrated with a turf-booking domain.

### 1. What is JPA and how does it differ from Hibernate and Spring Data JPA?

JPA (Jakarta Persistence API) is a *specification* that defines annotations, interfaces (`EntityManager`, `Query`), and lifecycle semantics for object-relational mapping in Java. Hibernate is the most popular *implementation* (provider) of that specification and adds extras beyond the spec such as `@Formula`, multi-tenancy, and second-level cache regions. Spring Data JPA is a higher-level abstraction that sits on top of a JPA provider, generating repository implementations at runtime so you write interfaces instead of boilerplate DAO code.

| Layer | Type | Role |
|-------|------|------|
| JPA | Specification | Standard API & annotations |
| Hibernate | Implementation | Executes JPA, adds vendor features |
| Spring Data JPA | Abstraction | Auto-generates repositories over JPA |

### 2. What is the `EntityManager` and what is its role?

The `EntityManager` is the primary JPA interface for interacting with the persistence context: it persists, finds, merges, and removes entities and creates queries. Each `EntityManager` manages a single persistence context, which is a first-level cache of managed entity instances scoped to a transaction. In Spring, it is typically injected via `@PersistenceContext` and is a thread-safe proxy that delegates to the transaction-bound context. You rarely use it directly with Spring Data, but understanding it is essential for custom queries and flushing behavior.

### 3. What is the persistence context?

The persistence context is a set of managed entity instances that the `EntityManager` tracks within a transaction. It acts as a first-level cache: repeated `find()` calls for the same identifier return the same instance without hitting the database. It also provides automatic dirty checking, so changes to managed entities are flushed to the database at commit without explicit `save()` calls. When the transaction ends, the context is cleared and its entities become detached.

### 4. What are the four entity lifecycle states in JPA?

The states are transient, managed (persistent), detached, and removed. A *transient* entity is a new object not associated with any persistence context and has no database row. A *managed* entity is tracked by the persistence context so changes are auto-flushed. A *detached* entity was once managed but its context closed, and a *removed* entity is scheduled for deletion at flush.

| State | In context? | In DB? | Dirty tracked? |
|-------|-------------|--------|----------------|
| Transient | No | No | No |
| Managed | Yes | Yes (on flush) | Yes |
| Detached | No | Yes | No |
| Removed | Yes | Deleted on flush | N/A |

### 5. How does an entity transition between lifecycle states?

`persist()` moves transient to managed; `find()`/query results are managed. Committing or closing the context moves managed entities to detached, and `merge()` copies a detached entity's state back into a new managed instance. `remove()` moves a managed entity to removed, and after flush its row is deleted. `detach()`/`clear()` explicitly detaches entities.

```java
Booking b = new Booking();        // transient
em.persist(b);                    // managed
em.detach(b);                     // detached
Booking merged = em.merge(b);     // managed again (copy)
em.remove(merged);                // removed
```

### 6. What does `@Entity` do and what are its requirements?

`@Entity` marks a class as a JPA entity mapped to a database table. The class must have a no-argument constructor (at least package-private), must not be final, and needs an identifier field annotated with `@Id`. It cannot be an enum or interface, and persistent fields/properties must not be final. By default the table name is the class name, overridable with `@Table`.

### 7. What is `@Table` used for?

`@Table` customizes the mapping between an entity and its database table, letting you specify the table name, schema, and catalog. It also allows defining `@UniqueConstraint` and `@Index` metadata (the latter used by Hibernate when generating DDL). With Flyway and `ddl-auto=validate`, these constraints must already match the real schema, so `@Table` mainly documents intent and drives validation rather than creating structures.

```java
@Entity
@Table(name = "booking", schema = "turf",
       uniqueConstraints = @UniqueConstraint(columnNames = {"slot_id", "booking_date"}))
public class Booking { }
```

### 8. What is `@Id` and what makes a good primary key?

`@Id` designates the primary key field of an entity, which uniquely identifies each row and each managed instance. A good key is stable, non-nullable, and never reused; surrogate keys (numeric or UUID) are usually preferred over natural keys because business values can change. In PostgreSQL, `bigint` (mapped to `Long`) backed by a sequence is a common choice for high-volume tables like bookings. The identifier is also used in `equals()`/`hashCode()` considerations.

### 9. What are the `@GeneratedValue` strategies?

`@GeneratedValue` defines how primary key values are generated: `AUTO`, `IDENTITY`, `SEQUENCE`, and `TABLE`. `AUTO` lets the provider choose based on the dialect; `IDENTITY` relies on an auto-increment column; `SEQUENCE` uses a database sequence object; and `TABLE` simulates a sequence via a dedicated table (rarely recommended). On PostgreSQL, `SEQUENCE` is generally preferred because it enables JDBC batch inserts.

### 10. Why is `IDENTITY` problematic for batching on PostgreSQL?

With `IDENTITY`, the database assigns the key only when the row is inserted, so Hibernate must execute each insert immediately to learn the generated id. This disables JDBC insert batching, hurting performance for bulk inserts. With `SEQUENCE`, Hibernate can pre-fetch id values (via allocation/pooled optimizers) before inserting, allowing multiple inserts to be batched in a single round trip.

| Aspect | IDENTITY | SEQUENCE |
|--------|----------|----------|
| Key source | Auto-increment column | DB sequence object |
| Batch inserts | Disabled | Supported |
| Extra round trip | On insert | Pre-fetch (poolable) |
| PostgreSQL fit | Works but limits batching | Recommended |

### 11. How do you configure a sequence generator properly on PostgreSQL?

Use `@SequenceGenerator` with an `allocationSize` that matches the sequence's `INCREMENT BY` value to avoid key collisions. A larger `allocationSize` reduces round trips because Hibernate reserves a block of ids per fetch. Ensure Flyway creates the sequence with the same increment so the pooled optimizer stays consistent.

```java
@Id
@GeneratedValue(strategy = GenerationType.SEQUENCE, generator = "booking_seq_gen")
@SequenceGenerator(name = "booking_seq_gen", sequenceName = "booking_seq", allocationSize = 50)
private Long id;
```

### 12. What is the purpose of `@Column`?

`@Column` customizes the mapping of a field to a database column, controlling name, nullability, length, precision/scale, and uniqueness. It also drives DDL validation under `ddl-auto=validate`, so a mismatch (e.g., declared `length=100` but column is `varchar(50)`) can fail startup. Use `insertable`/`updatable=false` for read-only or computed columns. It does not enforce runtime constraints beyond what the database does.

```java
@Column(name = "customer_name", nullable = false, length = 120)
private String customerName;
```

### 13. What is the difference between `@Enumerated(EnumType.STRING)` and `EnumType.ORDINAL`?

`ORDINAL` stores the enum's integer position (0, 1, 2...), while `STRING` stores its name. `ORDINAL` is fragile: reordering enum constants or inserting one in the middle silently corrupts existing data. `STRING` is human-readable and reorder-safe, at the cost of slightly more storage. Always prefer `STRING` for persisted enums.

| Feature | ORDINAL | STRING |
|---------|---------|--------|
| Stored value | Integer index | Enum name |
| Reorder-safe | No | Yes |
| Readable in DB | No | Yes |
| Recommended | Rarely | Yes |

### 14. How do you map an enum with `@Enumerated`?

Annotate the enum field with `@Enumerated(EnumType.STRING)` so Hibernate persists the constant name to a `varchar` column. Ensure the column length accommodates the longest enum name for validation to pass. On PostgreSQL you may also use a native enum type, but a `varchar` check constraint is simpler and portable.

```java
@Enumerated(EnumType.STRING)
@Column(name = "status", nullable = false, length = 20)
private BookingStatus status;   // CONFIRMED, PENDING, CANCELLED
```

### 15. What are `@Embeddable` and `@Embedded`?

`@Embeddable` marks a value-type class whose fields are mapped into the owning entity's table, and `@Embedded` marks the field in the entity that uses it. This models composition (e.g., a `Money` or `Address` value object) without a separate table or identity. Embeddables have no primary key of their own and share the lifecycle of the owning entity.

```java
@Embeddable
public class TimeSlot {
    private LocalTime startTime;
    private LocalTime endTime;
}

@Entity
public class SlotReservation {
    @Embedded
    private TimeSlot timeSlot;
}
```

### 16. How do you reuse an embeddable in two columns of the same entity?

Use `@AttributeOverrides` to remap the embeddable's fields to distinct column names, avoiding collisions. This is common when the same value type appears twice (e.g., a check-in and check-out slot). Each override points a nested field to a specific column.

```java
@Embedded
@AttributeOverrides({
    @AttributeOverride(name = "startTime", column = @Column(name = "checkin_start")),
    @AttributeOverride(name = "endTime",   column = @Column(name = "checkin_end"))
})
private TimeSlot checkInSlot;
```

### 17. What is `@ElementCollection` and when should you use it?

`@ElementCollection` maps a collection of basic types or embeddables into a separate collection table owned by the entity, without those elements being entities themselves. It suits small, entity-owned lists such as tags, amenities, or a set of enum values. Elements have no identity and are fully managed through the parent, meaning updates typically delete and re-insert rows. Avoid it for large collections due to that inefficiency.

```java
@ElementCollection
@CollectionTable(name = "event_categories", joinColumns = @JoinColumn(name = "event_id"))
@Enumerated(EnumType.STRING)
@Column(name = "category")
private Set<EventCategory> categories;   // SPORTS, MUSIC, CORPORATE
```

### 18. How does `@ElementCollection` differ from `@OneToMany`?

`@ElementCollection` holds value types with no identity and no independent lifecycle, whereas `@OneToMany` associates full entities that can exist and be queried on their own. Element collections are always owned and cascade implicitly; child entities in `@OneToMany` have their own repository, id, and can be shared or referenced elsewhere. Choose element collections for simple owned data and `@OneToMany` when children are first-class entities.

### 19. What is the difference between fetch types LAZY and EAGER?

LAZY defers loading the associated data until it is first accessed, issuing an extra query at that point; EAGER loads the association immediately with the owning entity. To-many associations (`@OneToMany`, `@ManyToMany`) default to LAZY, while to-one (`@ManyToOne`, `@OneToOne`) default to EAGER. EAGER can cause performance surprises (extra joins, N+1) and is hard to override per query, so LAZY is generally recommended everywhere.

| Aspect | LAZY | EAGER |
|--------|------|-------|
| Load timing | On first access | With parent |
| Default for -to-many | Yes | No |
| Default for -to-one | No | Yes |
| Risk | LazyInitializationException | N+1 / over-fetch |
| Recommendation | Prefer | Use sparingly |

### 20. What causes `LazyInitializationException` and how do you avoid it?

It occurs when you access a LAZY association after the persistence context (session) has closed, so Hibernate can no longer load it. With `open-in-view=false`, the session closes at the end of the service-layer transaction, so accessing lazy fields in the controller/view fails. Fix it by fetching the data inside the transaction using join fetch, `@EntityGraph`, or by mapping to a DTO before returning. Never "fix" it by re-enabling EAGER or open-in-view as a blanket solution.

### 21. What is the difference between `@OneToOne`, `@OneToMany`, `@ManyToOne`, and `@ManyToMany`?

These annotations model relationship cardinality: `@OneToOne` links one entity to exactly one other, `@ManyToOne` links many rows to one parent (the common foreign-key side), `@OneToMany` is the inverse collection side, and `@ManyToMany` links many rows to many via a join table. The `@ManyToOne`/`@OneToMany` pair is the workhorse for parent-child modeling. `@ManyToMany` requires a join table and is often better modeled as two `@OneToMany` to an explicit link entity when the relationship carries attributes.

### 22. What is the owning side of a relationship and why does it matter?

The owning side is the side that maps to the foreign key column and controls how the relationship is persisted; Hibernate only reads the owning side when writing to the database. In a bidirectional `@OneToMany`/`@ManyToOne`, the `@ManyToOne` side owns the foreign key and the `@OneToMany` uses `mappedBy`. If you set only the inverse side, the change is not persisted, which is a classic bug.

### 23. What does `mappedBy` do?

`mappedBy` marks a relationship side as the *inverse* (non-owning) side and names the field on the owning side that holds the foreign key. It tells Hibernate not to create a separate join column/table for this side because the association is already mapped elsewhere. Only bidirectional relationships use `mappedBy`; unidirectional ones do not.

```java
@Entity
public class Event {
    @OneToMany(mappedBy = "event", cascade = CascadeType.ALL, orphanRemoval = true)
    private List<SlotReservation> reservations = new ArrayList<>();
}

@Entity
public class SlotReservation {
    @ManyToOne
    @JoinColumn(name = "event_id")
    private Event event;   // owning side
}
```

### 24. What is `@JoinColumn`?

`@JoinColumn` specifies the foreign key column on the owning side of a relationship, controlling its name, nullability, and referenced column. Placed on a `@ManyToOne` or the owning `@OneToOne`, it maps the association to an actual FK. Without it, Hibernate derives a default column name (e.g., `event_id`), which may not match your Flyway schema and fail validation.

### 25. Why should you maintain both sides of a bidirectional relationship?

Because the in-memory object graph should stay consistent with what will be persisted; setting only one side can lead to stale collections or unpersisted foreign keys. A common practice is a helper method on the parent that sets both sides. This avoids subtle bugs where a child added to a collection is not linked back to its parent (and vice versa).

```java
public void addReservation(SlotReservation r) {
    reservations.add(r);
    r.setEvent(this);
}
```

### 26. What is the N+1 select problem?

The N+1 problem occurs when you load N parent entities in one query and then trigger one additional query per parent to load a lazy association, resulting in N+1 total queries. For example, fetching 100 bookings then accessing each booking's slot lazily issues 101 queries. It severely degrades performance and often hides behind innocent-looking loops. It happens with both LAZY (per-access) and poorly configured EAGER associations.

### 27. How does a JPQL `JOIN FETCH` solve N+1?

`JOIN FETCH` instructs Hibernate to load the association in the same SQL query as the parent, eliminating the follow-up per-row queries. It is the most direct fix when you know upfront that you need the association. Be aware it can produce duplicate parent rows for to-many fetches (use `DISTINCT`) and does not combine well with pagination on collections.

```java
@Query("select b from Booking b join fetch b.slot where b.status = :status")
List<Booking> findWithSlot(@Param("status") BookingStatus status);
```

### 28. What is `@EntityGraph` and how does it help with N+1?

`@EntityGraph` declaratively specifies which associations to fetch eagerly for a specific query, overriding the default fetch plan without writing a JOIN FETCH JPQL string. It integrates cleanly with Spring Data derived and `@Query` methods and supports pagination better in some cases. It keeps entity mappings LAZY by default while selectively fetching per use case.

```java
@EntityGraph(attributePaths = {"slot", "customer"})
List<Booking> findByStatus(BookingStatus status);
```

### 29. What is batch fetching and how do you configure it?

Batch fetching loads lazy associations for multiple parents in grouped `IN (...)` queries instead of one per parent, turning N+1 into roughly N/batchSize queries. You enable it globally with `hibernate.default_batch_fetch_size` or per association with `@BatchSize`. It is a good default safety net when you cannot always join fetch.

```properties
spring.jpa.properties.hibernate.default_batch_fetch_size=25
```

### 30. Compare the main N+1 remedies.

Each remedy fits different situations: JOIN FETCH is explicit and query-specific, `@EntityGraph` is declarative and reusable, and batch fetching is a broad safety net. Choose based on whether you always need the association and whether pagination is involved.

| Technique | Style | Pagination-friendly | Best for |
|-----------|-------|---------------------|----------|
| JOIN FETCH | Query JPQL | No (to-many) | Known single-query needs |
| @EntityGraph | Declarative | Partially | Reusable per-method fetch |
| Batch fetching | Global/config | Yes | Broad default protection |

### 31. What are the JPA cascade types?

Cascade types propagate entity operations from a parent to its associated entities: `PERSIST`, `MERGE`, `REMOVE`, `REFRESH`, `DETACH`, and `ALL` (all of them). For example, `CascadeType.PERSIST` on `Event.reservations` saves reservations automatically when the event is persisted. Cascades apply only to the association where they are declared and should be chosen deliberately to avoid unintended deletes.

### 32. When should you use `CascadeType.ALL` and when should you avoid it?

Use `CascadeType.ALL` for true parent-owned children whose lifecycle is entirely bound to the parent, such as an `Event` and its `SlotReservation` lines. Avoid it on shared or independently managed associations (e.g., `Booking` to a shared `Customer`), because cascading `REMOVE` could delete data that other entities depend on. When in doubt, cascade only `PERSIST` and `MERGE`.

### 33. What is `orphanRemoval` and how does it differ from `CascadeType.REMOVE`?

`orphanRemoval=true` deletes a child row automatically when it is removed from the parent's collection (i.e., dereferenced), even without deleting the parent. `CascadeType.REMOVE` only deletes children when the *parent itself* is removed. Orphan removal enforces a strict parent-owns-child lifecycle and is ideal for aggregate roots.

| Trigger | orphanRemoval | CascadeType.REMOVE |
|---------|---------------|--------------------|
| Child removed from collection | Deletes child | No effect |
| Parent removed | Deletes child | Deletes child |
| Use case | Owned aggregates | Cascade parent delete |

### 34. What is JPQL and how does it differ from SQL?

JPQL (Jakarta Persistence Query Language) is an object-oriented query language that operates on entities and their fields rather than tables and columns. It is portable across databases because the provider translates it to dialect-specific SQL. Unlike SQL, JPQL understands inheritance, associations, and returns managed entities or projections. It cannot express every database-specific feature, which is where native queries come in.

### 35. When should you use native queries instead of JPQL?

Use native queries for database-specific features JPQL cannot express: window functions, PostgreSQL `JSONB` operators, CTEs, full-text search, or vendor hints. They sacrifice portability and bypass some provider abstractions but give full SQL power. Map results to entities, DTOs, or `@SqlResultSetMapping`. Prefer JPQL/Criteria first, and reach for native SQL only when needed.

### 36. Compare JPQL, native queries, and the Criteria API.

Each approach trades off portability, type safety, and dynamism. JPQL is readable and portable, native SQL is powerful but coupled to the DB, and Criteria builds queries programmatically for dynamic cases.

| Aspect | JPQL | Native SQL | Criteria API |
|--------|------|-----------|--------------|
| Portable | Yes | No | Yes |
| Type-safe | No (string) | No | Yes (metamodel) |
| Dynamic building | Hard | Hard | Easy |
| DB-specific features | Limited | Full | Limited |
| Readability | High | High | Lower |

### 37. What is the Criteria API and why use it?

The Criteria API builds queries programmatically as a typed object tree using `CriteriaBuilder`, `CriteriaQuery`, and `Root`. Its main strength is composing dynamic queries where predicates depend on runtime conditions, avoiding fragile string concatenation. With the JPA metamodel (`Booking_.status`) it is compile-time type-safe. It is more verbose than JPQL, so reserve it for genuinely dynamic scenarios.

```java
CriteriaBuilder cb = em.getCriteriaBuilder();
CriteriaQuery<Booking> q = cb.createQuery(Booking.class);
Root<Booking> b = q.from(Booking.class);
q.select(b).where(cb.equal(b.get("status"), BookingStatus.CONFIRMED));
```

### 38. What is Spring Data `JpaRepository`?

`JpaRepository<T, ID>` is a Spring Data interface providing ready-made CRUD, batch, paging, sorting, and flush operations for an entity. By declaring an interface that extends it, Spring generates the implementation at runtime, eliminating DAO boilerplate. It extends `PagingAndSortingRepository` and `CrudRepository`, adding JPA-specific methods like `saveAndFlush`, `flush`, and `getReferenceById`.

```java
public interface BookingRepository extends JpaRepository<Booking, Long> { }
```

### 39. How do derived query methods work?

Spring Data parses the repository method name into a query at startup, matching keywords like `findBy`, `And`, `Or`, `Between`, `LessThan`, `OrderBy`, and `Containing`. For example, `findByStatusAndBookingDateBetween` generates the corresponding JPQL automatically. This keeps simple queries concise, but long names become unreadable and are better replaced with `@Query`.

```java
List<Booking> findByStatusAndBookingDateBetween(
    BookingStatus status, LocalDate from, LocalDate to);
```

### 40. What is `@Query` and when do you use it?

`@Query` lets you attach an explicit JPQL (or native, with `nativeQuery=true`) query to a repository method, giving full control when derived methods are insufficient. It supports named and positional parameters, projections, and joins/fetches. Use it for complex filtering, aggregations, join fetches, or when a derived method name would be unwieldy.

```java
@Query("select b from Booking b where b.customer.id = :cid and b.status = :st")
List<Booking> findCustomerBookings(@Param("cid") Long cid, @Param("st") BookingStatus st);
```

### 41. What does `@Modifying` do?

`@Modifying` marks a `@Query` as an update or delete (DML) statement rather than a select, so Spring Data calls `executeUpdate()` instead of a query. It must run within a transaction and can optionally clear or flush the persistence context via `flushAutomatically`/`clearAutomatically`. Bulk DML bypasses the persistence context, so managed entities may become stale unless the context is cleared.

```java
@Modifying(clearAutomatically = true)
@Query("update Booking b set b.status = :st where b.bookingDate < :d")
int expireOldBookings(@Param("st") BookingStatus st, @Param("d") LocalDate d);
```

### 42. Why can bulk `@Modifying` queries cause stale data?

Bulk update/delete queries execute directly against the database and do not update entities already loaded in the persistence context. As a result, an in-memory managed entity may hold outdated values compared to the row you just changed. Use `clearAutomatically=true` (or manually clear/refresh) so subsequent reads fetch fresh state. This is a common source of confusing test failures.

### 43. What are projections in Spring Data JPA?

Projections let a query return a subset of an entity's data rather than the full entity, reducing over-fetching. Interface-based projections declare getters Spring maps automatically (closed projections), while class-based projections use a DTO constructor. Projections avoid loading unnecessary columns and lazy associations, improving performance for read-heavy endpoints.

```java
public interface BookingSummary {
    Long getId();
    LocalDate getBookingDate();
    BookingStatus getStatus();
}
List<BookingSummary> findByStatus(BookingStatus status);
```

### 44. What is the difference between closed and open projections?

A closed projection exposes only entity attributes, so Spring can optimize the SQL to select just those columns. An open projection uses `@Value` with SpEL to compute derived values, which forces loading the full entity because the expression can reference anything. Prefer closed projections for performance; use open ones only when you need computed fields.

### 45. How do DTO projections work with JPQL constructor expressions?

You can select directly into a DTO using the `new` keyword with a fully qualified class name in JPQL, invoking a matching constructor. This returns lightweight objects detached from the persistence context, ideal for API responses. It avoids the entity's overhead and lazy-loading pitfalls.

```java
@Query("select new com.turf.dto.BookingDto(b.id, b.bookingDate, b.status) from Booking b")
List<BookingDto> findAllSummaries();
```

### 46. How do you implement pagination with `Pageable`?

Pass a `Pageable` (usually a `PageRequest`) to a repository method and Spring adds `LIMIT`/`OFFSET` plus a count query when returning a `Page`. This lets clients request a page number and size. The `Page` result includes total elements and total pages for building UIs.

```java
Page<Booking> findByStatus(BookingStatus status, Pageable pageable);
// service:
repo.findByStatus(CONFIRMED, PageRequest.of(0, 20, Sort.by("bookingDate").descending()));
```

### 47. What is the difference between `Page` and `Slice`?

`Page` runs an extra count query to know the total number of elements/pages, while `Slice` only knows whether a next slice exists (via fetching size+1). `Slice` is cheaper for infinite-scroll style UIs that do not need total counts. Use `Page` when you must display total pages/records, and `Slice` to avoid the count overhead.

| Feature | Page | Slice |
|---------|------|-------|
| Total count query | Yes | No |
| Knows total pages | Yes | No |
| Knows hasNext | Yes | Yes |
| Cost | Higher | Lower |
| Best for | Numbered pagination | Infinite scroll |

### 48. How does sorting work in Spring Data JPA?

Sorting is expressed with the `Sort` object, either standalone or embedded in a `PageRequest`, and Spring appends an `ORDER BY` clause. You can sort by multiple properties and directions, and use `Sort.by(...)` with typed or string property names. For derived queries you can also embed sorting via `OrderBy` keywords in the method name.

### 49. What are JPA Specifications?

Specifications wrap the Criteria API in a reusable `Specification<T>` functional interface that produces a `Predicate`. They let you compose dynamic query fragments with `and`/`or` and pass them to `JpaSpecificationExecutor` methods. This is ideal for advanced search screens where filters are optional and combinable, avoiding a combinatorial explosion of derived methods.

```java
public interface BookingRepository
    extends JpaRepository<Booking, Long>, JpaSpecificationExecutor<Booking> { }

Specification<Booking> hasStatus(BookingStatus s) {
    return (root, q, cb) -> cb.equal(root.get("status"), s);
}
```

### 50. How do you compose Specifications for dynamic queries?

Build individual specifications for each optional filter and combine only the ones that apply using `Specification.where(...).and(...)`. This keeps queries clean and avoids null-checking inside a monolithic query. The executor then translates the combined predicate to SQL with only the active conditions.

```java
Specification<Booking> spec = Specification.where(null);
if (status != null) spec = spec.and(hasStatus(status));
if (date != null)   spec = spec.and(onDate(date));
List<Booking> results = repo.findAll(spec, pageable).getContent();
```

### 51. What is optimistic locking and how does `@Version` implement it?

Optimistic locking assumes conflicts are rare and detects them at write time using a version column. A field annotated with `@Version` (int, long, or timestamp) is incremented on each update, and Hibernate adds `WHERE version = ?` to the update statement. If no row matches (because another transaction already bumped the version), an `OptimisticLockException` is thrown, and the application retries or informs the user. No database locks are held during the read.

```java
@Version
private long version;
```

### 52. Why is optimistic locking well suited to a booking system?

In a turf-booking system, many users may view the same slot concurrently but conflicts (two confirmations of the same slot) are relatively rare, so holding pessimistic locks would hurt throughput. Optimistic locking lets reads run lock-free and only rejects the losing writer at commit, who can retry. This maximizes concurrency while still preventing lost updates on the `Booking` row.

### 53. What is pessimistic locking and when do you use it?

Pessimistic locking acquires a database lock when reading the row, blocking other transactions until it commits, via `PESSIMISTIC_READ` or `PESSIMISTIC_WRITE`. Use it when contention is high or a conflict is unacceptable and retrying is costly, such as decrementing scarce inventory. It reduces concurrency and risks deadlocks, so use it narrowly and with lock timeouts.

```java
@Lock(LockModeType.PESSIMISTIC_WRITE)
@Query("select s from SlotReservation s where s.id = :id")
Optional<SlotReservation> lockForUpdate(@Param("id") Long id);
```

### 54. Compare optimistic and pessimistic locking.

The choice depends on contention level and cost of conflict. Optimistic favors throughput; pessimistic guarantees serialized access at the cost of blocking.

| Aspect | Optimistic | Pessimistic |
|--------|-----------|-------------|
| Locks held | None until commit | On read |
| Mechanism | `@Version` check | DB row lock |
| Best when | Conflicts rare | Conflicts frequent |
| Failure mode | OptimisticLockException | Blocking / deadlock |
| Concurrency | High | Lower |

### 55. What is the first-level cache?

The first-level cache is the persistence context itself, scoped to a single `EntityManager`/transaction, and is always on. Within one transaction, repeated lookups of the same entity by id return the cached instance and do not hit the database again. It also enables dirty checking. It is cleared when the transaction ends or `clear()` is called.

### 56. What is the second-level cache and how does it differ?

The second-level cache is a shared, provider-managed cache spanning multiple sessions/transactions and even the whole application, storing entity/collection data by id. Unlike L1, it must be explicitly enabled and configured with a provider (e.g., Ehcache, Infinispan) and `@Cacheable` on entities. It reduces database hits for frequently read, rarely changed data but adds invalidation complexity.

| Aspect | First-level (L1) | Second-level (L2) |
|--------|------------------|-------------------|
| Scope | Per persistence context | Application-wide |
| Enabled by default | Yes | No |
| Shared across tx | No | Yes |
| Config needed | None | Provider + @Cacheable |

### 57. What is the query cache and its caveat?

The query cache stores the result *identifiers* of a query keyed by the query string and parameters, and must be used together with the second-level cache to resolve those ids to entities. It helps when the same query runs repeatedly against slowly changing data. Its caveat is that it invalidates whenever any queried table changes, so on write-heavy tables it can hurt more than help.

### 58. What is `@Transactional` and how does Spring implement it?

`@Transactional` declares that a method (or class) should run within a database transaction, with Spring managing begin, commit, and rollback via AOP proxies. When a proxied bean's method is called, Spring opens a transaction, binds the `EntityManager` to it, and commits or rolls back based on the outcome. Because it is proxy-based, self-invocation within the same class bypasses it, and it should typically live on the service layer.

### 59. What are the transaction propagation types?

Propagation controls how a transactional method participates in an existing transaction. `REQUIRED` (default) joins an existing one or starts a new one; `REQUIRES_NEW` suspends any current transaction and starts an independent one; `SUPPORTS` runs in a transaction if present else non-transactionally; `MANDATORY` requires one; `NOT_SUPPORTED` suspends; `NEVER` fails if one exists; and `NESTED` uses savepoints. Choosing correctly affects atomicity boundaries.

### 60. When would you use `REQUIRES_NEW`?

Use `REQUIRES_NEW` when a unit of work must commit independently of the caller's transaction, such as writing an audit log or notification that should persist even if the main transaction rolls back. It suspends the outer transaction, runs in its own, and resumes the outer one afterward. Beware of connection pool exhaustion and that the two transactions cannot see each other's uncommitted changes.

```java
@Transactional(propagation = Propagation.REQUIRES_NEW)
public void recordAudit(AuditEvent e) { auditRepo.save(e); }
```

### 61. What do isolation levels control in `@Transactional`?

Isolation determines how one transaction's uncommitted or in-progress changes are visible to others, trading consistency against concurrency. The levels are `READ_UNCOMMITTED`, `READ_COMMITTED`, `REPEATABLE_READ`, and `SERIALIZABLE`, addressing dirty reads, non-repeatable reads, and phantom reads respectively. PostgreSQL defaults to `READ_COMMITTED` and does not support `READ_UNCOMMITTED` (it behaves as `READ_COMMITTED`). Raise isolation only when the anomaly you are preventing actually matters.

### 62. What concurrency anomalies do isolation levels prevent?

Each higher isolation level prevents additional anomalies at the cost of concurrency.

| Isolation | Dirty read | Non-repeatable read | Phantom read |
|-----------|-----------|---------------------|--------------|
| READ_UNCOMMITTED | Possible | Possible | Possible |
| READ_COMMITTED | Prevented | Possible | Possible |
| REPEATABLE_READ | Prevented | Prevented | Possible* |
| SERIALIZABLE | Prevented | Prevented | Prevented |

(*PostgreSQL's `REPEATABLE_READ` snapshot isolation also prevents most phantoms.)

### 63. What does `@Transactional(readOnly = true)` do?

`readOnly = true` signals that the transaction performs no writes, which lets Hibernate set the flush mode to `MANUAL` (skipping dirty-checking/auto-flush) and allows the JDBC driver/database to optimize (e.g., routing to read replicas). It reduces overhead for query-only service methods and prevents accidental writes. It is a hint, not a hard guarantee that writes will fail, though flushing is suppressed.

### 64. What are the default rollback rules for `@Transactional`?

By default, Spring rolls back on unchecked exceptions (`RuntimeException` and `Error`) but *commits* on checked exceptions. You can customize this with `rollbackFor` and `noRollbackFor`. This surprises many developers who throw checked exceptions expecting a rollback; either make the exception unchecked or specify `rollbackFor`.

```java
@Transactional(rollbackFor = BookingConflictException.class)
public Booking confirm(Long id) { /* ... */ }
```

### 65. Why does self-invocation break `@Transactional`?

Because Spring applies transactions via a proxy that wraps the bean, a call from one method of the bean to another `this.method()` bypasses the proxy, so the annotation is ignored. The transaction advice never runs for the inner call. Fix it by moving the transactional method to another bean, self-injecting the proxy, or restructuring the call flow.

### 66. What is flushing and what are the flush modes?

Flushing synchronizes the persistence context's pending changes to the database by issuing the queued SQL, without committing. `FlushModeType.AUTO` (default) flushes before query execution and at commit to keep queries consistent, while `COMMIT` flushes only at transaction commit. Read-only transactions effectively use manual flushing. Explicit `flush()` forces it immediately, useful to surface constraint violations early.

### 67. What is dirty checking?

Dirty checking is Hibernate's automatic detection of changes to managed entities by comparing their current state to a snapshot taken at load time. At flush, it generates `UPDATE` statements only for entities whose fields actually changed, so you never call `save()` for an already-managed entity. This is why modifying a managed `Booking` inside a transaction persists automatically. It works only for managed (not detached) entities.

### 68. How can you reduce dirty-checking overhead for read-heavy operations?

Mark query methods `@Transactional(readOnly = true)` so Hibernate skips taking and comparing entity snapshots and does not auto-flush. Alternatively, use DTO projections that return non-managed objects, so there is nothing to dirty-check. For large read sets, detaching entities or using stateless sessions also helps. These reduce memory and CPU cost on hot read paths.

### 69. What are `@PrePersist` and `@PreUpdate` used for?

They are entity lifecycle callbacks invoked automatically before an entity is inserted (`@PrePersist`) or updated (`@PreUpdate`). Common uses include setting timestamps, normalizing data, or computing derived fields without external code. They run within the persistence lifecycle, so keep them lightweight and side-effect-free (no new DB queries).

```java
@PrePersist
void onCreate() { this.createdAt = Instant.now(); }
@PreUpdate
void onUpdate() { this.updatedAt = Instant.now(); }
```

### 70. What are all the JPA lifecycle callback annotations?

JPA defines `@PrePersist`, `@PostPersist`, `@PreUpdate`, `@PostUpdate`, `@PreRemove`, `@PostRemove`, and `@PostLoad`. Pre-callbacks fire before the corresponding SQL, post-callbacks after, and `@PostLoad` runs after an entity is loaded/refreshed. They can live on the entity or in a separate `@EntityListeners` class. Avoid triggering additional persistence operations inside them, as behavior is provider-dependent.

### 71. What is `@EntityListeners` and how does it relate to auditing?

`@EntityListeners` registers an external class whose methods handle lifecycle callbacks for an entity, decoupling cross-cutting logic like auditing from the entity. Spring Data's `AuditingEntityListener` uses this mechanism to populate `@CreatedDate`, `@LastModifiedDate`, `@CreatedBy`, and `@LastModifiedBy`. You enable it with `@EnableJpaAuditing` and annotate audit fields.

```java
@EntityListeners(AuditingEntityListener.class)
@Entity
public class Booking {
    @CreatedDate  private Instant createdAt;
    @LastModifiedDate private Instant updatedAt;
}
```

### 72. How does Spring Data JPA auditing populate the "who" fields?

`@CreatedBy` and `@LastModifiedBy` are filled from an `AuditorAware<T>` bean you provide, which typically reads the current user from `SecurityContextHolder`. Spring calls `getCurrentAuditor()` on insert/update and stores the returned value. This centralizes audit metadata without scattering user-tracking code across services.

```java
@Bean
AuditorAware<String> auditorProvider() {
    return () -> Optional.ofNullable(SecurityContextHolder.getContext().getAuthentication())
                         .map(Authentication::getName);
}
```

### 73. What is `spring.jpa.open-in-view` and why set it to false?

Open Session in View (OSIV) keeps the persistence context (and a database connection) open for the entire HTTP request, including view rendering, so lazy associations can be loaded in the controller/view. Setting `open-in-view=false` closes the context at the end of the service transaction, which is better for performance and connection-pool health but requires fetching all needed data within the transaction. It surfaces `LazyInitializationException` early, forcing correct fetch design.

### 74. What problems does `open-in-view=true` cause?

With OSIV enabled, a database connection is held for the whole request lifecycle, which can exhaust the connection pool under load and hide N+1 problems in the view layer. Lazy loads happen outside the transaction boundary, making query behavior unpredictable and harder to optimize. It also blurs layer responsibilities by letting the presentation layer trigger database access. Disabling it enforces cleaner boundaries.

### 75. How do you design services when `open-in-view=false`?

Fetch everything the caller needs inside the transactional service method using join fetch, `@EntityGraph`, or DTO projections, and return DTOs/fully initialized objects. Never return managed entities with un-initialized lazy associations to the controller. This makes data access explicit and predictable and avoids lazy exceptions after the session closes.

### 76. What is Flyway and why use it with JPA?

Flyway is a database migration tool that applies versioned, ordered SQL scripts to evolve the schema deterministically across environments. Using it with JPA separates schema ownership (Flyway) from ORM mapping (JPA), giving you reviewable, repeatable migrations under version control. It runs on application startup before Hibernate validates the schema. This is far safer than letting Hibernate generate DDL.

### 77. Why combine Flyway with `ddl-auto=validate`?

`validate` tells Hibernate to check that the entity mappings match the existing schema (created by Flyway) and fail fast on mismatch, without modifying the database. Flyway owns all schema changes, while `validate` acts as a guardrail catching drift between entities and tables at startup. This gives controlled migrations plus mapping verification.

```properties
spring.jpa.hibernate.ddl-auto=validate
spring.flyway.enabled=true
```

### 78. What are the `ddl-auto` options and their risks?

`none` does nothing, `validate` checks mappings, `update` alters the schema to match entities, and `create`/`create-drop` drop and recreate tables. `update` is dangerous in production because it can make unreviewed, potentially destructive changes and does not handle all migrations correctly. `create-drop` destroys data on shutdown. For managed schemas, use `validate` with Flyway.

| Option | Effect | Prod-safe |
|--------|--------|-----------|
| none | No action | Yes |
| validate | Verify mappings | Yes |
| update | Auto-alter schema | No |
| create | Drop + recreate | No |
| create-drop | Recreate, drop on exit | No |

### 79. What kinds of mismatches will `validate` catch (and miss)?

`validate` catches missing tables/columns, wrong column types (to a degree), and missing sequences declared in mappings, failing startup with a clear error. It does *not* validate every detail such as nullability nuances, default values, check constraints, foreign keys, or index existence in all cases. So it is a safety net, not a full schema contract; rely on Flyway reviews for the rest.

### 80. How should Flyway migration files be named and ordered?

Versioned migrations follow `V<version>__<description>.sql` (e.g., `V3__add_booking_version_column.sql`) and are applied in ascending version order exactly once, tracked in the `flyway_schema_history` table. Repeatable migrations use the `R__` prefix and re-run when their checksum changes. Never edit an already-applied versioned migration; add a new one instead.

### 81. What is the difference between `save`, `saveAndFlush`, and `saveAll`?

`save` persists or merges an entity and schedules the SQL, which is flushed at transaction commit (or auto-flush). `saveAndFlush` immediately flushes to the database, useful to surface constraint errors or read generated values right away. `saveAll` persists a collection efficiently in one method call, still deferring the flush.

| Method | Flush timing | Use case |
|--------|-------------|----------|
| save | At commit/auto-flush | Normal persistence |
| saveAndFlush | Immediately | Need instant SQL/errors |
| saveAll | At commit | Batch of entities |

### 82. How does `save` behave for new vs existing entities?

Spring Data's `SimpleJpaRepository.save` calls `persist()` if the entity is new and `merge()` otherwise. Newness is determined by the id being null (or by `Persistable.isNew()`), so an entity with a manually assigned id may be treated as existing and trigger an unnecessary select before update. For assigned identifiers, implement `Persistable` to control the new-entity check. This avoids surprising extra queries.

### 83. What is the difference between `getReferenceById` and `findById`?

`findById` executes a select immediately and returns an `Optional` with the loaded entity (or empty). `getReferenceById` returns a lazy proxy without hitting the database, deferring the load until a non-id property is accessed. Use the reference when you only need to set a foreign key association (e.g., linking a `Booking` to an existing `Customer`) to avoid an unnecessary select. Accessing it later can throw `EntityNotFoundException` if the row does not exist.

### 84. Why should `equals()` and `hashCode()` be handled carefully for entities?

Entities are mutable and often lack an id until persisted, so using all fields or the generated id naively breaks the contract when an entity moves between transient and managed states (its hash changes after insert). A common safe approach is to base `equals()` on a business/natural key, or return a constant `hashCode()` and compare id when present. Getting this wrong corrupts `HashSet`/`HashMap` collections of entities. Never rely on Lombok's default `@Data` for entities.

### 85. What is the difference between unidirectional and bidirectional relationships?

A unidirectional relationship is navigable from only one entity, while a bidirectional one is navigable from both and requires a `mappedBy` on the inverse side. Bidirectional gives convenient traversal but demands keeping both sides in sync and can complicate serialization (infinite loops). Unidirectional is simpler; add the inverse side only when you actually need to navigate it.

### 86. How do you avoid infinite recursion when serializing bidirectional entities?

Do not serialize managed entities directly; map to DTOs that include only the needed direction. If you must serialize entities, use `@JsonManagedReference`/`@JsonBackReference` or `@JsonIgnore` on one side to break the cycle. DTOs are the cleaner solution and also avoid leaking lazy proxies and internal fields.

### 87. What is a `@MappedSuperclass`?

`@MappedSuperclass` defines common persistent fields (like audit timestamps or an id) in a base class whose mappings are inherited by entities, but the base class itself is not an entity and has no table. It is ideal for a shared `BaseEntity` with `@Id`, `@Version`, and audit fields. Unlike entity inheritance, you cannot query or associate against a `@MappedSuperclass` polymorphically.

```java
@MappedSuperclass
public abstract class BaseEntity {
    @Id @GeneratedValue(strategy = GenerationType.SEQUENCE) Long id;
    @Version long version;
}
```

### 88. What are the JPA inheritance mapping strategies?

JPA supports `SINGLE_TABLE` (all subclasses in one table with a discriminator), `JOINED` (a table per class joined by key), and `TABLE_PER_CLASS` (a full table per concrete class). `SINGLE_TABLE` is fastest but forces subclass columns to be nullable; `JOINED` is normalized but requires joins; `TABLE_PER_CLASS` avoids joins but complicates polymorphic queries. Choose based on query patterns and data shape.

| Strategy | Tables | Polymorphic query | Nullability |
|----------|--------|-------------------|-------------|
| SINGLE_TABLE | 1 | Fast | Subclass cols nullable |
| JOINED | 1 per class | Needs joins | Normalized |
| TABLE_PER_CLASS | 1 per concrete | Union queries | Independent |

### 89. What is a `@DiscriminatorColumn`?

In `SINGLE_TABLE` (and optionally `JOINED`) inheritance, the `@DiscriminatorColumn` holds a value identifying which subclass each row represents, and `@DiscriminatorValue` sets that value per subclass. Hibernate uses it to instantiate the correct type and to filter polymorphic queries. Without an explicit definition, a default `DTYPE varchar` column is assumed.

### 90. How do you map a composite primary key?

Use either `@IdClass` with a separate key class, or `@EmbeddedId` with an `@Embeddable` key embedded in the entity. `@EmbeddedId` groups the key fields into one object accessed as a unit, while `@IdClass` keeps them as separate `@Id` fields mirrored by a key class. Both require the key class to be serializable with proper `equals`/`hashCode`. Prefer surrogate keys unless a composite natural key is truly required.

```java
@Embeddable
public class ReservationKey implements Serializable {
    private Long eventId;
    private Long slotId;
}
@Entity
public class SlotReservation {
    @EmbeddedId private ReservationKey id;
}
```

### 91. What is the difference between `persist` and `merge`?

`persist` makes a new transient entity managed and expects it to be new (persisting an entity with an existing id may fail). `merge` copies the state of a detached (or new) entity into a managed instance and returns that managed copy — the passed argument stays detached. A key gotcha: after `merge`, you must use the returned reference, not the original object.

| Aspect | persist | merge |
|--------|---------|-------|
| Input state | Transient | Detached/transient |
| Returns | void | Managed copy |
| Managed object | The argument | The return value |
| If id exists | May error | Updates row |

### 92. What is the difference between `refresh` and `merge`?

`refresh` reloads a managed entity's state *from* the database, discarding in-memory changes, effectively overwriting the entity with the current row. `merge` does the opposite: it pushes a detached entity's in-memory state *into* the persistence context/database. Use `refresh` to recover the authoritative DB state (e.g., after a bulk update), and `merge` to reattach and save changes.

### 93. How does JDBC batching improve write performance and how do you enable it?

JDBC batching groups multiple insert/update statements into a single round trip, drastically reducing network overhead for bulk writes. Enable it with `hibernate.jdbc.batch_size` and enable ordered inserts/updates so same-type statements batch together. It requires a sequence-based (not IDENTITY) id generator to work for inserts. Combined with `order_inserts`/`order_updates`, it yields large throughput gains.

```properties
spring.jpa.properties.hibernate.jdbc.batch_size=50
spring.jpa.properties.hibernate.order_inserts=true
spring.jpa.properties.hibernate.order_updates=true
```

### 94. How do you process large result sets without exhausting memory?

Avoid loading everything into a list; instead stream results (`Stream<T>` repository methods) or paginate in chunks, and periodically `flush()`/`clear()` the persistence context to release managed entities. Set an appropriate JDBC fetch size and keep the transaction open while streaming. Consider stateless sessions or projections to reduce per-row overhead. This keeps heap usage bounded for large exports.

### 95. What is `FetchType` overriding at query time and its limitations?

Even if a mapping declares LAZY, a specific query can eagerly fetch via JOIN FETCH or `@EntityGraph`; however, you cannot easily make an EAGER mapping lazy at query time. This asymmetry is a key reason to default all associations to LAZY and opt into eager fetching per query. Trying to force lazy on an EAGER mapping usually requires bytecode enhancement or remapping. Design for LAZY-by-default flexibility.

### 96. What is the `@Transactional` interaction with `LazyInitializationException` under `open-in-view=false`?

With OSIV off, the persistence context lives only inside the `@Transactional` service method, so any lazy association accessed after that method returns (e.g., in the controller) throws `LazyInitializationException`. The fix is to initialize needed associations within the transactional boundary or return DTOs. This enforces that data access is complete before the transaction closes. It is a feature, not a bug, guiding correct design.

### 97. How does the persistence context help with the repeatable-read guarantee within a transaction?

Because the first-level cache returns the same managed instance for a given id throughout a transaction, repeated reads of that entity yield consistent in-memory state regardless of concurrent commits. This provides application-level repeatable reads for already-loaded entities even under `READ_COMMITTED` database isolation. Note this applies to entities already in the context; new queries can still see fresh rows. It also means you may need `refresh()` to observe external changes.

### 98. What are common causes of unexpected extra `SELECT` or `UPDATE` statements?

Frequent culprits include EAGER associations triggering joins/N+1, `save` on assigned-id entities forcing a pre-update select, dirty checking updating entities you did not intend to change, and `merge` selecting before updating. Cascades and orphanRemoval can also emit deletes/inserts you did not expect. Enable SQL logging (`show-sql`, `hibernate.format_sql`, statistics) to diagnose. Understanding the persistence context behavior explains most of these.

### 99. How do you write an atomic "confirm booking" operation resilient to concurrency?

Load the `Booking` (and relevant `SlotReservation`) inside a single `@Transactional` method, apply changes, and rely on `@Version` optimistic locking so a concurrent confirmation fails with `OptimisticLockException`. Catch that exception at the caller and retry or return a conflict response. For scarce, highly contended slots, escalate to a `PESSIMISTIC_WRITE` lock on the reservation row. Keep the transaction short to minimize contention.

```java
@Transactional
public Booking confirm(Long id) {
    Booking b = repo.findById(id).orElseThrow();
    if (b.getStatus() != PENDING) throw new BookingConflictException();
    b.setStatus(CONFIRMED);           // version bumped on flush
    return b;                         // dirty checking persists it
}
```

### 100. What are the key JPA best practices for a Spring Boot 3 / PostgreSQL / Flyway stack?

Default associations to LAZY and fetch explicitly via JOIN FETCH or `@EntityGraph`; use `SEQUENCE` id generation with tuned `allocationSize` and JDBC batching for write throughput. Persist enums with `EnumType.STRING`, keep `open-in-view=false`, and map to DTOs at service boundaries to avoid lazy exceptions. Let Flyway own the schema with `ddl-auto=validate` as a drift guard, use `@Version` for optimistic locking on contended aggregates like `Booking`, and keep `@Transactional` on the service layer with correct propagation, `readOnly` for queries, and explicit rollback rules. Finally, monitor generated SQL to catch N+1 and unexpected statements early.
