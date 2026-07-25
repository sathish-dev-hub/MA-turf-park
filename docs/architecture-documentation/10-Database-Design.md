# 10 — Database Design

> **Scope:** The `backend/` Spring Boot service of **MA Turf Park**.
> **Source of truth:** Flyway migrations `backend/src/main/resources/db/migration/V1..V25.sql` plus the JPA `@Entity` classes in `backend/src/main/java/in/maturfpark/domain/entity/`.
> **Database:** PostgreSQL (the schema uses Postgres-only features — `BIGSERIAL`, `JSONB`, `TIMESTAMPTZ`, `BYTEA`, a **partial unique index**, and regex `CHECK` constraints).
> **Schema management:** Flyway (versioned migrations). Hibernate runs with `ddl-auto: validate` — it **never** creates or alters tables; it only validates that entities match the Flyway-built schema.

---

## 1. How the schema is built and validated

There are two independent descriptions of the schema, and they are kept in agreement deliberately:

| Layer | Artifact | Responsibility |
|-------|----------|----------------|
| Physical schema | Flyway `V*.sql` scripts | Actually creates tables, columns, keys, indexes, constraints in Postgres |
| Object model | `@Entity` classes | Maps Java objects to those tables; Hibernate `validate` checks the mapping at startup |

Because `spring.jpa.hibernate.ddl-auto=validate`, the migrations are authoritative. If an entity and a migration disagree, the application fails to start — a safety net that keeps this document's two sources consistent.

A notable design decision: **entities model foreign keys as plain scalar columns (`Long turfId`, `Long customerId`, …), not as JPA relationship associations** (`@ManyToOne`, `@OneToMany`). The only association-style mapping in the whole model is `Event.displayLocations`, an `@ElementCollection`. The consequences of this "FK-as-ID" style are discussed in §5 and in `11-Database-Queries.md`.

---

## 2. Table catalogue

19 physical tables exist (the seed migration `V14` inserts data only; it creates nothing). `event_display_locations` is a collection table created by `V22` and mapped by `Event.@ElementCollection`.

| # | Table | Entity | Created / altered by | Purpose |
|---|-------|--------|----------------------|---------|
| 1 | `turfs` | `Turf` | V1 | The bookable arenas (Football 5s/7s, Cricket Box) |
| 2 | `turf_images` | `TurfImage` | V2 | Gallery images per turf |
| 3 | `arena_settings` | `ArenaSettings` | V3, V14 | Singleton site/business settings |
| 4 | `pricing_rules` | `PricingRule` | V4 | Weekday/weekend/date-override hourly rates |
| 5 | `admin_users` | `AdminUser` | V5 | Back-office logins |
| 6 | `bookings` | `Booking` | V6, V18, V19 | Customer bookings |
| 7 | `slot_reservations` | `SlotReservation` | V7 | The anti-double-booking ledger |
| 8 | `slot_blocks` | `SlotBlock` | V8, V21 | Admin/maintenance slot holds |
| 9 | `booking_status_history` | `BookingStatusHistory` | V9 | Audit trail of booking status changes |
| 10 | `notification_logs` | `NotificationLog` | V10 | WhatsApp message log |
| 11 | `contact_inquiries` | `ContactInquiry` | V11 | "Contact us" form submissions |
| 12 | `audit_logs` | `AuditLog` | V12 | Admin action audit trail (JSONB payload) |
| 13 | `facilities` | `Facility` | V13 | Amenity list shown on the site |
| 14 | `users` | `User` | V15, V17, V24 | Customer accounts |
| 15 | `otp_verifications` | `OtpVerification` | V16, V25 | WhatsApp OTPs (hashed) |
| 16 | `media_assets` | `MediaAsset` | V20 | Binary images stored as BYTEA |
| 17 | `events` | `Event` | V22 | Tournaments / events |
| 18 | `event_display_locations` | `Event.displayLocations` (`@ElementCollection`) | V22 | Where a published event appears |
| 19 | `gallery_images` | `GalleryImage` | V23 | Public gallery entries |

---

## 3. Detailed table definitions

Legend: **PK** = primary key, **FK** = foreign key, **UQ** = unique, **CK** = check, **IDX** = index.

### 3.1 `turfs`  (V1)
| Column | Type | Constraints | Notes |
|--------|------|-------------|-------|
| id | BIGSERIAL | **PK** | Identity |
| slug | VARCHAR(64) | NOT NULL, **UQ** `uq_turfs_slug` | URL key, e.g. `football-5s` |
| name | VARCHAR(120) | NOT NULL | |
| sport | VARCHAR(40) | NOT NULL | Football / Cricket |
| tagline | VARCHAR(200) | | |
| description | TEXT | | |
| highlights | JSONB | | Mapped to `List<String>` via `@JdbcTypeCode(SqlTypes.JSON)` |
| capacity | VARCHAR(40) | | |
| size | VARCHAR(40) | | |
| surface | VARCHAR(60) | | |
| rating | NUMERIC(2,1) | NOT NULL DEFAULT 0 | |
| review_count | INTEGER | NOT NULL DEFAULT 0 | |
| accent_class | VARCHAR(80) | | UI theming token |
| hero_image_url | VARCHAR(500) | | |
| sort_order | INTEGER | NOT NULL DEFAULT 0 | |
| active | BOOLEAN | NOT NULL DEFAULT TRUE | Soft enable/disable |
| created_at | TIMESTAMPTZ | NOT NULL DEFAULT now() | |
| updated_at | TIMESTAMPTZ | NOT NULL DEFAULT now() | |

- **IDX** `idx_turfs_active_sort (active, sort_order)` — powers the "list active turfs ordered" query.

### 3.2 `turf_images`  (V2)
| Column | Type | Constraints |
|--------|------|-------------|
| id | BIGSERIAL | **PK** |
| turf_id | BIGINT | NOT NULL, **FK** → `turfs(id)` **ON DELETE CASCADE** (`fk_turf_images_turf`) |
| image_url | VARCHAR(500) | NOT NULL |
| alt_text | VARCHAR(200) | |
| sort_order | INTEGER | NOT NULL DEFAULT 0 |
| is_hero | BOOLEAN | NOT NULL DEFAULT FALSE |

- **IDX** `idx_turf_images_turf (turf_id, sort_order)`.

### 3.3 `arena_settings`  (V3, seeded V14)
Singleton table — enforced by a check constraint.

| Column | Type | Constraints |
|--------|------|-------------|
| id | SMALLINT | **PK** DEFAULT 1, **CK** `ck_arena_settings_singleton (id = 1)` |
| arena_name | VARCHAR(120) | NOT NULL DEFAULT 'MA Turf Park' |
| whatsapp_number | VARCHAR(15) | NOT NULL DEFAULT '918524940394' |
| contact_phone_primary | VARCHAR(15) | |
| contact_phone_secondary | VARCHAR(15) | |
| contact_email | VARCHAR(120) | |
| address_line | TEXT | |
| open_slot_index | SMALLINT | NOT NULL DEFAULT 0 |
| close_slot_index | SMALLINT | NOT NULL DEFAULT 15 |
| max_booking_hours | SMALLINT | NOT NULL DEFAULT 4 |
| booking_window_days | SMALLINT | NOT NULL DEFAULT 7 |
| timezone | VARCHAR(40) | NOT NULL DEFAULT 'Asia/Kolkata' |
| currency | VARCHAR(3) | NOT NULL DEFAULT 'INR' |

### 3.4 `pricing_rules`  (V4, seeded V14)
| Column | Type | Constraints |
|--------|------|-------------|
| id | BIGSERIAL | **PK** |
| turf_id | BIGINT | **FK** → `turfs(id)` **ON DELETE CASCADE** (`fk_pricing_rules_turf`); **nullable** = global rule |
| rule_type | VARCHAR(20) | NOT NULL, **CK** `IN ('WEEKDAY','WEEKEND','DATE_OVERRIDE')` |
| effective_date | DATE | Used by `DATE_OVERRIDE` |
| hourly_rate | NUMERIC(10,2) | NOT NULL |
| active | BOOLEAN | NOT NULL DEFAULT TRUE |
| priority | INTEGER | NOT NULL DEFAULT 0 |

- **IDX** `idx_pricing_rules_lookup (active, turf_id, rule_type, effective_date)`.
- A `NULL` `turf_id` means the rule applies to **all** turfs (the seed inserts global WEEKDAY 800 / WEEKEND 1000).

### 3.5 `admin_users`  (V5)
| Column | Type | Constraints |
|--------|------|-------------|
| id | BIGSERIAL | **PK** |
| username | VARCHAR(60) | NOT NULL, **UQ** `uq_admin_users_username` |
| password_hash | VARCHAR(255) | NOT NULL (BCrypt) |
| full_name | VARCHAR(120) | NOT NULL |
| role | VARCHAR(20) | NOT NULL, **CK** `IN ('SUPER_ADMIN','OPERATOR')` |
| active | BOOLEAN | NOT NULL DEFAULT TRUE |
| last_login_at | TIMESTAMPTZ | |
| created_at | TIMESTAMPTZ | NOT NULL DEFAULT now() |

### 3.6 `bookings`  (V6; V18 widens status; V19 adds customer FK)
| Column | Type | Constraints |
|--------|------|-------------|
| id | BIGSERIAL | **PK** |
| booking_code | VARCHAR(12) | NOT NULL, **UQ** `uq_bookings_code` |
| turf_id | BIGINT | NOT NULL, **FK** → `turfs(id)` (`fk_bookings_turf`) |
| customer_id | BIGINT | **FK** → `users(id)` (`fk_bookings_customer`, added V19); nullable = guest booking |
| customer_name | VARCHAR(120) | NOT NULL |
| customer_mobile | VARCHAR(10) | NOT NULL |
| booking_date | DATE | NOT NULL |
| start_slot_index | SMALLINT | NOT NULL, **CK** `BETWEEN 0 AND 15` |
| duration_hours | SMALLINT | NOT NULL, **CK** `BETWEEN 1 AND 4` |
| hourly_rate | NUMERIC(10,2) | NOT NULL |
| total_amount | NUMERIC(10,2) | NOT NULL |
| status | VARCHAR(20) | NOT NULL DEFAULT 'PENDING', **CK** `IN ('PENDING','CONFIRMED','REJECTED','CANCELLED')` (widened in V18) |
| payment_status | VARCHAR(20) | NOT NULL DEFAULT 'UNPAID', **CK** `IN ('UNPAID','PAID','REFUNDED')` |
| notes | TEXT | |
| source | VARCHAR(20) | NOT NULL DEFAULT 'WEB', **CK** `IN ('WEB','ADMIN','WHATSAPP')` |
| created_at | TIMESTAMPTZ | NOT NULL DEFAULT now() |
| updated_at | TIMESTAMPTZ | NOT NULL DEFAULT now() |
| cancelled_at | TIMESTAMPTZ | |
| version | INTEGER | NOT NULL DEFAULT 0 — **optimistic-lock token**, mapped by `@Version` |

- **IDX** `idx_bookings_date_status (booking_date, status)`, `idx_bookings_turf_date (turf_id, booking_date)`, `idx_bookings_mobile (customer_mobile)`.

### 3.7 `slot_reservations`  (V7) — the concurrency backbone
| Column | Type | Constraints |
|--------|------|-------------|
| id | BIGSERIAL | **PK** |
| turf_id | BIGINT | NOT NULL, **FK** → `turfs(id)` (`fk_slot_res_turf`) |
| slot_date | DATE | NOT NULL |
| slot_index | SMALLINT | NOT NULL, **CK** `BETWEEN 0 AND 15` |
| source_type | VARCHAR(20) | NOT NULL, **CK** `IN ('BOOKING','MANUAL_BLOCK','TOURNAMENT')` |
| source_id | BIGINT | NOT NULL — id of the originating booking/block/event |
| status | VARCHAR(20) | NOT NULL DEFAULT 'ACTIVE', **CK** `IN ('ACTIVE','RELEASED')` |
| created_at | TIMESTAMPTZ | NOT NULL DEFAULT now() |

- **Partial unique index** `uq_slot_res_active (turf_id, slot_date, slot_index) WHERE status = 'ACTIVE'` — this is the database-level guarantee of **no double-booking**: at most one *active* reservation may exist per turf/date/slot, while any number of `RELEASED` rows may pile up.
- **IDX** `idx_slot_res_turf_date (turf_id, slot_date, status)`, `idx_slot_res_source (source_type, source_id)`.

### 3.8 `slot_blocks`  (V8; V21 adds `custom_reason`)
| Column | Type | Constraints |
|--------|------|-------------|
| id | BIGSERIAL | **PK** |
| turf_id | BIGINT | NOT NULL, **FK** → `turfs(id)` (`fk_slot_blocks_turf`) |
| block_date | DATE | NOT NULL |
| start_slot_index | SMALLINT | NOT NULL, **CK** `BETWEEN 0 AND 15` |
| duration_hours | SMALLINT | NOT NULL, **CK** `BETWEEN 1 AND 4` |
| reason | VARCHAR(200) | NOT NULL — fixed category |
| custom_reason | VARCHAR(200) | free text when category = "Other" (V21) |
| notes | TEXT | |
| created_by | BIGINT | **FK** → `admin_users(id)` (`fk_slot_blocks_admin`) |
| active | BOOLEAN | NOT NULL DEFAULT TRUE |
| created_at | TIMESTAMPTZ | NOT NULL DEFAULT now() |
| released_at | TIMESTAMPTZ | |

- **IDX** `idx_slot_blocks_turf_date (turf_id, block_date, active)`.

### 3.9 `booking_status_history`  (V9)
| Column | Type | Constraints |
|--------|------|-------------|
| id | BIGSERIAL | **PK** |
| booking_id | BIGINT | NOT NULL, **FK** → `bookings(id)` **ON DELETE CASCADE** (`fk_bsh_booking`) |
| from_status | VARCHAR(20) | nullable (null = creation) |
| to_status | VARCHAR(20) | NOT NULL |
| changed_by | BIGINT | **FK** → `admin_users(id)` (`fk_bsh_admin`) |
| changed_at | TIMESTAMPTZ | NOT NULL DEFAULT now() |
| reason | VARCHAR(200) | |

- **IDX** `idx_bsh_booking (booking_id, changed_at)`.

### 3.10 `notification_logs`  (V10)
| Column | Type | Constraints |
|--------|------|-------------|
| id | BIGSERIAL | **PK** |
| booking_id | BIGINT | **FK** → `bookings(id)` **ON DELETE SET NULL** (`fk_notif_booking`); nullable |
| channel | VARCHAR(20) | NOT NULL, **CK** `IN ('WHATSAPP')` |
| recipient | VARCHAR(20) | NOT NULL |
| message_body | TEXT | NOT NULL |
| delivery_type | VARCHAR(20) | NOT NULL, **CK** `IN ('DEEP_LINK','API')` |
| status | VARCHAR(20) | NOT NULL DEFAULT 'PENDING', **CK** `IN ('PENDING','SENT','FAILED')` |
| external_ref | VARCHAR(100) | |
| created_at | TIMESTAMPTZ | NOT NULL DEFAULT now() |

- **IDX** `idx_notif_booking (booking_id)`, `idx_notif_created (created_at)`.

### 3.11 `contact_inquiries`  (V11)
| Column | Type | Constraints |
|--------|------|-------------|
| id | BIGSERIAL | **PK** |
| name | VARCHAR(120) | NOT NULL |
| mobile | VARCHAR(10) | |
| email | VARCHAR(120) | |
| message | TEXT | NOT NULL |
| status | VARCHAR(20) | NOT NULL DEFAULT 'NEW', **CK** `IN ('NEW','READ','CLOSED')` |
| created_at | TIMESTAMPTZ | NOT NULL DEFAULT now() |

- **IDX** `idx_contact_status (status, created_at)`.

### 3.12 `audit_logs`  (V12)
| Column | Type | Constraints |
|--------|------|-------------|
| id | BIGSERIAL | **PK** |
| admin_user_id | BIGINT | **FK** → `admin_users(id)` (`fk_audit_admin`); nullable |
| action | VARCHAR(60) | NOT NULL |
| entity_type | VARCHAR(40) | |
| entity_id | BIGINT | |
| payload | JSONB | Mapped to `Map<String,Object>` via `@JdbcTypeCode(SqlTypes.JSON)` |
| created_at | TIMESTAMPTZ | NOT NULL DEFAULT now() |

- **IDX** `idx_audit_admin (admin_user_id, created_at)`, `idx_audit_entity (entity_type, entity_id)`.

### 3.13 `facilities`  (V13, seeded V14)
| Column | Type | Constraints |
|--------|------|-------------|
| id | BIGSERIAL | **PK** |
| name | VARCHAR(80) | NOT NULL |
| description | VARCHAR(200) | |
| icon_key | VARCHAR(40) | |
| sort_order | INTEGER | NOT NULL DEFAULT 0 |
| active | BOOLEAN | NOT NULL DEFAULT TRUE |

- **IDX** `idx_facilities_active_sort (active, sort_order)`.

### 3.14 `users`  (V15; V17 email optional; V24 profile image)
| Column | Type | Constraints |
|--------|------|-------------|
| id | BIGSERIAL | **PK** |
| full_name | VARCHAR(120) | NOT NULL |
| email | VARCHAR(160) | **UQ** `uq_users_email`; **nullable since V17** |
| mobile_number | VARCHAR(10) | NOT NULL, **UQ** `uq_users_mobile`, **CK** `ck_users_mobile (~ '^[6-9][0-9]{9}$')` |
| password_hash | VARCHAR(255) | NOT NULL (BCrypt) |
| is_mobile_verified | BOOLEAN | NOT NULL DEFAULT FALSE |
| active | BOOLEAN | NOT NULL DEFAULT TRUE |
| profile_image_id | BIGINT | **FK** → `media_assets(id)` (`fk_users_profile_image`, V24); nullable |
| last_login_at | TIMESTAMPTZ | |
| created_at | TIMESTAMPTZ | NOT NULL DEFAULT now() |
| updated_at | TIMESTAMPTZ | NOT NULL DEFAULT now() |

- **IDX** `idx_users_mobile (mobile_number)`, `idx_users_email (email)`.
- The regex `CHECK` enforces a valid Indian 10-digit mobile at the DB level.

### 3.15 `otp_verifications`  (V16; V25 adds MOBILE_CHANGE)
| Column | Type | Constraints |
|--------|------|-------------|
| id | BIGSERIAL | **PK** |
| mobile_number | VARCHAR(10) | NOT NULL |
| otp_code | VARCHAR(255) | NOT NULL — **BCrypt hash** of the 6-digit code, never plaintext |
| purpose | VARCHAR(20) | NOT NULL, **CK** `IN ('REGISTRATION','PASSWORD_RESET','MOBILE_CHANGE')` (widened V25) |
| attempts | SMALLINT | NOT NULL DEFAULT 0 |
| expires_at | TIMESTAMPTZ | NOT NULL (5-min TTL) |
| used | BOOLEAN | NOT NULL DEFAULT FALSE |
| created_at | TIMESTAMPTZ | NOT NULL DEFAULT now() |

- **IDX** `idx_otp_mobile_purpose (mobile_number, purpose, created_at DESC)`, `idx_otp_expires (expires_at)`.

### 3.16 `media_assets`  (V20)
| Column | Type | Constraints |
|--------|------|-------------|
| id | BIGSERIAL | **PK** |
| content_type | VARCHAR(100) | NOT NULL |
| file_name | VARCHAR(255) | |
| byte_size | BIGINT | NOT NULL |
| data | BYTEA | NOT NULL — raw bytes (mapped as `byte[]`; **not** `@Lob`) |
| created_by | BIGINT | **FK** → `admin_users(id)` (`fk_media_assets_admin`); nullable |
| created_at | TIMESTAMPTZ | NOT NULL DEFAULT now() |

- Binary storage was chosen over local disk so uploads survive redeploys on ephemeral hosts. Served via `GET /api/v1/media/{id}`.

### 3.17 `events`  (V22)
| Column | Type | Constraints |
|--------|------|-------------|
| id | BIGSERIAL | **PK** |
| title | VARCHAR(160) | NOT NULL |
| description | TEXT | |
| poster_media_id | BIGINT | **FK** → `media_assets(id)` (`fk_events_poster`) |
| banner_media_id | BIGINT | **FK** → `media_assets(id)` (`fk_events_banner`) |
| event_date | DATE | NOT NULL |
| display_from | DATE | NOT NULL |
| display_until | DATE | NOT NULL |
| registration_link | VARCHAR(500) | |
| status | VARCHAR(20) | NOT NULL DEFAULT 'DRAFT', **CK** `IN ('DRAFT','PUBLISHED','EXPIRED')` |
| block_turf_slug | VARCHAR(64) | optional auto-reserve target |
| block_start_slot | SMALLINT | |
| block_end_slot | SMALLINT | |
| created_by | BIGINT | **FK** → `admin_users(id)` (`fk_events_admin`) |
| created_at | TIMESTAMPTZ | NOT NULL DEFAULT now() |
| updated_at | TIMESTAMPTZ | NOT NULL DEFAULT now() |

- **IDX** `idx_events_status_display (status, display_from, display_until)`.

### 3.18 `event_display_locations`  (V22) — collection table
| Column | Type | Constraints |
|--------|------|-------------|
| event_id | BIGINT | **PK part**, **FK** → `events(id)` **ON DELETE CASCADE** (`fk_event_display_event`) |
| location | VARCHAR(30) | **PK part** — enum value: `HOME_HERO`, `HOME_ANNOUNCEMENT`, `BOOKING_PAGE`, `GALLERY` |

- Composite **PK** `pk_event_display (event_id, location)`. This is the classic normalized way to store a `Set<Enum>` — mapped by `Event.@ElementCollection(EAGER) + @CollectionTable`.

### 3.19 `gallery_images`  (V23)
| Column | Type | Constraints |
|--------|------|-------------|
| id | BIGSERIAL | **PK** |
| media_id | BIGINT | NOT NULL, **FK** → `media_assets(id)` (`fk_gallery_media`) |
| caption | VARCHAR(200) | |
| sort_order | INTEGER | NOT NULL DEFAULT 0 |
| source | VARCHAR(20) | NOT NULL DEFAULT 'MANUAL', **CK** `IN ('MANUAL','EVENT')` |
| event_id | BIGINT | **FK** → `events(id)` **ON DELETE CASCADE** (`fk_gallery_event`); nullable |
| active | BOOLEAN | NOT NULL DEFAULT TRUE |
| created_at | TIMESTAMPTZ | NOT NULL DEFAULT now() |

- **IDX** `idx_gallery_active (active, sort_order)`.

---

## 4. Foreign-key summary & referential-action matrix

| FK constraint | Child → Parent | On delete |
|---------------|----------------|-----------|
| fk_turf_images_turf | turf_images → turfs | CASCADE |
| fk_pricing_rules_turf | pricing_rules → turfs | CASCADE |
| fk_bookings_turf | bookings → turfs | (default) NO ACTION |
| fk_bookings_customer | bookings → users | (default) NO ACTION |
| fk_slot_res_turf | slot_reservations → turfs | (default) NO ACTION |
| fk_slot_blocks_turf | slot_blocks → turfs | (default) NO ACTION |
| fk_slot_blocks_admin | slot_blocks → admin_users | (default) NO ACTION |
| fk_bsh_booking | booking_status_history → bookings | CASCADE |
| fk_bsh_admin | booking_status_history → admin_users | (default) NO ACTION |
| fk_notif_booking | notification_logs → bookings | SET NULL |
| fk_audit_admin | audit_logs → admin_users | (default) NO ACTION |
| fk_users_profile_image | users → media_assets | (default) NO ACTION |
| fk_media_assets_admin | media_assets → admin_users | (default) NO ACTION |
| fk_events_poster | events → media_assets | (default) NO ACTION |
| fk_events_banner | events → media_assets | (default) NO ACTION |
| fk_events_admin | events → admin_users | (default) NO ACTION |
| fk_event_display_event | event_display_locations → events | CASCADE |
| fk_gallery_media | gallery_images → media_assets | (default) NO ACTION |
| fk_gallery_event | gallery_images → events | CASCADE |

> **Note on `slot_reservations.source_id` and `audit_logs.entity_id`:** these are *polymorphic* references (they can point at a booking, block, or event depending on `source_type` / `entity_type`) and therefore intentionally have **no** database foreign key.

---

## 5. Relationships (cardinality)

Even though the entities don't use JPA associations, the *logical* relationships defined by the FK columns are:

| Relationship | Type | Enforced by |
|--------------|------|-------------|
| Turf → TurfImage | **1 : N** | `turf_images.turf_id` FK (CASCADE) |
| Turf → PricingRule | **1 : N** (0..N; rule may be global) | `pricing_rules.turf_id` FK (CASCADE, nullable) |
| Turf → Booking | **1 : N** | `bookings.turf_id` FK |
| Turf → SlotReservation | **1 : N** | `slot_reservations.turf_id` FK |
| Turf → SlotBlock | **1 : N** | `slot_blocks.turf_id` FK |
| User → Booking | **1 : N** (0..N; guest bookings allowed) | `bookings.customer_id` FK (nullable) |
| User → MediaAsset (profile) | **N : 1** (0..1) | `users.profile_image_id` FK |
| Booking → BookingStatusHistory | **1 : N** | `booking_status_history.booking_id` FK (CASCADE) |
| Booking → NotificationLog | **1 : N** (0..N) | `notification_logs.booking_id` FK (SET NULL) |
| AdminUser → SlotBlock / AuditLog / MediaAsset / Event / BookingStatusHistory | **1 : N** | respective `*_by` / `admin_user_id` FKs |
| Event → MediaAsset (poster, banner) | **N : 1** (each) | `events.poster_media_id`, `events.banner_media_id` |
| Event → EventDisplayLocation | **1 : N** (collection of enum) | composite-PK collection table (CASCADE) |
| Event → GalleryImage | **1 : N** (0..N) | `gallery_images.event_id` FK (CASCADE) |
| MediaAsset → GalleryImage | **1 : N** | `gallery_images.media_id` FK |

- **1 : 1** — There are no strict 1:1 relationships; the closest is `users.profile_image_id → media_assets` (an optional N:1 that is effectively 0..1 per user).
- **M : N** — There are **no many-to-many** relationships. `event_display_locations` is *not* a join between two entity tables; it is a `@ElementCollection` of enum values owned solely by `events`.
- **1 : N** — the dominant pattern (see table above).

---

## 6. Entity ↔ Relational Diagram (Mermaid ER)

The diagram shows the real schema. Because reference columns like `slot_reservations.source_id` are polymorphic, those links are described in text (§4) rather than drawn as FKs.

```mermaid
erDiagram
    TURFS ||--o{ TURF_IMAGES : "has"
    TURFS ||--o{ PRICING_RULES : "priced by (nullable=global)"
    TURFS ||--o{ BOOKINGS : "booked"
    TURFS ||--o{ SLOT_RESERVATIONS : "reserves"
    TURFS ||--o{ SLOT_BLOCKS : "blocked"

    USERS ||--o{ BOOKINGS : "places (nullable=guest)"
    USERS }o--o| MEDIA_ASSETS : "profile image"

    BOOKINGS ||--o{ BOOKING_STATUS_HISTORY : "audited by"
    BOOKINGS ||--o{ NOTIFICATION_LOGS : "notifies (SET NULL)"

    ADMIN_USERS ||--o{ SLOT_BLOCKS : "created_by"
    ADMIN_USERS ||--o{ BOOKING_STATUS_HISTORY : "changed_by"
    ADMIN_USERS ||--o{ AUDIT_LOGS : "acted"
    ADMIN_USERS ||--o{ MEDIA_ASSETS : "uploaded"
    ADMIN_USERS ||--o{ EVENTS : "created_by"

    MEDIA_ASSETS ||--o{ EVENTS : "poster"
    MEDIA_ASSETS ||--o{ EVENTS : "banner"
    MEDIA_ASSETS ||--o{ GALLERY_IMAGES : "shown as"

    EVENTS ||--o{ EVENT_DISPLAY_LOCATIONS : "displayed at"
    EVENTS ||--o{ GALLERY_IMAGES : "auto-adds"

    TURFS {
        bigint id PK
        varchar slug UK
        varchar name
        varchar sport
        jsonb highlights
        numeric rating
        boolean active
    }
    TURF_IMAGES {
        bigint id PK
        bigint turf_id FK
        varchar image_url
        boolean is_hero
    }
    ARENA_SETTINGS {
        smallint id PK
        varchar arena_name
        varchar whatsapp_number
        smallint open_slot_index
        smallint close_slot_index
    }
    PRICING_RULES {
        bigint id PK
        bigint turf_id FK "nullable"
        varchar rule_type
        date effective_date
        numeric hourly_rate
    }
    ADMIN_USERS {
        bigint id PK
        varchar username UK
        varchar password_hash
        varchar role
    }
    USERS {
        bigint id PK
        varchar mobile_number UK
        varchar email UK "nullable"
        varchar password_hash
        boolean is_mobile_verified
        bigint profile_image_id FK
    }
    BOOKINGS {
        bigint id PK
        varchar booking_code UK
        bigint turf_id FK
        bigint customer_id FK "nullable"
        date booking_date
        smallint start_slot_index
        smallint duration_hours
        varchar status
        varchar payment_status
        varchar source
        int version
    }
    SLOT_RESERVATIONS {
        bigint id PK
        bigint turf_id FK
        date slot_date
        smallint slot_index
        varchar source_type
        bigint source_id "polymorphic"
        varchar status
    }
    SLOT_BLOCKS {
        bigint id PK
        bigint turf_id FK
        date block_date
        varchar reason
        varchar custom_reason
        bigint created_by FK
        boolean active
    }
    BOOKING_STATUS_HISTORY {
        bigint id PK
        bigint booking_id FK
        varchar from_status
        varchar to_status
        bigint changed_by FK
    }
    NOTIFICATION_LOGS {
        bigint id PK
        bigint booking_id FK "nullable"
        varchar channel
        varchar delivery_type
        varchar status
    }
    CONTACT_INQUIRIES {
        bigint id PK
        varchar name
        varchar status
    }
    AUDIT_LOGS {
        bigint id PK
        bigint admin_user_id FK
        varchar action
        varchar entity_type
        bigint entity_id "polymorphic"
        jsonb payload
    }
    FACILITIES {
        bigint id PK
        varchar name
        boolean active
    }
    OTP_VERIFICATIONS {
        bigint id PK
        varchar mobile_number
        varchar otp_code "bcrypt"
        varchar purpose
        smallint attempts
        boolean used
    }
    MEDIA_ASSETS {
        bigint id PK
        varchar content_type
        bytea data
        bigint created_by FK
    }
    EVENTS {
        bigint id PK
        varchar title
        bigint poster_media_id FK
        bigint banner_media_id FK
        date event_date
        varchar status
        bigint created_by FK
    }
    EVENT_DISPLAY_LOCATIONS {
        bigint event_id PK,FK
        varchar location PK
    }
    GALLERY_IMAGES {
        bigint id PK
        bigint media_id FK
        bigint event_id FK "nullable"
        varchar source
        boolean active
    }
```

---

## 7. Normalization analysis

The schema is in **Third Normal Form (3NF)** / **BCNF** with two deliberate, well-justified relaxations.

**Why it qualifies as 3NF/BCNF:**
- **1NF** — every column is atomic. The only multi-valued attribute, an event's display locations, is *not* stored as a delimited list; it is normalized out into `event_display_locations`. JSONB columns (`turfs.highlights`, `audit_logs.payload`) hold semi-structured data that is opaque to the relational model by design (they are not queried relationally).
- **2NF** — every table has a single-column surrogate PK (`BIGSERIAL`), so there are no partial-key dependencies. `event_display_locations` uses a composite PK but has no non-key attributes, so 2NF is trivially satisfied.
- **3NF / BCNF** — non-key attributes depend only on the key. Enumerations are validated with `CHECK` constraints instead of separate lookup tables, which keeps the design free of transitive dependencies while avoiding join overhead.

**Deliberate denormalizations (documented, not accidental):**
1. **Pricing snapshot on `bookings`.** `hourly_rate` and `total_amount` are copied onto each booking at creation. This is *point-in-time* denormalization: a booking must retain the price it was made at even if `pricing_rules` change later. This is correct behaviour, not a normalization defect.
2. **Customer contact snapshot on `bookings`.** `customer_name` / `customer_mobile` are stored on the booking even when `customer_id` links to a `users` row, so guest bookings work and historical bookings survive profile edits.
3. **`slot_reservations` as a derived ledger.** It duplicates slot occupancy that could theoretically be derived from bookings/blocks/events, but materializing it lets the **partial unique index** enforce single-active-reservation atomically — a concurrency guarantee that would be impossible to express against the source tables directly.

**Singleton relaxation:** `arena_settings` is a one-row table (`CHECK id = 1`). This is a pragmatic pattern for global configuration rather than a normalization concern.

---

## 8. Integrity & concurrency features worth highlighting in an interview

| Feature | Where | Why it matters |
|---------|-------|----------------|
| Partial unique index | `uq_slot_res_active` | Guarantees no double-booking at the DB level, even under concurrent requests |
| Optimistic locking | `bookings.version` + `@Version` | Detects concurrent edits; surfaces as HTTP 409 via `GlobalExceptionHandler` |
| Regex CHECK | `ck_users_mobile` | DB-enforced Indian mobile format |
| Enum CHECK constraints | 10+ tables | Keeps the DB and Java enums in lockstep |
| `TIMESTAMPTZ` everywhere | all `*_at` columns | Timezone-correct storage; app timezone is `Asia/Kolkata` |
| CASCADE vs SET NULL | see §4 | Child cleanup for owned data; history-preserving `SET NULL` for logs |
