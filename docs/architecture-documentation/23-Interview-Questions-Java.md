# Core Java — 100 Interview Questions & Answers

A modern Core Java interview-prep guide (Java 21 / Spring Boot 3.3.4), covering OOP, collections, generics, exceptions, streams, concurrency, the memory model, JVM internals, GC, and Java 8–21 language features.

## OOP Principles

### 1. What are the four pillars of Object-Oriented Programming?

The four pillars are **encapsulation** (bundling state with the methods that operate on it and hiding internal representation), **inheritance** (deriving a type from a base type to reuse and specialize behavior), **polymorphism** (a single reference type invoking different implementations at runtime), and **abstraction** (exposing essential behavior while hiding implementation detail). Together they enable modular, maintainable, and extensible designs. In practice you favor composition and interfaces over deep inheritance hierarchies to keep coupling low.

### 2. What is encapsulation and why is it important?

Encapsulation hides an object's internal state behind a controlled public API, typically by declaring fields `private` and exposing behavior through methods. It protects invariants (a class can validate every mutation), lets you change internal representation without breaking callers, and reduces coupling. It is not merely "getters and setters" — good encapsulation exposes meaningful operations rather than raw field access.

```java
public final class Account {
    private long balanceCents; // hidden representation

    public void withdraw(long cents) {
        if (cents <= 0 || cents > balanceCents) throw new IllegalArgumentException("invalid amount");
        balanceCents -= cents; // invariant enforced in one place
    }
}
```

### 3. Explain inheritance and when you should avoid it.

Inheritance (`class B extends A`) models an "is-a" relationship and lets a subclass reuse and override behavior from its superclass. It is powerful but tightly couples the subclass to the superclass's implementation, which can break encapsulation (the fragile base class problem). Prefer **composition over inheritance** when you only need to reuse code rather than model a genuine subtype, and reserve inheritance for true "is-a" cases where the Liskov Substitution Principle holds.

### 4. What is polymorphism? Distinguish compile-time and runtime polymorphism.

Polymorphism lets the same operation behave differently depending on the actual object. **Runtime (dynamic) polymorphism** is achieved through method overriding and virtual dispatch: the JVM picks the implementation based on the object's runtime type. **Compile-time (static) polymorphism** is achieved through method overloading, resolved by the compiler using the declared argument types.

| Aspect | Overriding (runtime) | Overloading (compile-time) |
|--------|----------------------|----------------------------|
| Resolution | At runtime by object type | At compile time by argument types |
| Signature | Same name and parameters | Same name, different parameters |
| Relationship | Across superclass/subclass | Within the same class (usually) |

### 5. What is abstraction and how does Java support it?

Abstraction focuses on *what* an object does rather than *how* it does it, letting callers depend on a contract instead of a concrete implementation. Java supports abstraction through **interfaces** (pure contracts, now with default/static/private methods) and **abstract classes** (partial implementations). This decouples code so implementations can be swapped — for example depending on a `Repository` interface rather than a specific JDBC class.

### 6. What is method overloading and what are its resolution rules?

Overloading defines multiple methods with the same name but different parameter lists in the same scope. The compiler chooses the most specific applicable method using: (1) exact match / widening primitive conversion, (2) autoboxing/unboxing, then (3) varargs — in that priority order. Return type alone cannot distinguish overloads. Ambiguous calls (e.g., `null` matching two reference types) produce a compile error.

### 7. Explain the difference between association, aggregation, and composition.

All three describe relationships between objects but differ in lifecycle and ownership. **Association** is a general "uses-a" link with no ownership. **Aggregation** is a "has-a" relationship where the part can outlive the whole (a `Team` referencing existing `Player`s). **Composition** is a stronger "owns-a" relationship where the part's lifecycle is bound to the whole (a `House` that creates and owns its `Room`s and destroys them with it).

### 8. What are the SOLID principles?

SOLID is a set of five design principles: **S**ingle Responsibility (a class should have one reason to change), **O**pen/Closed (open for extension, closed for modification), **L**iskov Substitution (subtypes must be usable wherever their base type is expected), **I**nterface Segregation (prefer small, focused interfaces over large ones), and **D**ependency Inversion (depend on abstractions, not concretions). Following them produces loosely coupled, testable code and underpins patterns like dependency injection used heavily in Spring.

## Interfaces vs Abstract Classes

### 9. What is the difference between an interface and an abstract class?

Both define abstract contracts, but they serve different roles. An abstract class can hold state, constructors, and any access modifiers, and a class can extend only one; an interface primarily declares behavior, supports multiple inheritance of type, and cannot hold instance state (only constants).

| Feature | Interface | Abstract class |
|---------|-----------|----------------|
| Multiple inheritance | Yes (implement many) | No (extend one) |
| Instance fields | No (only `public static final`) | Yes |
| Constructors | No | Yes |
| Method bodies | default/static/private | Any concrete methods |
| Use when | Defining a capability/contract | Sharing state + partial implementation |

### 10. What are default methods and why were they added?

Default methods are interface methods with a body, declared with the `default` keyword. They were added in Java 8 so new methods (like `List.sort` or `Iterable.forEach`) could be added to existing interfaces without breaking the thousands of classes already implementing them. They enable interface evolution while preserving backward compatibility, though overuse can blur the line between interfaces and abstract classes.

### 11. How does Java resolve the "diamond problem" with default methods?

When a class inherits conflicting default methods from multiple interfaces, the compiler forces you to resolve the conflict explicitly, otherwise it is a compile error. You override the method and can pick a specific parent using `InterfaceName.super.method()`. Class methods always win over interface defaults ("class wins" rule), and a more specific sub-interface's default overrides a super-interface's.

```java
interface A { default String hi() { return "A"; } }
interface B { default String hi() { return "B"; } }
class C implements A, B {
    public String hi() { return A.super.hi(); } // explicit resolution required
}
```

### 12. Can an interface have private and static methods? Why?

Yes. Since Java 8 interfaces can have `static` methods (utility/factory helpers tied to the interface, not inherited by implementers), and since Java 9 they can have `private` and `private static` methods. Private methods let default/static methods share common logic without exposing that helper as part of the public contract, improving encapsulation within the interface itself.

## equals/hashCode, Immutability, Strings

### 13. Explain the contract between equals() and hashCode().

The contract states: if two objects are equal by `equals()`, they **must** return the same `hashCode()`; if hash codes differ, the objects must not be equal. Unequal objects *may* share a hash code (a collision), which is legal but should be rare for good performance. Violating this breaks hash-based collections like `HashMap` and `HashSet` — an object could be stored under one bucket but searched for in another and never found.

### 14. What happens if you override equals() but not hashCode()?

Two logically equal objects may produce different hash codes, so hash-based collections misbehave: you might `put` a key and then fail to `get` it, or store apparent "duplicates" in a `HashSet`. `Object.hashCode()` is based on identity, not field values, so equal-by-value objects land in different buckets. Always override both together, ideally via `Objects.equals(...)` and `Objects.hash(...)` or by using a `record`.

```java
@Override public boolean equals(Object o) {
    if (this == o) return true;
    if (!(o instanceof Point p)) return false;
    return x == p.x && y == p.y;
}
@Override public int hashCode() { return Objects.hash(x, y); }
```

### 15. What makes an object immutable and why prefer immutability?

An immutable object's state cannot change after construction. To achieve it: make the class `final` (or use a sealed hierarchy), make all fields `private final`, don't expose setters, initialize everything in the constructor, and defensively copy any mutable inputs/outputs. Immutability makes objects inherently thread-safe, safe to cache and share, and safe as `Map` keys, at the cost of creating new objects on "change." `record` types make immutable data carriers concise.

### 16. Why is String immutable in Java?

`String` immutability enables the **string pool** (safe interning and sharing of literals), makes strings safe to use as `HashMap` keys (their hash is cached and stable), improves security (a validated file path or SQL fragment can't be mutated after a check), and makes them inherently thread-safe. The trade-off is that concatenation in loops creates many temporary objects, which is why `StringBuilder` exists.

### 17. Compare String, StringBuilder, and StringBuffer.

`String` is immutable — every "modification" allocates a new object. `StringBuilder` and `StringBuffer` are mutable, append-friendly buffers; `StringBuilder` is not synchronized (faster, single-threaded), while `StringBuffer` is synchronized (thread-safe, legacy).

| Type | Mutable | Thread-safe | Use case |
|------|---------|-------------|----------|
| `String` | No | Yes (immutable) | Fixed text, keys, constants |
| `StringBuilder` | Yes | No | Building strings in one thread |
| `StringBuffer` | Yes | Yes | Legacy multi-threaded building |

### 18. What is the string constant pool and how does intern() work?

The string constant pool is a region (in the heap since Java 7) where the JVM stores unique string literals so identical literals share one object. Two literals `"a" == "a"` are the same reference, but `new String("a")` creates a distinct heap object outside the pool. `String.intern()` returns the pooled instance for a string's value, adding it to the pool if absent — useful for deduplication but rarely needed and easy to misuse.

```java
String a = "hi";
String b = new String("hi");
System.out.println(a == b);          // false (different objects)
System.out.println(a == b.intern()); // true  (interned to pool)
```

## Collections Framework

### 19. Give an overview of the Java Collections Framework hierarchy.

The framework is rooted at `Iterable`, with `Collection` as the base for `List`, `Set`, and `Queue`/`Deque`; `Map` is a separate hierarchy (it doesn't extend `Collection`). `List` allows ordered duplicates (`ArrayList`, `LinkedList`), `Set` disallows duplicates (`HashSet`, `LinkedHashSet`, `TreeSet`), `Queue`/`Deque` model FIFO/LIFO processing (`ArrayDeque`, `PriorityQueue`), and `Map` stores key–value pairs (`HashMap`, `LinkedHashMap`, `TreeMap`). Utility classes `Collections` and factory methods like `List.of(...)` complete the picture.

### 20. Compare ArrayList and LinkedList.

`ArrayList` is backed by a resizable array giving O(1) random access and cache-friendly iteration, while `LinkedList` is a doubly linked list giving O(1) insert/remove at known nodes but O(n) indexed access. In practice `ArrayList` wins for the vast majority of workloads.

| Operation | ArrayList | LinkedList |
|-----------|-----------|------------|
| Get by index | O(1) | O(n) |
| Add at end | Amortized O(1) | O(1) |
| Insert/remove at middle | O(n) (shift) | O(n) to find + O(1) to relink |
| Memory overhead | Low | High (node pointers) |

### 21. How does HashMap work internally (Java 8+)?

A `HashMap` stores entries in an array of buckets indexed by `(n - 1) & hash`, where `hash` is the key's hash code spread by an internal function to reduce collisions. Colliding entries in a bucket form a linked list; once a bucket exceeds a threshold (8 entries) and the table is large enough (≥64), it converts to a balanced **red-black tree** for O(log n) worst-case lookup instead of O(n). When size exceeds `capacity * loadFactor` (default 0.75), the table resizes (doubles) and entries are rehashed.

### 22. Why must HashMap keys be immutable / have stable hashCode?

`HashMap` computes a key's bucket from its hash code at insertion time. If a key's fields (and thus its hash code) change after insertion, its computed bucket no longer matches where it was stored, so lookups fail even though the key is "in" the map. Using immutable keys (or at least never mutating fields that affect `equals`/`hashCode`) guarantees the key stays findable.

### 23. What is the difference between HashMap, LinkedHashMap, and TreeMap?

All implement `Map`, but differ in ordering and performance. `HashMap` gives O(1) average operations with no ordering guarantee. `LinkedHashMap` maintains insertion order (or access order for LRU caches) via a linked list at a small memory cost. `TreeMap` keeps keys sorted (natural order or a `Comparator`) using a red-black tree, giving O(log n) operations and navigation methods like `floorKey`/`ceilingKey`.

### 24. How does HashSet relate to HashMap?

`HashSet` is implemented on top of a `HashMap`: each element is stored as a key in a backing map with a shared dummy value (a constant `PRESENT` object). This means `HashSet`'s uniqueness, hashing behavior, and performance characteristics are inherited directly from `HashMap`, and elements must have correct `equals`/`hashCode`. `LinkedHashSet` and `TreeSet` similarly wrap `LinkedHashMap` and `TreeMap`.

### 25. What is the difference between fail-fast and fail-safe iterators?

**Fail-fast** iterators (from `ArrayList`, `HashMap`, etc.) operate on the live collection and throw `ConcurrentModificationException` if the collection is structurally modified during iteration, detected via a `modCount` field. **Fail-safe** iterators (from `CopyOnWriteArrayList`, `ConcurrentHashMap`) iterate over a snapshot or tolerate concurrent changes, so they don't throw but may not reflect the latest state.

| Aspect | Fail-fast | Fail-safe |
|--------|-----------|-----------|
| On concurrent modification | Throws `ConcurrentModificationException` | No exception |
| Data source | Live collection | Snapshot / tolerant view |
| Examples | `ArrayList`, `HashMap` | `CopyOnWriteArrayList`, `ConcurrentHashMap` |

### 26. How does ConcurrentHashMap achieve thread safety without a global lock?

Modern `ConcurrentHashMap` (Java 8+) locks at the granularity of individual bins/buckets using CAS operations and synchronized blocks on bucket heads, rather than the old segment-based locking. Reads are largely lock-free (fields are `volatile`), and writes only contend when they touch the same bucket, giving high concurrency. It rejects `null` keys and values (to avoid ambiguity in concurrent `get`), and provides atomic aggregate methods like `compute`, `merge`, and `computeIfAbsent`.

### 27. Why does ConcurrentHashMap disallow null keys and values?

In a concurrent map, a `get` returning `null` is ambiguous: it could mean "the key is absent" or "the key maps to `null`." A single-threaded `HashMap` can disambiguate with `containsKey`, but in a concurrent setting the map could change between the two calls, making the check unreliable. Disallowing `null` removes the ambiguity entirely and keeps atomic operations well-defined.

### 28. When would you use CopyOnWriteArrayList?

`CopyOnWriteArrayList` creates a fresh copy of the underlying array on every mutation, so reads never lock and never see partial updates. It's ideal for **read-heavy, write-rare** scenarios such as listener/observer lists or configuration snapshots, where iteration must be safe without synchronization. It's a poor choice for write-heavy workloads because each write is O(n) and allocates a new array.

### 29. What is the difference between Comparable and Comparator?

`Comparable` defines a type's *natural ordering* via `compareTo` implemented on the class itself (single ordering). `Comparator` is an external strategy (`compare`) that defines alternative orderings without modifying the class, and composes nicely with `thenComparing`, `reversed`, and `comparing`.

```java
list.sort(Comparator.comparing(Person::lastName)
                     .thenComparing(Person::firstName)
                     .reversed());
```

### 30. What are the differences between Iterator and ListIterator?

`Iterator` supports forward traversal with `hasNext`/`next` and safe removal via `remove`. `ListIterator` (available only from `List`) additionally supports **bidirectional** traversal (`hasPrevious`/`previous`), index queries (`nextIndex`/`previousIndex`), and in-place `set` and `add` during iteration. Use `ListIterator` when you need to modify or walk a list in both directions.

### 31. What is the difference between Queue and Deque, and why prefer ArrayDeque over Stack?

`Queue` models FIFO processing (`offer`/`poll`/`peek`), while `Deque` (double-ended queue) supports insertion and removal at both ends and can act as a stack or a queue. `ArrayDeque` is preferred over the legacy `Stack` (and `LinkedList`) because `Stack` extends `Vector` and is synchronized/slow, whereas `ArrayDeque` is a fast, non-synchronized, array-backed structure with no capacity restrictions and better cache locality.

### 32. What does the load factor and initial capacity mean for a HashMap?

**Capacity** is the number of buckets (always a power of two); **load factor** (default 0.75) is the fullness threshold that triggers a resize. When entries exceed `capacity * loadFactor`, the map doubles capacity and rehashes, which is expensive. If you know the expected size, pre-size the map (`new HashMap<>(expected / 0.75 + 1)`) to avoid repeated resizing; a lower load factor trades memory for fewer collisions.

### 33. How do the immutable/unmodifiable collection factory methods differ?

`List.of()`, `Set.of()`, and `Map.of()` (Java 9+) create truly **immutable** collections that reject `null` elements and throw `UnsupportedOperationException` on modification. `Collections.unmodifiableList(x)` creates an unmodifiable *view* over a backing collection — the view can't be changed, but changes to the backing collection still show through. Prefer the `of` factories for genuinely constant data.

### 34. What is the difference between Collection.stream() and parallelStream()?

`stream()` processes elements sequentially in the calling thread, while `parallelStream()` splits the source (via a `Spliterator`) across the common ForkJoinPool for concurrent processing. Parallel streams only help for large datasets with CPU-bound, stateless, associative operations and cheap splitting; for small collections, I/O-bound work, or ordered/stateful operations they often perform worse and can starve the shared common pool.

## Generics

### 35. What are generics and what problems do they solve?

Generics parameterize types (`List<String>`) so the compiler enforces type safety and removes the need for casts. Before generics, collections held `Object` and callers had to cast, risking `ClassCastException` at runtime. Generics move those errors to compile time and make APIs self-documenting, at the cost of some complexity around wildcards and type erasure.

### 36. Explain type erasure and its consequences.

Java generics are implemented by **type erasure**: type parameters exist only at compile time and are erased (replaced by their bound, usually `Object`) in bytecode, so `List<String>` and `List<Integer>` share one runtime class. Consequences include: you can't do `new T[]`, can't use `instanceof List<String>`, can't overload methods that differ only by generic type, and generic type info isn't available via reflection at runtime (except in signatures). It exists for backward compatibility with pre-generics code.

### 37. What is the difference between bounded and unbounded wildcards?

An **unbounded wildcard** `List<?>` means "a list of some unknown type" — you can read elements as `Object` but can't add (except `null`). An **upper-bounded** `List<? extends Number>` accepts `Number` and subtypes (read-only for producers). A **lower-bounded** `List<? super Integer>` accepts `Integer` and supertypes (write-friendly for consumers). This drives the PECS rule.

### 38. Explain the PECS principle.

**PECS = "Producer Extends, Consumer Super."** Use `? extends T` when a structure *produces* values you read out of it (you can safely treat them as `T`), and `? super T` when a structure *consumes* values you put into it (you can safely add `T`). This maximizes API flexibility, as seen in `Collections.copy(List<? super T> dest, List<? extends T> src)`.

```java
static <T> void copy(List<? super T> dest, List<? extends T> src) {
    for (T item : src) dest.add(item); // src produces, dest consumes
}
```

### 39. What is a bounded type parameter and when do you need multiple bounds?

A bounded type parameter constrains a type variable, e.g. `<T extends Comparable<T>>` requires `T` to be comparable so you can call `compareTo`. You can specify **multiple bounds** with `&`, e.g. `<T extends Number & Comparable<T>>`; when a class and interfaces are mixed, the class must come first. Bounds let generic code call methods from the bound while staying type-safe.

### 40. Can you create a generic array? Why or why not?

You cannot directly create an array of a parameterized type (`new T[10]` or `new List<String>[10]`) because arrays are **covariant and reified** (they carry runtime type info) while generics are **erased**, so the array couldn't perform its runtime store checks correctly. The workaround is to create an `Object[]` and cast, or better, use a `List<T>`. This mismatch is why `Arrays.asList` and varargs generics can produce heap pollution warnings.

## Exceptions

### 41. What is the difference between checked and unchecked exceptions?

**Checked** exceptions (subclasses of `Exception` excluding `RuntimeException`) must be declared or handled at compile time and represent recoverable conditions (e.g., `IOException`). **Unchecked** exceptions (`RuntimeException` and subclasses) and `Error`s need not be declared and usually indicate programming bugs (e.g., `NullPointerException`) or unrecoverable JVM problems.

| Aspect | Checked | Unchecked |
|--------|---------|-----------|
| Base type | `Exception` (not `RuntimeException`) | `RuntimeException` / `Error` |
| Compiler enforcement | Must handle or declare | Not enforced |
| Represents | Recoverable conditions | Programming errors / fatal issues |
| Example | `IOException`, `SQLException` | `NullPointerException`, `IllegalArgumentException` |

### 42. What is the difference between Exception and Error?

Both extend `Throwable`, but `Exception` represents conditions an application can reasonably catch and handle, while `Error` (e.g., `OutOfMemoryError`, `StackOverflowError`) represents serious JVM-level problems that applications generally should **not** catch or recover from. Catching `Error` is almost always a mistake because the JVM may be in an unstable state.

### 43. How does try-with-resources work and why prefer it?

Try-with-resources declares resources in the `try(...)` header; any resource implementing `AutoCloseable` is closed automatically in reverse order of declaration when the block exits, even on exception. It eliminates verbose, error-prone `finally` blocks and correctly handles **suppressed exceptions** — if both the body and `close()` throw, the body's exception propagates and the close exception is attached via `getSuppressed()`.

```java
try (var in = Files.newInputStream(path);
     var out = Files.newOutputStream(target)) {
    in.transferTo(out);
} // both streams closed automatically, in reverse order
```

### 44. What is exception chaining and why is it useful?

Exception chaining wraps a lower-level cause inside a higher-level exception via the `cause` parameter (`new ServiceException("save failed", sqlEx)`). This preserves the original stack trace and root cause while letting you throw a more meaningful, layer-appropriate exception. Callers see the abstraction they expect, and the full "Caused by:" chain remains available for debugging.

### 45. What are the rules for exception handling with method overriding?

An overriding method may throw the same checked exceptions, fewer, or *narrower* (subclass) checked exceptions than the overridden method — but not new or broader checked exceptions. It can throw any unchecked exceptions regardless. This preserves the Liskov Substitution Principle: code written against the base type's throws clause won't be surprised by unexpected checked exceptions from a subtype.

### 46. What common mistakes should you avoid in exception handling?

Avoid swallowing exceptions with empty `catch` blocks, catching overly broad `Exception`/`Throwable` when you can be specific, and using exceptions for normal control flow (they're expensive due to stack trace capture). Don't log-and-rethrow the same exception repeatedly (duplicate noise), and never lose the original cause when wrapping. Also avoid `return`/`throw` inside `finally`, which silently discards exceptions from the `try` block.

## Streams, Lambdas & Functional Interfaces

### 47. What is a functional interface?

A functional interface is an interface with exactly one abstract method (SAM), optionally annotated `@FunctionalInterface` to enforce that at compile time. It serves as the target type for lambda expressions and method references. Default and static methods don't count toward the single-abstract-method rule, and `java.util.function` provides many ready-made ones like `Function`, `Predicate`, `Supplier`, and `Consumer`.

### 48. What is the difference between a lambda and an anonymous inner class?

A lambda is a concise expression for a functional interface, while an anonymous inner class can implement any interface/class and can have state. Key differences: `this` inside a lambda refers to the enclosing instance (lambdas have no own scope), whereas in an anonymous class `this` refers to the anonymous instance; lambdas don't create a new `.class` file per instance and are compiled via `invokedynamic`, making them lighter.

### 49. Explain the difference between intermediate and terminal stream operations.

**Intermediate** operations (`map`, `filter`, `sorted`, `distinct`) return a new stream and are **lazy** — they build a pipeline but do no work until a terminal operation runs. **Terminal** operations (`collect`, `forEach`, `reduce`, `count`, `findFirst`) trigger evaluation and produce a result or side effect, after which the stream is consumed and cannot be reused. Laziness enables fusion and short-circuiting (e.g., `findFirst` stops early).

### 50. What are method references and what forms do they take?

A method reference is shorthand for a lambda that just calls an existing method, written with `::`. There are four forms: static (`Integer::parseInt`), instance of a particular object (`out::println`), instance of an arbitrary object of a type (`String::toUpperCase`), and constructor (`ArrayList::new`). They improve readability when the lambda body would simply delegate to a named method.

### 51. What is the difference between map and flatMap?

`map` applies a one-to-one transform, producing exactly one output element per input (`Stream<T> -> Stream<R>`). `flatMap` applies a one-to-many transform where each input yields a stream, and it *flattens* those streams into a single stream — ideal for un-nesting `List<List<X>>` or expanding each element into several.

```java
List<List<Integer>> nested = List.of(List.of(1, 2), List.of(3, 4));
List<Integer> flat = nested.stream()
        .flatMap(List::stream)     // flatten inner lists
        .toList();                 // [1, 2, 3, 4]
```

### 52. How does Collectors.groupingBy work?

`Collectors.groupingBy` partitions stream elements into a `Map` keyed by the result of a classifier function, with each value being a list of matching elements by default. A second argument supplies a **downstream collector** to transform each group — e.g., `counting()`, `mapping(...)`, or a nested `groupingBy` for multi-level grouping.

```java
Map<Department, Long> headcount = employees.stream()
        .collect(Collectors.groupingBy(Employee::department, Collectors.counting()));
```

### 53. What is the difference between reduce and collect?

`reduce` performs an **immutable** reduction, combining elements into a single value using an associative accumulator (e.g., summing or concatenating), ideal for simple folds. `collect` performs a **mutable** reduction, accumulating elements into a mutable container (`List`, `Map`, `StringBuilder`) via a `Collector`, which is far more efficient for building collections and supports parallel merging. Use `reduce` for scalar results and `collect` for containers.

### 54. Why should streams avoid stateful and side-effecting operations?

Stream operations are meant to be **stateless** and side-effect-free so they behave correctly and predictably, especially in parallel. Mutating shared state from a `map`/`filter` lambda risks race conditions and non-deterministic results under `parallelStream`, and stateful lambdas break the assumptions that enable fusion and reordering. Prefer collectors and reductions to accumulate results instead of writing to external variables.

### 55. What is the difference between findFirst and findAny?

`findFirst` returns the first element in encounter order (deterministic for ordered streams), while `findAny` returns any element and gives the runtime freedom to return whichever is cheapest — especially in parallel streams where honoring order adds overhead. Both are short-circuiting terminal operations returning an `Optional`. Use `findAny` for better parallel performance when order doesn't matter.

### 56. What are primitive streams and why do they exist?

`IntStream`, `LongStream`, and `DoubleStream` operate on primitives directly, avoiding the boxing/unboxing overhead of `Stream<Integer>`. They add numeric conveniences like `sum()`, `average()`, `range()`, and `summaryStatistics()`. You convert with `mapToInt`/`boxed`, e.g., `list.stream().mapToInt(Integer::intValue).sum()`, which is faster and clearer than a boxed reduction.

## Optional & java.time

### 57. What problem does Optional solve and how should it be used?

`Optional<T>` is a container that explicitly models "a value may be absent," making null-handling intentions visible in the API and reducing `NullPointerException`s. Use it primarily as a **return type** for methods that may have no result, and consume it with `map`, `filter`, `orElse`, `orElseGet`, or `orElseThrow` rather than `isPresent()`/`get()`. It's not intended for fields, method parameters, or collection elements.

### 58. What is the difference between orElse and orElseGet?

`orElse(value)` always evaluates its argument, even when the `Optional` is present, whereas `orElseGet(supplier)` invokes the supplier **only** when the value is absent. If computing the default is expensive or has side effects, use `orElseGet` to avoid needless work.

```java
// createDefault() runs every time with orElse, only when empty with orElseGet
config.find(key).orElseGet(this::createExpensiveDefault);
```

### 59. Why is the java.time API preferred over Date and Calendar?

`java.time` (JSR-310) is immutable and thread-safe, has a clear domain model (`LocalDate`, `LocalTime`, `LocalDateTime`, `ZonedDateTime`, `Instant`, `Duration`, `Period`), and uses sensible 1-based months and a fluent API. The legacy `Date`/`Calendar` classes are mutable, not thread-safe, have confusing 0-based months and 1900-based years, and mix concerns. Always prefer `java.time` for correctness and clarity.

### 60. Explain the difference between Instant, LocalDateTime, and ZonedDateTime.

`Instant` is a point on the UTC timeline (machine timestamp, no zone). `LocalDateTime` is a date-and-time with no time zone or offset — it represents "wall clock" time and is ambiguous globally. `ZonedDateTime` combines a local date-time with a specific `ZoneId`, correctly handling offsets and daylight-saving transitions. Store timestamps as `Instant`/UTC and convert to `ZonedDateTime` only for display.

## Concurrency

### 61. What is the difference between a process and a thread?

A **process** is an independent program with its own memory space and resources, while a **thread** is a lightweight unit of execution within a process that shares the process's heap and resources with sibling threads. Threads are cheaper to create and switch between and communicate via shared memory, but that sharing requires synchronization to avoid data races.

| Aspect | Process | Thread |
|--------|---------|--------|
| Memory | Separate address space | Shared within process |
| Creation cost | High | Lower |
| Communication | IPC (pipes, sockets) | Shared memory |
| Failure isolation | Strong (crash is contained) | Weak (can crash the process) |

### 62. What are the ways to create and run tasks concurrently in Java?

You can extend `Thread`, implement `Runnable`/`Callable` and submit to an `ExecutorService`, use `CompletableFuture` for async pipelines, use parallel streams for data parallelism, or (Java 21) use virtual threads. Modern code almost always favors an `ExecutorService`/`CompletableFuture` or virtual threads over manually managing `Thread` objects, because they decouple task submission from thread management and handle pooling, naming, and lifecycle.

### 63. What is the difference between the synchronized keyword and a ReentrantLock?

`synchronized` is a built-in, block-structured intrinsic lock that is automatically released on exit/exception but offers no flexibility. `ReentrantLock` is an explicit lock with more features: `tryLock` (with timeout), interruptible acquisition, fairness policies, and multiple `Condition` objects — at the cost of requiring a manual `unlock()` in a `finally` block.

| Feature | synchronized | ReentrantLock |
|---------|--------------|---------------|
| Acquire/release | Automatic | Manual (`lock`/`unlock`) |
| Try with timeout | No | Yes (`tryLock`) |
| Interruptible | No | Yes |
| Fairness option | No | Yes |
| Multiple conditions | No (one wait set) | Yes |

### 64. What does the volatile keyword guarantee, and what does it not?

`volatile` guarantees **visibility** (a write is immediately visible to other threads) and prevents certain instruction reorderings by establishing a happens-before edge between a write and subsequent reads. It does **not** provide atomicity for compound actions like `count++` (read-modify-write). Use `volatile` for simple flags/state publication; use atomics or locks for compound updates.

### 65. What are atomic classes and how do they achieve thread safety?

Classes like `AtomicInteger`, `AtomicLong`, and `AtomicReference` provide lock-free, thread-safe operations using low-level **compare-and-swap (CAS)** CPU instructions. Methods like `incrementAndGet` and `compareAndSet` atomically update a value without locking, giving high throughput under contention for single-variable updates. For high-contention counters, `LongAdder` scales even better by striping across cells.

```java
AtomicInteger counter = new AtomicInteger();
counter.incrementAndGet();                 // atomic, lock-free
counter.updateAndGet(v -> v > 10 ? 0 : v + 1);
```

### 66. What is a deadlock and how can you prevent it?

A deadlock occurs when two or more threads each hold a lock the other needs and wait forever. Its four Coffman conditions are mutual exclusion, hold-and-wait, no preemption, and circular wait. Prevent it by acquiring locks in a consistent global order, using `tryLock` with timeouts to back off, minimizing lock scope, and preferring higher-level concurrency utilities over manual locking.

### 67. Explain the ExecutorService and thread pools.

An `ExecutorService` decouples task submission from execution by managing a pool of worker threads that pull tasks from a queue, avoiding the cost of creating a thread per task. `Executors` factory methods create fixed, cached, single, or scheduled pools; `submit` returns a `Future`. Always shut it down (`shutdown`/`awaitTermination`) to release threads, and size the pool to the workload (CPU-bound vs I/O-bound).

### 68. What is the difference between Runnable and Callable?

`Runnable.run()` returns `void` and cannot throw checked exceptions, while `Callable.call()` returns a value and may throw checked exceptions. You submit a `Callable` to an `ExecutorService` and receive a `Future<T>` to retrieve the result or propagated exception. Use `Callable` when a task produces a result or needs to signal failure via a checked exception.

### 69. What is CompletableFuture and why is it useful?

`CompletableFuture` represents an asynchronous computation that you can compose and chain non-blockingly using `thenApply`, `thenCompose`, `thenCombine`, and handle errors with `exceptionally`/`handle`. It avoids blocking on `Future.get()` and enables building pipelines of dependent async steps, combining multiple futures, and specifying which executor runs each stage.

```java
CompletableFuture.supplyAsync(() -> fetchUser(id))
    .thenCompose(user -> fetchOrdersAsync(user))
    .thenApply(this::summarize)
    .exceptionally(ex -> fallbackSummary(ex));
```

### 70. What is the difference between wait/notify and sleep?

`wait()`, `notify()`, and `notifyAll()` are `Object` methods for thread coordination: `wait` **releases** the object's monitor and suspends the thread until notified, so they must be called inside a `synchronized` block. `Thread.sleep()` pauses the current thread for a duration **without releasing** any locks it holds. Always call `wait` in a loop that re-checks the condition to guard against spurious wakeups.

### 71. What is the difference between CountDownLatch and CyclicBarrier?

A `CountDownLatch` lets one or more threads wait until a set of operations complete; it counts down to zero and **cannot be reused**. A `CyclicBarrier` makes a fixed number of threads wait for each other at a common barrier point and **resets** automatically for reuse, optionally running a barrier action. Use a latch for one-shot "wait for N events," and a barrier for repeated phase synchronization.

### 72. What is a ThreadLocal and when is it used?

`ThreadLocal<T>` provides each thread its own independent copy of a variable, avoiding shared-state synchronization for per-thread context (e.g., a `SimpleDateFormat`, a security principal, or a transaction/request context). It's powerful but risky: in thread pools you must `remove()` the value after use to prevent stale data leaking into reused threads and to avoid classloader/memory leaks.

### 73. What is the ForkJoinPool and work stealing?

`ForkJoinPool` is a specialized pool for divide-and-conquer parallelism where tasks recursively split (`fork`) and combine (`join`). It uses **work stealing**: each worker has its own deque, and idle workers "steal" tasks from the tail of busy workers' deques, keeping cores busy and balancing load. It backs parallel streams via the common pool and is ideal for recursive, CPU-bound tasks.

## Java Memory Model & Happens-Before

### 74. What is the Java Memory Model (JMM)?

The JMM is the specification that defines how threads interact through memory — specifically the rules governing when writes by one thread become visible to reads by another, and which reorderings the compiler/CPU may perform. It defines the **happens-before** relationship that programs rely on for correctness. Without it, aggressive optimizations and per-CPU caches could make multithreaded programs behave unpredictably.

### 75. Explain the happens-before relationship with examples.

Happens-before is a guarantee that memory writes from one action are visible and ordered before another action. Key edges include: program order within a thread; unlocking a monitor happens-before a later lock of the same monitor; a `volatile` write happens-before a subsequent read of that field; `Thread.start()` happens-before the started thread's actions; and a thread's actions happen-before another thread's successful `join()`. If two accesses aren't ordered by happens-before and at least one is a write, you have a data race.

### 76. What is a race condition versus a data race?

A **data race** is a specific technical condition: two threads access the same memory location concurrently, at least one writes, and there's no happens-before ordering — this is undefined behavior under the JMM. A **race condition** is a broader correctness bug where the outcome depends on thread timing/interleaving (e.g., check-then-act on a map). You can have a race condition even without a data race (e.g., using atomics incorrectly), so fixing visibility alone isn't always enough.

### 77. Why is double-checked locking tricky, and how is it done correctly?

Double-checked locking tries to avoid locking after initialization by checking the field twice around a synchronized block. It's broken without `volatile` because another thread could observe a partially constructed object due to reordering of the write to the reference and the object's field initializations. The correct form declares the field `volatile`; alternatively use the **initialization-on-demand holder** idiom, which relies on class-loading guarantees.

```java
private static volatile Service instance;
static Service getInstance() {
    if (instance == null) {                 // first check (no lock)
        synchronized (Service.class) {
            if (instance == null)           // second check (locked)
                instance = new Service();
        }
    }
    return instance;
}
```

## JVM Internals

### 78. Describe the JVM runtime memory areas.

The JVM divides memory into: the **heap** (shared, holds all objects, GC-managed), **metaspace** (class metadata, in native memory since Java 8), per-thread **stacks** (frames for method calls and local variables/primitives), the **PC register** (current instruction per thread), and **native method stacks**. Objects live on the heap while references and primitives live on the stack; understanding this split explains `StackOverflowError` (deep recursion) vs `OutOfMemoryError` (heap/metaspace exhaustion).

### 79. Explain the class loading process and its phases.

Class loading proceeds through **loading** (reading bytecode into memory and creating the `Class` object), **linking** — which splits into verification (bytecode safety checks), preparation (allocating static fields with defaults), and resolution (resolving symbolic references) — and finally **initialization** (running static initializers and static field assignments). Initialization is lazy (on first active use) and thread-safe.

### 80. What is the class loader delegation model?

Java class loaders form a parent-first hierarchy (Bootstrap → Platform → Application → custom). When asked to load a class, a loader **delegates** to its parent first and only loads the class itself if the parent can't. This prevents core classes from being overridden by user code (security) and ensures a class is loaded once per loader, giving type identity (a class is identified by its name *and* its loader).

### 81. What is the JIT compiler and how does it optimize code?

The Just-In-Time compiler compiles frequently executed ("hot") bytecode into optimized native machine code at runtime, guided by profiling data the interpreter collects. HotSpot uses tiered compilation (C1 for fast startup, C2 for peak performance) and applies optimizations like inlining, escape analysis, loop unrolling, and dead-code elimination. Because it uses runtime profiles, JIT-compiled code can outperform statically compiled code, and it can deoptimize when speculative assumptions break.

### 82. What is escape analysis?

Escape analysis is a JIT optimization that determines whether an object's reference "escapes" the method/thread that created it. If an object doesn't escape, the JVM can apply optimizations like **scalar replacement** (allocating its fields in registers/stack instead of the heap), **stack allocation**, and **lock elision** (removing synchronization on a thread-confined object). This reduces heap pressure and GC work for short-lived local objects.

### 83. What is the difference between the stack and the heap?

The **stack** is per-thread, stores method frames with local variables and primitives and object references, and is automatically reclaimed as methods return (LIFO) — fast but limited in size. The **heap** is shared across threads, stores all objects and arrays, and is managed by the garbage collector.

| Aspect | Stack | Heap |
|--------|-------|------|
| Scope | Per thread | Shared |
| Stores | Frames, primitives, references | Objects, arrays |
| Reclamation | Automatic on return | Garbage collector |
| Error on exhaustion | `StackOverflowError` | `OutOfMemoryError` |

### 84. What is metaspace and how does it differ from PermGen?

Metaspace (Java 8+) stores class metadata (class structures, method data) in **native memory** rather than the fixed-size heap region that the old PermGen used. Because it grows in native memory by default (bounded by `MaxMetaspaceSize`), it greatly reduces the classic `OutOfMemoryError: PermGen space` failures common with dynamic class generation. It's still garbage-collected when class loaders become unreachable.

## Garbage Collection

### 85. Explain the generational garbage collection model.

Generational GC is based on the **weak generational hypothesis**: most objects die young. The heap is split into a **young generation** (Eden + two survivor spaces) where new objects are allocated and minor GCs run frequently and cheaply, and an **old (tenured) generation** for long-lived objects collected by less frequent, more expensive major/full GCs. Objects surviving several minor GCs are promoted to the old generation.

### 86. How does the G1 garbage collector work?

G1 (the default since Java 9) divides the heap into many equal-sized **regions** that are dynamically assigned as Eden, survivor, or old. It's a mostly-concurrent, region-based collector that prioritizes collecting regions with the most garbage ("garbage first") to meet a configurable **pause-time target**. This makes it well-suited to large heaps where predictable, moderate pauses matter more than raw throughput.

### 87. What are ZGC and Shenandoah, and when would you use them?

ZGC and Shenandoah are **low-latency**, mostly-concurrent collectors designed to keep GC pauses very low (sub-millisecond for ZGC) even on multi-terabyte heaps, by doing relocation and marking concurrently with the application using techniques like colored pointers and load barriers. Use them for latency-sensitive services (trading, real-time APIs) where consistent response times matter more than maximum throughput. G1 remains a good general-purpose default.

### 88. What is a memory leak in Java, given garbage collection?

Even with GC, a "leak" happens when objects are no longer needed but remain **reachable**, so the collector can't reclaim them and the heap grows. Common causes include unbounded caches/collections, forgotten listeners, `ThreadLocal`s not removed in pooled threads, and static references holding onto large graphs. You diagnose them with heap dumps and profilers (e.g., looking for dominators and GC roots).

### 89. What are strong, soft, weak, and phantom references?

These reference types tell the GC how aggressively to reclaim an object. A **strong** reference prevents collection. A **soft** reference is cleared only when memory is low (good for memory-sensitive caches). A **weak** reference is cleared at the next GC once no strong refs remain (used by `WeakHashMap`). A **phantom** reference is enqueued after finalization for advanced post-mortem cleanup and never returns the referent.

## Java 8–21 Language Features

### 90. What is the var keyword and what are its limitations?

`var` (Java 10) enables local-variable type inference: the compiler infers the type from the initializer, reducing boilerplate for verbose generic types. It's purely compile-time (Java stays statically typed) and only works for **local variables with an initializer**, `for` loops, and try-with-resources. It can't be used for fields, method parameters, return types, or without an initializer, and shouldn't be used when it hurts readability.

### 91. What are records and what do they give you?

A `record` (Java 16) is a concise, immutable data carrier: you declare its components and the compiler generates the canonical constructor, private final fields, accessors, and `equals`/`hashCode`/`toString`. Records are implicitly `final`, can't extend classes, and support **compact constructors** for validation. They're ideal for DTOs, value objects, and multiple-return-value holders.

```java
public record Point(int x, int y) {
    public Point {                       // compact constructor validates
        if (x < 0 || y < 0) throw new IllegalArgumentException("negative");
    }
}
```

### 92. What are sealed classes and interfaces?

Sealed types (Java 17) restrict which classes may extend or implement them via a `permits` clause, giving you a closed, known set of subtypes. Each permitted subtype must be declared `final`, `sealed`, or `non-sealed`. They model algebraic/closed hierarchies precisely and pair with pattern matching for **exhaustive** `switch` — the compiler knows all cases, so no default branch is needed.

```java
public sealed interface Shape permits Circle, Rectangle {}
public record Circle(double r) implements Shape {}
public record Rectangle(double w, double h) implements Shape {}
```

### 93. What is pattern matching for instanceof?

Pattern matching for `instanceof` (Java 16) binds the tested object to a typed variable in one step, eliminating the redundant cast. If the `instanceof` succeeds, the pattern variable is in scope wherever the type is guaranteed (flow scoping), making conditional logic cleaner and safer.

```java
if (obj instanceof String s && !s.isBlank()) {
    System.out.println(s.length());   // 's' is a String, no explicit cast
}
```

### 94. What is pattern matching for switch?

Pattern matching for `switch` (finalized in Java 21) lets a `switch` match on the runtime type of a value and bind it, optionally with `when` guards, replacing long `if-else instanceof` chains. Combined with sealed types it enables **exhaustiveness** checking, and it also handles `null` explicitly with a `case null` label.

```java
String describe(Shape s) {
    return switch (s) {
        case Circle c    -> "circle r=" + c.r();
        case Rectangle r when r.w() == r.h() -> "square";
        case Rectangle r -> "rectangle";
    };
}
```

### 95. What is the difference between switch statements and switch expressions?

A `switch` **statement** executes side effects and uses fall-through with `break`, while a `switch` **expression** (Java 14) produces a value using arrow labels (`->`) with no fall-through, and can be assigned directly. Switch expressions are more concise and safer (no accidental fall-through), require exhaustive cases, and use `yield` to return a value from a block.

```java
int days = switch (month) {
    case FEB -> 28;
    case APR, JUN, SEP, NOV -> 30;
    default -> 31;
};
```

### 96. What are text blocks?

Text blocks (Java 15) are multi-line string literals delimited by triple quotes `"""`, which preserve formatting and eliminate most escaping and concatenation for JSON, SQL, HTML, etc. The compiler intelligently strips incidental leading whitespace based on the closing delimiter's indentation, and supports `\` (suppress newline) and `\s` (significant space) escapes.

```java
String json = """
    {
        "name": "Ada",
        "role": "engineer"
    }
    """;
```

### 97. What are virtual threads and why do they matter?

Virtual threads (Project Loom, finalized in Java 21) are lightweight threads managed by the JVM rather than the OS, so you can run millions of them cheaply. When a virtual thread blocks on I/O, it's *unmounted* from its carrier platform thread, freeing that OS thread for other work — giving simple blocking-style code the scalability of async code. This is why Spring Boot's `spring.threads.virtual.enabled=true` lets a thread-per-request server scale to huge concurrency without a reactive rewrite.

```java
try (var executor = Executors.newVirtualThreadPerTaskExecutor()) {
    IntStream.range(0, 100_000).forEach(i ->
        executor.submit(() -> { blockingIoCall(); return null; }));
}
```

### 98. What is the difference between platform threads and virtual threads?

A **platform thread** is a thin wrapper over an OS thread — expensive (≈1MB stack) and limited to thousands. A **virtual thread** is scheduled by the JVM onto a small pool of platform (carrier) threads and is cheap enough to have millions, blocking-friendly.

| Aspect | Platform thread | Virtual thread |
|--------|-----------------|----------------|
| Backed by | OS thread | JVM scheduler on carriers |
| Count feasible | Thousands | Millions |
| Cost of blocking | Ties up an OS thread | Unmounts carrier, cheap |
| Best for | CPU-bound work | High-concurrency I/O-bound work |

### 99. What pitfalls should you watch for with virtual threads?

Avoid **pinning**: a virtual thread that blocks inside a `synchronized` block or a native call can't unmount its carrier, so use `ReentrantLock` instead of `synchronized` around blocking calls (largely mitigated in later releases). Don't pool virtual threads (create one per task; they're cheap), and don't rely on `ThreadLocal` for expensive caching since there may be millions of threads. CPU-bound work sees no benefit — virtual threads shine for I/O-bound concurrency.

### 100. What are some other notable additions across Java 8–21?

Beyond the headline features: **Java 8** brought lambdas, streams, `Optional`, `java.time`, and default methods; **Java 9** added the module system (JPMS), `var` came in **10**, and the HTTP/2 `HttpClient` was standardized in **11**. **Records, sealed classes, and pattern matching** matured across 14–21, and **Java 21** (an LTS) delivered virtual threads, sequenced collections (`SequencedCollection`/`getFirst`/`getLast`), and record patterns for deconstruction. Staying on LTS releases (11, 17, 21) with modern features keeps code concise, safe, and performant.
