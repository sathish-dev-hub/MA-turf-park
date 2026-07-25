# SQL & PostgreSQL — 100 Interview Questions & Answers

A focused interview-prep guide for a PostgreSQL backend using Flyway migrations and Spring Data JPA/Hibernate, covering relational modeling, SQL fundamentals, indexing, transactions, MVCC, and schema evolution.

### 1. What is a relational database?

A relational database organizes data into tables (relations) made of rows (tuples) and columns (attributes), where relationships between tables are expressed through keys rather than pointers. It is based on relational algebra and set theory, and it is queried declaratively with SQL. PostgreSQL is an object-relational database that adds rich types, extensibility, and standards compliance on top of the relational model. The engine guarantees data integrity through constraints and transactions.

### 2. What is a primary key?

A primary key uniquely identifies each row in a table and cannot contain NULL values. A table can have only one primary key, though it may span multiple columns (a composite primary key). In PostgreSQL, defining a primary key automatically creates a unique B-tree index to enforce uniqueness and speed up lookups.

```sql
CREATE TABLE turfs (
  id BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
  name TEXT NOT NULL
);
```

### 3. What is a foreign key?

A foreign key is a column (or set of columns) that references the primary key or a unique key of another table, enforcing referential integrity. It guarantees that a child row cannot reference a parent that does not exist. You can control behavior on parent deletion/update with `ON DELETE`/`ON UPDATE` actions such as `CASCADE`, `SET NULL`, or `RESTRICT`.

```sql
CREATE TABLE bookings (
  id BIGINT PRIMARY KEY,
  turf_id BIGINT NOT NULL REFERENCES turfs(id) ON DELETE CASCADE
);
```

### 4. What is a unique key and how does it differ from a primary key?

A unique key enforces that all values in a column (or combination of columns) are distinct, but unlike a primary key it permits one or more NULLs (since NULL is not equal to NULL in SQL). A table can have many unique constraints but only one primary key. Both are backed by unique indexes in PostgreSQL.

| Aspect | Primary Key | Unique Key |
|---|---|---|
| NULLs allowed | No | Yes (typically multiple) |
| Count per table | One | Many |
| Purpose | Row identity | Enforce distinct values |
| Index created | Yes (unique) | Yes (unique) |

### 5. What is a composite key?

A composite key is a key made up of two or more columns that together uniquely identify a row, used when no single column is unique on its own. For example, in a junction table linking players and teams, the pair `(player_id, team_id)` may form the primary key. Column order in a composite key matters for the underlying index and how it can be used for lookups.

### 6. What is a surrogate key vs a natural key?

A natural key is derived from real-world data that already uniquely identifies a row (e.g., email, ISBN), while a surrogate key is a system-generated artificial value (e.g., an auto-increment ID or UUID) with no business meaning. Surrogate keys are stable and simple to join on, whereas natural keys avoid an extra column but can change over time. Most modern schemas use surrogate primary keys with unique constraints on natural keys.

### 7. What is normalization and why do we do it?

Normalization is the process of structuring tables to reduce data redundancy and avoid update, insert, and delete anomalies by decomposing them according to functional dependencies. It generally increases data integrity and makes updates cheaper because each fact is stored once. The trade-off is more joins at query time, which is why highly read-heavy systems sometimes denormalize selectively.

### 8. Explain 1NF, 2NF, and 3NF.

**1NF** requires atomic (indivisible) column values and no repeating groups. **2NF** requires 1NF plus that every non-key attribute depends on the whole primary key (no partial dependency on part of a composite key). **3NF** requires 2NF plus no transitive dependencies (non-key attributes must not depend on other non-key attributes).

| Form | Rule | Fixes |
|---|---|---|
| 1NF | Atomic values, no repeating groups | Multi-valued cells |
| 2NF | No partial dependency on composite key | Redundancy from partial keys |
| 3NF | No transitive dependency | Non-key deriving non-key |

### 9. What is BCNF and how does it differ from 3NF?

Boyce-Codd Normal Form (BCNF) is a stricter version of 3NF: for every non-trivial functional dependency X → Y, X must be a superkey. 3NF allows a non-key attribute to determine part of a candidate key in some edge cases, while BCNF closes that loophole. Most 3NF tables are already in BCNF; the difference only appears when a table has multiple overlapping candidate keys.

### 10. What is denormalization and when is it appropriate?

Denormalization deliberately introduces redundancy (duplicated columns, precomputed aggregates, or merged tables) to reduce expensive joins and speed up reads. It is appropriate for read-heavy, latency-sensitive workloads such as reporting dashboards or caches. The cost is more complex writes and the risk of inconsistent copies, which must be managed with triggers, application logic, or materialized views.

### 11. What are DDL, DML, DCL, and TCL?

These are categories of SQL statements grouped by purpose. DDL defines schema, DML manipulates data, DCL manages permissions, and TCL controls transactions.

| Category | Meaning | Examples |
|---|---|---|
| DDL | Data Definition | CREATE, ALTER, DROP, TRUNCATE |
| DML | Data Manipulation | SELECT, INSERT, UPDATE, DELETE |
| DCL | Data Control | GRANT, REVOKE |
| TCL | Transaction Control | COMMIT, ROLLBACK, SAVEPOINT |

### 12. What is the difference between DELETE, TRUNCATE, and DROP?

DELETE removes rows one at a time and can be filtered with WHERE and rolled back; TRUNCATE quickly empties an entire table; DROP removes the table definition entirely.

| Aspect | DELETE | TRUNCATE | DROP |
|---|---|---|---|
| Type | DML | DDL | DDL |
| WHERE filter | Yes | No | No |
| Speed on full table | Slow | Fast | Fast |
| Resets identity/sequence | No | Optional (RESTART IDENTITY) | N/A |
| Removes table structure | No | No | Yes |
| Fires row triggers | Yes | No | No |

### 13. In PostgreSQL, can TRUNCATE be rolled back?

Yes. Unlike some databases, PostgreSQL's TRUNCATE is transactional and MVCC-safe, so it can be rolled back if executed inside a transaction that is not committed. However, it still takes an `ACCESS EXCLUSIVE` lock and does not fire per-row triggers. It also reclaims disk space immediately rather than leaving dead tuples like DELETE does.

### 14. What are the basic clauses of a SELECT statement and their logical order?

A SELECT combines projection (columns), a source (FROM/JOIN), filtering (WHERE), grouping (GROUP BY), group filtering (HAVING), ordering (ORDER BY), and row limiting (LIMIT/OFFSET). The logical evaluation order differs from the written order: FROM → WHERE → GROUP BY → HAVING → SELECT → DISTINCT → ORDER BY → LIMIT. Understanding this order explains why column aliases defined in SELECT cannot be used in WHERE but can be used in ORDER BY.

### 15. What is the difference between WHERE and HAVING?

WHERE filters individual rows before grouping and cannot reference aggregate functions, while HAVING filters groups after aggregation and can use aggregates.

| Aspect | WHERE | HAVING |
|---|---|---|
| Applied | Before GROUP BY | After GROUP BY |
| Operates on | Individual rows | Aggregated groups |
| Can use aggregates | No | Yes |
| Typical use | Row filtering | Filter on COUNT/SUM/etc. |

```sql
SELECT turf_id, COUNT(*) AS c
FROM bookings
WHERE status = 'CONFIRMED'
GROUP BY turf_id
HAVING COUNT(*) > 10;
```

### 16. What is the difference between an INNER JOIN and an OUTER JOIN?

An INNER JOIN returns only rows that have matching values in both tables, dropping unmatched rows. An OUTER JOIN (LEFT, RIGHT, or FULL) preserves unmatched rows from one or both sides, filling missing columns with NULL. Choose INNER when you require the relationship to exist and OUTER when you must keep rows even without a match.

### 17. Explain LEFT JOIN, RIGHT JOIN, and FULL OUTER JOIN.

A LEFT JOIN keeps all rows from the left table plus matches from the right (NULLs where no match). A RIGHT JOIN does the mirror image, keeping all right rows. A FULL OUTER JOIN keeps all rows from both tables, matching where possible and using NULLs elsewhere.

```sql
SELECT t.name, b.id
FROM turfs t
LEFT JOIN bookings b ON b.turf_id = t.id;
```

### 18. What is a CROSS JOIN?

A CROSS JOIN produces the Cartesian product of two tables: every row of the first is combined with every row of the second, yielding `n × m` rows. It has no join condition. It is useful for generating combinations (e.g., every turf × every time slot) but can be dangerous if used accidentally, producing huge result sets.

### 19. What is a SELF JOIN?

A self join is a join of a table to itself, using table aliases to treat it as two separate copies. It is typically used to model hierarchies or compare rows within the same table, such as finding an employee's manager or pairing overlapping bookings.

```sql
SELECT e.name AS emp, m.name AS manager
FROM employees e
JOIN employees m ON e.manager_id = m.id;
```

### 20. What is the difference between an anti-join and a semi-join?

A semi-join returns rows from the left table that have at least one match on the right, without duplicating them (commonly written with `EXISTS` or `IN`). An anti-join returns rows from the left table that have no match on the right (commonly written with `NOT EXISTS`). The optimizer often implements these more efficiently than a full join followed by DISTINCT or filtering.

### 21. What do the aggregate functions COUNT, SUM, AVG, MIN, and MAX do with NULLs?

Aggregate functions except `COUNT(*)` ignore NULL values. `COUNT(*)` counts all rows including those with NULLs, while `COUNT(column)` counts only non-NULL values of that column. AVG divides the sum of non-NULL values by the count of non-NULL values, so NULLs do not skew the average toward zero.

### 22. What is the difference between COUNT(*), COUNT(1), and COUNT(column)?

`COUNT(*)` and `COUNT(1)` both count all rows and are equivalent in PostgreSQL (the planner treats them the same). `COUNT(column)` counts only rows where that column is not NULL. There is no performance benefit to `COUNT(1)` over `COUNT(*)`; use `COUNT(*)` for clarity.

### 23. What is GROUP BY and can you group by multiple columns?

GROUP BY collapses rows that share the same values in the grouping columns into a single row per group, over which aggregates are computed. You can group by multiple columns to form composite groups (e.g., by turf and by date). Every non-aggregated column in the SELECT list must appear in GROUP BY (or be functionally dependent on the primary key in PostgreSQL).

### 24. What are GROUPING SETS, ROLLUP, and CUBE?

These extend GROUP BY to compute multiple grouping levels in one query. `ROLLUP` produces hierarchical subtotals and a grand total, `CUBE` produces subtotals for all combinations, and `GROUPING SETS` lets you specify exactly which groupings you want. They avoid running several UNIONed aggregate queries.

```sql
SELECT turf_id, slot_date, COUNT(*)
FROM bookings
GROUP BY ROLLUP (turf_id, slot_date);
```

### 25. What is a subquery?

A subquery is a query nested inside another query, used in SELECT, FROM, WHERE, or HAVING clauses. A scalar subquery returns a single value, a row subquery returns one row, and a table subquery returns a set of rows. Subqueries in FROM are called derived tables and must be aliased.

### 26. What is a correlated subquery and how does it differ from a regular one?

A correlated subquery references columns from the outer query, so it is conceptually re-evaluated for each outer row. A non-correlated subquery is independent and can be evaluated once. Correlated subqueries can be expensive; the planner may rewrite them as joins, but `EXISTS` is often the clearest and most efficient form.

```sql
SELECT t.name
FROM turfs t
WHERE EXISTS (
  SELECT 1 FROM bookings b WHERE b.turf_id = t.id AND b.status = 'ACTIVE'
);
```

### 27. What is the difference between IN, EXISTS, and ANY?

`IN` checks membership against a value list or subquery result; `EXISTS` checks whether a correlated subquery returns any row; `ANY`/`SOME` compares a value against a set using an operator. `EXISTS` short-circuits on the first match and handles NULLs more predictably, whereas `NOT IN` can behave surprisingly if the subquery returns NULLs (it may yield no rows). For anti-joins prefer `NOT EXISTS`.

### 28. What is a CTE (Common Table Expression)?

A CTE, written with the `WITH` clause, defines a named temporary result set that exists only for the duration of a single statement. It improves readability by breaking complex queries into logical building blocks and lets you reference the same subresult multiple times. In modern PostgreSQL, non-recursive CTEs can be inlined by the optimizer unless you use `MATERIALIZED`.

```sql
WITH active AS (
  SELECT turf_id FROM bookings WHERE status = 'ACTIVE'
)
SELECT * FROM active;
```

### 29. What is a recursive CTE and when would you use it?

A recursive CTE (`WITH RECURSIVE`) references itself to iterate over hierarchical or graph-structured data, such as organizational charts, category trees, or bill-of-materials. It has an anchor member (the base case) and a recursive member (referencing the CTE), combined with UNION [ALL]. Recursion stops when the recursive member produces no new rows.

```sql
WITH RECURSIVE subordinates AS (
  SELECT id, manager_id FROM employees WHERE id = 1
  UNION ALL
  SELECT e.id, e.manager_id
  FROM employees e JOIN subordinates s ON e.manager_id = s.id
)
SELECT * FROM subordinates;
```

### 30. In PostgreSQL, are CTEs an optimization fence?

Historically (before v12) CTEs were always materialized, acting as an optimization fence that prevented predicate pushdown. Since PostgreSQL 12, non-recursive, side-effect-free CTEs referenced once are inlined by default, and you can force behavior with `MATERIALIZED` or `NOT MATERIALIZED`. Recursive CTEs and those with data-modifying statements are always materialized.

### 31. What are window functions?

Window functions perform calculations across a set of rows related to the current row (a "window") without collapsing them into a single output row like GROUP BY does. They are written with an `OVER (...)` clause that can define `PARTITION BY` and `ORDER BY`. This lets you compute running totals, rankings, and row-relative comparisons while keeping every row in the result.

### 32. Explain ROW_NUMBER, RANK, and DENSE_RANK.

All three assign a number to rows within a window ordering. `ROW_NUMBER` gives a unique sequential number even for ties, `RANK` gives ties the same rank but leaves gaps afterward, and `DENSE_RANK` gives ties the same rank without gaps.

| Function | Ties | Gaps after ties |
|---|---|---|
| ROW_NUMBER | Distinct numbers | N/A |
| RANK | Same rank | Yes |
| DENSE_RANK | Same rank | No |

```sql
SELECT name, score,
       RANK() OVER (ORDER BY score DESC) AS rnk
FROM players;
```

### 33. What do LAG and LEAD do?

`LAG` accesses a value from a previous row in the window, and `LEAD` accesses a value from a following row, both relative to the current row's ORDER BY. They are ideal for computing differences between consecutive rows, such as day-over-day change. You can specify an offset and a default value for when no such row exists.

```sql
SELECT slot_date, revenue,
       revenue - LAG(revenue) OVER (ORDER BY slot_date) AS delta
FROM daily_revenue;
```

### 34. What does PARTITION BY do in a window function?

`PARTITION BY` divides the rows into independent groups, and the window function restarts its calculation for each partition. It is analogous to GROUP BY but without collapsing rows. For example, `ROW_NUMBER() OVER (PARTITION BY turf_id ORDER BY created_at)` numbers bookings independently within each turf.

### 35. How do you get the top N rows per group?

Use a window function to rank rows within each partition, then filter in an outer query since window functions cannot be used directly in WHERE. `ROW_NUMBER()` gives exactly N rows per group while `RANK()`/`DENSE_RANK()` may return more when ties occur.

```sql
SELECT * FROM (
  SELECT b.*, ROW_NUMBER() OVER (PARTITION BY turf_id ORDER BY created_at DESC) rn
  FROM bookings b
) t
WHERE rn <= 3;
```

### 36. What is the difference between UNION and UNION ALL?

UNION combines the results of two queries and removes duplicate rows, requiring a de-duplication (sort/hash) step. UNION ALL concatenates results and keeps duplicates, so it is faster. Use UNION ALL when you know results are disjoint or duplicates are acceptable.

| Aspect | UNION | UNION ALL |
|---|---|---|
| Duplicates | Removed | Kept |
| Performance | Slower (de-dup) | Faster |
| Use when | Need distinct rows | Duplicates fine / disjoint sets |

### 37. What are INTERSECT and EXCEPT?

INTERSECT returns rows present in both queries, and EXCEPT (called MINUS in some databases) returns rows in the first query that are not in the second. Both remove duplicates by default and require the two queries to have compatible column lists. Add `ALL` (e.g., `INTERSECT ALL`) to retain duplicate multiplicity.

### 38. What requirements must queries meet to use set operations?

The queries combined by UNION/INTERSECT/EXCEPT must have the same number of columns, and corresponding columns must have compatible (implicitly castable) data types. Column names come from the first query. ORDER BY and LIMIT apply to the overall combined result, not each branch, unless the branch is parenthesized.

### 39. What is an index and why does it speed up queries?

An index is an auxiliary data structure that lets the database find rows matching a predicate without scanning the whole table, trading extra storage and slower writes for faster reads. PostgreSQL's default is a B-tree, ideal for equality and range queries on ordered data. Indexes help SELECT/WHERE/JOIN/ORDER BY but must be maintained on every INSERT/UPDATE/DELETE.

### 40. When do indexes hurt rather than help?

Indexes add overhead to writes because each modification must update every relevant index, and they consume disk and cache. On small tables a sequential scan is often faster than an index scan, so the planner may ignore the index. Low-selectivity columns (few distinct values) and heavily updated columns can make indexes counterproductive.

### 41. What is a B-tree index and what is it good for?

A B-tree is a balanced tree structure that keeps keys sorted, giving logarithmic search, insertion, and deletion. It is PostgreSQL's default and supports equality (`=`), range (`<`, `>`, `BETWEEN`), sorting (ORDER BY), and prefix matching. It works for most scalar-column queries but not for full-text search or containment queries on composite types.

### 42. What is a composite (multi-column) index and why does column order matter?

A composite index covers multiple columns in a defined order, and it can be used efficiently only for predicates that match a leading prefix of that order. An index on `(a, b)` helps queries filtering on `a` or on `a AND b`, but not queries filtering on `b` alone. Put the most selective and most frequently filtered leading columns first, and place equality columns before range columns.

### 43. What is a covering index?

A covering index contains all the columns a query needs, so the query can be answered from the index alone without visiting the heap (an "index-only scan"). In PostgreSQL you can use the `INCLUDE` clause to add non-key payload columns to the index. Index-only scans still depend on the visibility map being up to date via VACUUM.

```sql
CREATE INDEX idx_bookings_cover ON bookings (turf_id) INCLUDE (status, created_at);
```

### 44. What is a partial index?

A partial index indexes only the rows that satisfy a WHERE predicate, making it smaller and faster to maintain when queries always target a subset. A common use is indexing only active/open records. It is used by the planner only when the query's predicate is implied by the index's predicate.

```sql
CREATE INDEX idx_active_bookings ON bookings (turf_id)
WHERE status = 'ACTIVE';
```

### 45. What are GIN and GiST indexes?

GIN (Generalized Inverted Index) is optimized for composite values where many keys map to a row, such as JSONB containment, arrays, and full-text search. GiST (Generalized Search Tree) supports extensible indexing for geometric data, ranges, nearest-neighbor searches, and exclusion constraints. Choose GIN for containment/membership lookups and GiST for range/spatial/overlap queries.

| Index | Best for | Example operators |
|---|---|---|
| B-tree | Ordered scalars | `=`, `<`, `>`, BETWEEN |
| GIN | JSONB, arrays, full-text | `@>`, `?`, `@@` |
| GiST | Ranges, geometry, KNN | `&&`, `<->` |

### 46. How would you index a JSONB column for containment queries?

Use a GIN index on the JSONB column so that containment (`@>`) and key-existence (`?`) operators can be accelerated. The default `jsonb_ops` supports more operators, while `jsonb_path_ops` produces a smaller, faster index limited to containment. For queries on a specific key you can instead index an expression like `((data->>'status'))` with a B-tree.

```sql
CREATE INDEX idx_data_gin ON events USING GIN (data jsonb_path_ops);
```

### 47. What is EXPLAIN and how do you read a query plan?

`EXPLAIN` shows the planner's chosen execution plan as a tree of nodes (scans, joins, sorts, aggregates) with estimated cost, row counts, and width, without running the query. You read it inside-out: leaf nodes execute first and feed parents. Costs are in arbitrary units where the first number is startup cost and the second is total cost.

### 48. What is the difference between EXPLAIN and EXPLAIN ANALYZE?

`EXPLAIN` only estimates the plan, whereas `EXPLAIN ANALYZE` actually executes the query and reports real timing, actual row counts, and loops, letting you compare estimates against reality. Large gaps between estimated and actual rows often indicate stale statistics (run ANALYZE) or a correlation the planner cannot model. Because it runs the query, use `EXPLAIN ANALYZE` carefully on writes (wrap in a transaction and roll back).

```sql
EXPLAIN (ANALYZE, BUFFERS) SELECT * FROM bookings WHERE turf_id = 42;
```

### 49. What is the difference between a sequential scan and an index scan?

A sequential scan reads the entire table block by block, which is efficient when a large fraction of rows match or the table is small. An index scan uses an index to locate matching rows, then fetches them from the heap, which wins for selective predicates. A bitmap index scan is an in-between strategy that gathers matching tuple locations from an index, sorts them, and reads heap pages in order.

### 50. What is a transaction and what are the ACID properties?

A transaction is a unit of work that either fully completes or has no effect. ACID stands for Atomicity (all-or-nothing), Consistency (moves the database from one valid state to another respecting constraints), Isolation (concurrent transactions do not corrupt each other), and Durability (committed changes survive crashes). PostgreSQL provides ACID guarantees via write-ahead logging (WAL) and MVCC.

### 51. What are the SQL isolation levels?

The SQL standard defines four levels, from weakest to strongest: READ UNCOMMITTED, READ COMMITTED, REPEATABLE READ, and SERIALIZABLE. Higher levels prevent more concurrency anomalies but can reduce throughput and increase the chance of serialization failures. PostgreSQL's default is READ COMMITTED.

### 52. Which anomalies do isolation levels prevent?

Isolation levels are defined by which read anomalies they disallow: dirty reads, non-repeatable reads, and phantom reads.

| Isolation level | Dirty read | Non-repeatable read | Phantom read |
|---|---|---|---|
| READ UNCOMMITTED | Possible* | Possible | Possible |
| READ COMMITTED | Prevented | Possible | Possible |
| REPEATABLE READ | Prevented | Prevented | Possible* (prevented in PG) |
| SERIALIZABLE | Prevented | Prevented | Prevented |

*In PostgreSQL, READ UNCOMMITTED behaves like READ COMMITTED, and REPEATABLE READ also prevents phantoms via snapshot isolation.

### 53. What is a dirty read, a non-repeatable read, and a phantom read?

A **dirty read** is reading data written by another transaction that has not yet committed (and may roll back). A **non-repeatable read** is when re-reading the same row within a transaction returns different values because another transaction committed an update. A **phantom read** is when re-running the same range query returns new rows inserted by another committed transaction.

### 54. How does PostgreSQL implement REPEATABLE READ?

PostgreSQL implements REPEATABLE READ using snapshot isolation: the transaction sees a consistent snapshot of the database taken at the first query, so it never observes changes committed by others afterward. This also prevents phantom reads, which is stronger than the SQL standard requires. If a write conflict is detected, the transaction fails with a serialization error and must be retried.

### 55. What is MVCC in PostgreSQL?

MVCC (Multi-Version Concurrency Control) lets readers and writers avoid blocking each other by keeping multiple versions of a row. Each row version carries transaction IDs (`xmin`/`xmax`) that determine visibility per snapshot, so a reader sees the version valid for its snapshot while a writer creates a new version. Readers never block writers and writers never block readers, though writers still conflict with writers on the same row.

### 56. What are dead tuples and why is VACUUM needed?

Because MVCC creates new row versions on UPDATE/DELETE, obsolete versions ("dead tuples") remain in the table until cleaned up. VACUUM reclaims that space and makes it reusable, updates the visibility map for index-only scans, and prevents transaction ID wraparound. Autovacuum runs this automatically, but heavy write workloads may need tuning to avoid table/index bloat.

### 57. What is the difference between optimistic and pessimistic locking?

Pessimistic locking acquires locks up front (e.g., `SELECT ... FOR UPDATE`) so other transactions must wait, preventing conflicts but reducing concurrency. Optimistic locking assumes conflicts are rare, does not lock, and instead checks a version column at update time, failing if the row changed. JPA/Hibernate supports both via `@Version` (optimistic) and `LockModeType.PESSIMISTIC_WRITE`.

### 58. What is SELECT ... FOR UPDATE?

`SELECT ... FOR UPDATE` acquires a row-level lock on the selected rows so that other transactions cannot update or delete them until the current transaction ends. It is used to implement pessimistic concurrency, e.g., reserving a slot before booking. Variants include `FOR NO KEY UPDATE`, `FOR SHARE`, and options like `NOWAIT` and `SKIP LOCKED` for queue-style processing.

### 59. What is a deadlock and how does PostgreSQL handle it?

A deadlock occurs when two or more transactions each hold a lock the other needs, creating a cycle where none can proceed. PostgreSQL runs a deadlock detector that periodically checks for such cycles and aborts one transaction with a `deadlock detected` error, allowing the others to continue. To minimize deadlocks, acquire locks in a consistent order across the application and keep transactions short.

### 60. What is a CHECK constraint?

A CHECK constraint enforces a boolean condition on column values, rejecting rows that violate it. It is used for domain rules such as non-negative amounts or valid status values. The condition is evaluated on INSERT and UPDATE and can reference multiple columns of the same row.

```sql
ALTER TABLE bookings
ADD CONSTRAINT chk_amount_positive CHECK (amount >= 0);
```

### 61. What is a NOT NULL constraint and how does it differ from a CHECK?

A NOT NULL constraint guarantees a column always has a value, rejecting NULLs. It is functionally similar to `CHECK (col IS NOT NULL)` but is a distinct, more efficient constraint type that the planner and catalog treat specially. NOT NULL is one of the most important constraints for data quality and enables certain optimizations.

### 62. What ON DELETE actions are available for foreign keys?

Foreign keys can specify what happens to child rows when a referenced parent row is deleted (or updated). The main options are CASCADE, SET NULL, SET DEFAULT, RESTRICT, and NO ACTION.

| Action | Effect on child rows |
|---|---|
| CASCADE | Delete/update child rows too |
| SET NULL | Set FK column to NULL |
| SET DEFAULT | Set FK to column default |
| RESTRICT | Prevent parent delete immediately |
| NO ACTION | Prevent, checked at end of statement |

### 63. What is the difference between RESTRICT and NO ACTION?

Both prevent deleting a parent row that still has children, but they differ in timing. RESTRICT checks the constraint immediately and cannot be deferred, while NO ACTION (the default) checks at the end of the statement and can be deferred if the constraint is `DEFERRABLE`. Deferral lets you temporarily violate the constraint mid-transaction as long as it holds at commit.

### 64. What is SERIAL vs BIGSERIAL vs IDENTITY?

`SERIAL`/`BIGSERIAL` are historical shortcuts that create an integer/bigint column backed by an auto-incrementing sequence. Modern PostgreSQL prefers the SQL-standard `GENERATED ... AS IDENTITY`, which is cleaner, has clearer ownership semantics, and better protects against manual inserts. Use `BIGINT GENERATED ALWAYS AS IDENTITY` for new primary keys to avoid running out of range.

### 65. When should you use TIMESTAMPTZ vs TIMESTAMP?

`TIMESTAMPTZ` stores an instant in UTC and converts to/from the session time zone on I/O, making it correct for absolute points in time across zones. `TIMESTAMP` (without time zone) stores a wall-clock value with no zone context and can be ambiguous. For almost all real-world event/audit timestamps, prefer `TIMESTAMPTZ`.

### 66. What is JSONB and how does it differ from JSON?

`JSON` stores the exact text of a JSON document, preserving whitespace and key order, and reparses on each access. `JSONB` stores a decomposed binary form that is faster to query, supports indexing (GIN) and containment operators, but does not preserve formatting or duplicate keys. Use JSONB for querying and indexing; use JSON only when you must retain the exact original text.

### 67. How do array types work in PostgreSQL?

PostgreSQL supports arrays of any base type as first-class column types, with operators for containment (`@>`), overlap (`&&`), and element access. Arrays are useful for small, bounded lists (e.g., tags) but can complicate normalization if overused. They can be indexed with GIN for membership queries.

```sql
CREATE TABLE turfs (id BIGINT, tags TEXT[]);
SELECT * FROM turfs WHERE tags @> ARRAY['5aside'];
```

### 68. What is the ENUM type and what are its trade-offs?

An ENUM is a user-defined type with a fixed, ordered set of allowed string values, enforcing a domain at the type level. It is compact and readable but changing the set requires `ALTER TYPE ... ADD VALUE`, and you cannot easily remove or reorder values. A common alternative is a lookup table with a foreign key or a CHECK constraint for more flexibility.

### 69. Why use UUID as a key and what are the downsides?

UUIDs are globally unique identifiers useful when IDs must be generated by clients or across distributed systems without coordination, and they avoid exposing sequential counts. The downsides are larger size (16 bytes vs 8 for bigint) and, for random UUIDv4, poor index locality causing page splits and cache misses. Time-ordered variants (UUIDv7) or `bigint` identities are often better for insert-heavy primary keys.

### 70. What are generated columns?

A generated column's value is computed from other columns in the same row by an expression rather than being written directly. PostgreSQL supports `STORED` generated columns (persisted on disk and updated on write). They are useful for derived values you want to index or query consistently, like a normalized search key.

```sql
ALTER TABLE users
ADD COLUMN full_name TEXT GENERATED ALWAYS AS (first_name || ' ' || last_name) STORED;
```

### 71. How can a partial unique index prevent double-booking?

A partial unique index enforces uniqueness only over rows meeting a condition, which is perfect for allowing many cancelled/expired records but only one active reservation per slot. Because inactive rows are excluded, previous cancellations do not block re-reservation. This pushes a critical business rule into the database where it cannot be bypassed by concurrent requests.

```sql
CREATE UNIQUE INDEX uq_slot_res_active
ON slot_reservations (turf_id, slot_date, slot_index)
WHERE status = 'ACTIVE';
```

### 72. What is a sequence and how is it different from an identity column?

A sequence is a special object that generates monotonic numeric values, typically used to supply default IDs. An identity/serial column is a sequence attached to a column with ownership and default wiring managed for you. Sequences are non-transactional for the value generation (gaps can occur on rollback) which is expected and acceptable for surrogate keys.

### 73. What is an upsert and how do you do it in PostgreSQL?

An upsert inserts a row, or updates it if a conflicting key already exists, in a single atomic statement. PostgreSQL implements this with `INSERT ... ON CONFLICT`, specifying the conflict target (a unique constraint/index) and either `DO NOTHING` or `DO UPDATE`. Use `EXCLUDED` to reference the values that were proposed for insertion.

```sql
INSERT INTO turf_stats (turf_id, bookings)
VALUES (42, 1)
ON CONFLICT (turf_id)
DO UPDATE SET bookings = turf_stats.bookings + EXCLUDED.bookings;
```

### 74. Can ON CONFLICT target a partial unique index?

Yes. You can specify the same predicate as the partial index to use it as the conflict arbiter, e.g., `ON CONFLICT (turf_id, slot_date, slot_index) WHERE status = 'ACTIVE'`. This lets an upsert respect a partial unique constraint like the active-reservation rule. The inference predicate must match the index's predicate for PostgreSQL to choose it.

### 75. What is a view and what are its benefits?

A view is a stored named query that behaves like a virtual table; it does not store data but runs its defining query when referenced. Views simplify complex queries, provide an abstraction/security layer (exposing only certain columns), and centralize logic. Simple views are automatically updatable, while complex ones may need `INSTEAD OF` triggers to support writes.

### 76. What is a materialized view and how does it differ from a view?

A materialized view stores the result of its query physically, so reads are fast but data can be stale until refreshed. A regular view always reflects current data because it re-executes on access.

| Aspect | View | Materialized View |
|---|---|---|
| Stores data | No | Yes |
| Freshness | Always current | Stale until refreshed |
| Read speed | Depends on query | Fast (precomputed) |
| Refresh | N/A | REFRESH MATERIALIZED VIEW |

Use `REFRESH MATERIALIZED VIEW CONCURRENTLY` to refresh without locking readers (requires a unique index).

### 77. What is the difference between a stored procedure and a function in PostgreSQL?

Functions (`CREATE FUNCTION`) return a value and are called within a query/expression; they run inside the calling transaction and cannot manage transactions themselves. Procedures (`CREATE PROCEDURE`, since PG 11) are invoked with `CALL`, do not return a value the same way, and can issue `COMMIT`/`ROLLBACK` to control transactions internally. Choose a procedure when you need transaction control (e.g., batch processing in chunks).

### 78. What is a trigger and when should you use one?

A trigger is a function automatically executed in response to INSERT, UPDATE, DELETE, or TRUNCATE on a table, firing BEFORE, AFTER, or INSTEAD OF the event. Triggers are useful for auditing, maintaining derived/denormalized data, and enforcing complex invariants. Use them judiciously, as hidden logic in triggers can make behavior hard to trace and can hurt bulk-operation performance.

### 79. What is the difference between a BEFORE and an AFTER trigger?

A BEFORE trigger runs before the row change is applied and can modify the NEW row or cancel the operation by returning NULL, making it ideal for validation and normalization. An AFTER trigger runs once the change is committed to the table state, so it is used for actions that depend on the final row, such as writing audit logs or updating other tables. AFTER triggers cannot change the row being modified.

### 80. What is the difference between LIMIT/OFFSET and keyset pagination?

OFFSET pagination skips a number of rows, which becomes slower as the offset grows because the database must scan and discard all skipped rows and can produce inconsistent pages when data changes. Keyset (cursor) pagination uses a WHERE clause on the last seen sorted key, giving stable, index-friendly O(1)-per-page performance.

| Aspect | LIMIT/OFFSET | Keyset |
|---|---|---|
| Deep-page performance | Degrades | Consistent |
| Stability with inserts | Can shift/duplicate | Stable |
| Random page access | Easy | Hard (sequential) |
| Index usage | Partial | Excellent |

### 81. Show a keyset pagination query.

Keyset pagination filters rows after the last row of the previous page based on a stable, unique ordering key. It relies on an index on the ordering columns for speed.

```sql
SELECT id, created_at
FROM bookings
WHERE (created_at, id) < ('2026-01-01 10:00', 5000)
ORDER BY created_at DESC, id DESC
LIMIT 20;
```

### 82. What is the N+1 query problem at the SQL level?

The N+1 problem occurs when an application runs one query to fetch N parent rows and then one additional query per parent to fetch related child rows, resulting in N+1 round trips. It causes severe latency under load even if each query is fast. The fix is to fetch related data in a single query using a JOIN, or a small number of `IN`-list queries, instead of per-row lookups.

### 83. How does N+1 relate to Spring Data JPA / Hibernate, and how do you fix it?

With lazy associations, iterating over a collection of entities and accessing a lazy relation triggers a separate SELECT per entity, reproducing N+1. Fix it with a `JOIN FETCH` in JPQL, an entity graph (`@EntityGraph`), or batch fetching (`hibernate.default_batch_fetch_size`) to consolidate child loads. Prefer fetching exactly what you need to avoid the opposite problem of over-fetching huge joins.

### 84. What is query performance tuning at the SQL level in a nutshell?

Tuning starts with measuring using `EXPLAIN (ANALYZE, BUFFERS)` to find the slow node, then addressing the root cause: add or fix indexes, rewrite the query to be sargable, update statistics with ANALYZE, or reduce returned data. Ensure predicates can use indexes (avoid wrapping indexed columns in functions), reduce row counts early, and avoid unnecessary sorts and DISTINCT. Also consider schema changes like partitioning for very large tables.

### 85. What makes a query predicate "sargable"?

A sargable (Search ARGument able) predicate can use an index because the indexed column is compared directly rather than inside a function or expression. For example `WHERE created_at >= '2026-01-01'` is sargable, but `WHERE date(created_at) = '2026-01-01'` is not (unless you create an expression index). Rewrite predicates to isolate the raw column, or add an expression/functional index when the transformation is required.

### 86. What is connection pooling and why is it important?

Opening a new database connection is expensive (TCP setup, authentication, backend process fork in PostgreSQL), so a connection pool keeps a set of reusable connections that applications borrow and return. This dramatically reduces latency and protects the database from being overwhelmed by too many connections. In the Java stack, HikariCP is the common pool; for high connection counts a server-side pooler like PgBouncer helps.

### 87. Why does PostgreSQL specifically need careful connection management?

PostgreSQL uses one OS process per connection, so each connection carries real memory and scheduling overhead, and thousands of connections can exhaust resources. A right-sized pool (often far smaller than you'd expect, roughly proportional to CPU cores plus effective spindles) usually outperforms a huge one. PgBouncer in transaction-pooling mode multiplexes many client connections onto few server connections.

### 88. What is the difference between clustered and non-clustered indexes conceptually, and where does PostgreSQL stand?

A clustered index determines the physical order of rows on disk (the table is stored in index order), so there can be only one; a non-clustered index is a separate structure pointing to rows.

| Aspect | Clustered | Non-clustered |
|---|---|---|
| Row storage order | Defines physical order | Independent |
| Count per table | One | Many |
| Extra lookup | None (data in leaf) | Points to heap row |

PostgreSQL has no permanently clustered indexes; all indexes are secondary (heap-based). The `CLUSTER` command physically reorders a table by an index once, but new writes are not kept in that order.

### 89. What is a HOT update in PostgreSQL?

A Heap-Only Tuple (HOT) update occurs when an UPDATE changes only non-indexed columns and the new row version fits on the same page, letting PostgreSQL avoid updating indexes and chain the versions within the page. This reduces index bloat and write amplification. Keeping some free space per page (`fillfactor`) and avoiding indexing frequently updated columns increases HOT-update opportunities.

### 90. What is the visibility map and how does it enable index-only scans?

The visibility map tracks which heap pages contain only tuples visible to all transactions. During an index-only scan, if the index has the needed columns and the page is marked all-visible, PostgreSQL can skip the heap fetch entirely and answer from the index. VACUUM maintains the visibility map, so index-only scans depend on tables being adequately vacuumed.

### 91. What are transaction savepoints?

A savepoint marks a point within a transaction to which you can later `ROLLBACK TO`, undoing part of the work without aborting the whole transaction. This enables nested error handling, such as retrying or skipping a failed sub-operation while keeping earlier successful work. In PostgreSQL a caught exception inside a PL/pgSQL block implicitly uses a savepoint.

### 92. What is the difference between COMMIT and ROLLBACK, and what is autocommit?

COMMIT makes all changes in the transaction permanent and visible to others; ROLLBACK discards them. Autocommit mode (the default in many clients) wraps each individual statement in its own transaction that commits immediately. To group statements atomically you begin an explicit transaction (`BEGIN ... COMMIT`) so autocommit does not commit each one separately.

### 93. What is Flyway and how does it manage schema migrations?

Flyway is a database migration tool that applies versioned SQL (or Java) scripts in order and records them in a history table (`flyway_schema_history`), giving you reproducible, version-controlled schema evolution. On startup it compares applied migrations to available scripts and runs any pending ones. This ensures every environment converges to the same schema state.

### 94. What is the difference between versioned and repeatable Flyway migrations?

Versioned migrations (prefix `V`) run once, in order, and are recorded with a checksum; they are for schema changes like creating tables. Repeatable migrations (prefix `R`) have no version and are re-applied whenever their checksum changes, ideal for views, functions, and stored procedures.

| Aspect | Versioned (V) | Repeatable (R) |
|---|---|---|
| Prefix | V | R |
| Runs | Once, ordered | Whenever checksum changes |
| Ordering | By version number | After all versioned, by name |
| Use for | Tables, columns, data | Views, functions, procs |

### 95. What does it mean that applied Flyway migrations are immutable?

Once a versioned migration has been applied, its file must not be edited, because Flyway stores a checksum and will fail validation if the content changes. To alter something you ship a new migration with a higher version rather than modifying history. This immutability guarantees that the sequence that built production can be replayed identically elsewhere.

### 96. What is a Flyway baseline?

Baselining tells Flyway to treat an existing, non-empty database as being at a certain version, so it does not try to run earlier migrations against a schema that already exists. It is used when introducing Flyway to a legacy database. Migrations numbered above the baseline version are then applied normally going forward.

### 97. How do Flyway and Hibernate's ddl-auto relate, and which should own the schema?

Hibernate's `ddl-auto` can create/update tables from entity mappings, but it is unpredictable for production and can silently make destructive or incomplete changes. In a Flyway-managed project, Flyway owns the schema and `ddl-auto` should be set to `validate` (or `none`) so Hibernate only verifies that entities match the migrated schema. This keeps schema changes explicit, reviewed, and reproducible.

### 98. How should you handle a failed migration and zero-downtime schema changes?

A failed versioned migration leaves the history in a failed state (or partially applied if not in a transaction); you fix the script/data and re-run, or use `flyway repair` to clean up the history entry for a fixed migration. For zero-downtime changes, use expand-and-contract: add new nullable columns/tables first, deploy code that writes both, backfill, then drop old structures in a later migration. Avoid long-locking operations (build indexes with `CREATE INDEX CONCURRENTLY`, add columns without volatile defaults on huge tables).

### 99. How do you enforce a business invariant like "one active reservation per slot" reliably under concurrency?

Rely on the database rather than application checks, because a read-then-insert pattern is racy under concurrency. A partial unique index (`... WHERE status = 'ACTIVE'`) guarantees at most one active reservation per slot even when two requests arrive simultaneously, causing one to fail with a unique-violation. Combine it with `INSERT ... ON CONFLICT` or catch the constraint error to return a clean "slot taken" response.

```sql
CREATE UNIQUE INDEX uq_slot_res_active
ON slot_reservations (turf_id, slot_date, slot_index)
WHERE status = 'ACTIVE';
```

### 100. What are general best practices for schema and query design in a PostgreSQL + JPA + Flyway stack?

Model with surrogate `bigint` identity primary keys, enforce integrity with NOT NULL/FK/CHECK/unique (including partial unique) constraints, and store instants as `TIMESTAMPTZ`. Own schema evolution with immutable, versioned Flyway migrations while Hibernate runs in `validate` mode, and index deliberately based on `EXPLAIN ANALYZE` evidence rather than guesswork. Keep transactions short, size the connection pool conservatively, avoid N+1 with fetch joins/entity graphs, and prefer keyset pagination for large, frequently paged datasets.
