# MA Turf Park — Production Backend Architecture

> Status: Implemented (backend live under `backend/`, package `in.maturfpark`; build verified via `mvn clean package`)
> Stack: React + Vite + Tailwind + Context API (frontend) · Java 17 + Spring Boot 3 + Spring Data JPA + PostgreSQL + Lombok + Maven (backend)
> Timezone: `Asia/Kolkata` (IST) · Currency: INR

This document defines the complete backend architecture for moving from the approved **frontend-only demo** (`src/data/turfs.js`, `src/context/BookingContext.jsx`) to a production **Spring Boot 3 + PostgreSQL** system. It preserves all demo business rules while leaving room for payments, tournaments, membership, and reports **without altering core tables**.

---

## Table of Contents

1. [System Overview](#1-system-overview)
2. [Domain Model Summary](#2-domain-model-summary)
3. [Complete Database Design](#3-complete-database-design)
4. [Table Structure](#4-table-structure)
5. [DTO Design](#5-dto-design)
6. [REST API Design](#6-rest-api-design)
7. [Package Structure](#7-package-structure)
8. [Service Layer Design](#8-service-layer-design)
9. [Validation Rules](#9-validation-rules)
10. [Future Extension Support](#10-future-extension-support)
11. [Cross-Cutting Concerns](#11-cross-cutting-concerns)
12. [Demo → Production Mapping](#12-demo--production-mapping)
13. [Implementation Phases](#13-implementation-phases)
14. [User Authentication & WhatsApp OTP (Phase 2)](#14-user-authentication--whatsapp-otp-phase-2)

---

## 1. System Overview

### 1.1 Architecture Style

| Layer | Technology | Responsibility |
|-------|------------|----------------|
| Client | React + Vite + Tailwind + Context API | Public site + admin UI |
| API | Spring Boot 3 REST | HTTP, auth, validation, orchestration |
| Application | Service layer | Business rules, transactions, notifications |
| Persistence | Spring Data JPA | Entities, repositories |
| Database | PostgreSQL 15+ | ACID, constraints, reporting |
| Integration | WhatsApp (Phase 1: deep-link; Phase 2: Business API) | Booking alerts |

### 1.2 High-Level Component Diagram

```mermaid
flowchart TB
    subgraph Client
        WEB[Public Website]
        ADMIN[Admin Dashboard]
    end

    subgraph API["Spring Boot API"]
        CTRL[Controllers]
        SVC[Services]
        VAL[Validators]
        SEC[Security - JWT]
        CTRL --> VAL --> SVC
        SEC --> CTRL
    end

    subgraph Data
        JPA[Spring Data JPA]
        PG[(PostgreSQL)]
        JPA --> PG
    end

    subgraph Integrations
        WA[WhatsApp Service]
        PAY[Payment Gateway - Future]
        RPT[Report Generator - Future]
    end

    WEB --> CTRL
    ADMIN --> CTRL
    SVC --> JPA
    SVC --> WA
    SVC -.-> PAY
    SVC -.-> RPT
```

### 1.3 Repository Layout (Monorepo)

```
ma-turf-park/
├── frontend/          # React + Vite app (components, pages, services, context, hooks, lib, ...)
├── backend/           # Maven Spring Boot 3 project
│   ├── src/main/java/in/maturfpark/
│   └── src/main/resources/  # db/migration, application.yml, application-dev.yml, application-prod.yml
├── docker/            # Dockerfile.backend, Dockerfile.frontend, nginx.conf, docker-compose.yml
├── docs/
│   └── architecture/  # this document
└── README.md
```

> The backend `pom.xml` runs the frontend build (`frontend.dir = ${project.basedir}/../frontend`) and copies `frontend/dist` into the Spring Boot static resources, producing a single deployable `target/maturf.jar` that serves both the SPA and the API. Use `-Dfrontend.skip=true` to build the backend only.

### 1.4 Core Design Principles

1. **Slot occupancy is the source of truth** — one unified reservation table prevents double-booking across bookings, manual blocks, and future tournaments.
2. **Immutable booking snapshots** — price and slot details are stored on the booking at creation time (pricing can change later without breaking history).
3. **Additive schema evolution** — future modules get new tables + nullable FKs; no column drops on `bookings` or `turfs`.
4. **API compatibility** — responses mirror demo field names (`turfId`, `status: Pending`, `BK-####`) where practical.
5. **IST timezone** — all dates/times stored and computed in `Asia/Kolkata`.

---

## 2. Domain Model Summary

| Concept | Demo Behavior | Production Model |
|---------|---------------|------------------|
| Turf | Static JS array | `turfs` + related media/pricing |
| Slot | 16 hourly strings 6 AM–9 PM start | `slot_index` 0–15 + display label |
| Booking | localStorage object | `bookings` + `slot_reservations` |
| Manual block | `BOOKED_DEMO_SLOTS` | `slot_blocks` → reservations |
| Customer | name/mobile on booking | denormalized now; optional `customers` FK |
| Admin | no auth | `admin_users` + JWT |
| Revenue | today only | today + **weekly** aggregates |
| WhatsApp | `wa.me` link | server builds URL + `notification_logs` |

---

## 3. Complete Database Design

### 3.1 Entity Relationship Diagram

```mermaid
erDiagram
  TURFS ||--o{ TURF_IMAGES : has
  TURFS ||--o{ TURF_PRICING : has
  TURFS ||--o{ BOOKINGS : receives
  TURFS ||--o{ SLOT_BLOCKS : blocks
  TURFS ||--o{ SLOT_RESERVATIONS : occupies

  BOOKINGS ||--o{ SLOT_RESERVATIONS : creates
  BOOKINGS ||--o{ BOOKING_STATUS_HISTORY : tracks
  BOOKINGS ||--o{ NOTIFICATION_LOGS : triggers
  BOOKINGS |o--o| CUSTOMERS : "optional FK"
  BOOKINGS |o--o| PAYMENTS : "future"

  SLOT_BLOCKS ||--o{ SLOT_RESERVATIONS : creates

  ADMIN_USERS ||--o{ SLOT_BLOCKS : creates
  ADMIN_USERS ||--o{ BOOKING_STATUS_HISTORY : changes
  ADMIN_USERS ||--o{ AUDIT_LOGS : performs

  CUSTOMERS |o--o{ MEMBERSHIPS : "future"
  MEMBERSHIP_PLANS ||--o{ MEMBERSHIPS : "future"

  TOURNAMENTS ||--o{ TOURNAMENT_MATCHES : "future"
  TOURNAMENT_MATCHES ||--o{ SLOT_RESERVATIONS : "future"

  TURFS {
    bigint id PK
    varchar slug UK
    varchar name
    varchar sport
    boolean active
  }

  BOOKINGS {
    bigint id PK
    varchar booking_code UK
    bigint turf_id FK
    date booking_date
    smallint start_slot_index
    smallint duration_hours
    varchar status
    decimal total_amount
    varchar customer_name
    varchar customer_mobile
  }

  SLOT_RESERVATIONS {
    bigint id PK
    bigint turf_id FK
    date slot_date
    smallint slot_index
    varchar source_type
    bigint source_id
    varchar status
  }

  SLOT_BLOCKS {
    bigint id PK
    bigint turf_id FK
    date block_date
    smallint start_slot_index
    smallint duration_hours
    varchar reason
    bigint created_by FK
  }
```

### 3.2 Slot Index Convention (Canonical)

| Index | Start Time | End Time |
|-------|------------|----------|
| 0 | 06:00 AM | 07:00 AM |
| 1 | 07:00 AM | 08:00 AM |
| … | … | … |
| 15 | 09:00 PM | 10:00 PM |

- Arena open: **6:00 AM – 10:00 PM**
- Last bookable start: index **15** (9 PM)
- Max duration: **4 hours** (must fit within indices 0–15)

---

## 4. Table Structure

### 4.1 Core Tables (Phase 1 — Implement Now)

#### `turfs`
| Column | Type | Constraints | Notes |
|--------|------|-------------|-------|
| `id` | BIGSERIAL | PK | Internal ID |
| `slug` | VARCHAR(64) | UNIQUE, NOT NULL | e.g. `football-5s` |
| `name` | VARCHAR(120) | NOT NULL | Display name |
| `sport` | VARCHAR(40) | NOT NULL | Football, Cricket |
| `tagline` | VARCHAR(200) | | |
| `description` | TEXT | | |
| `highlights` | JSONB | | Array of strings |
| `capacity` | VARCHAR(40) | | e.g. "10 players" |
| `size` | VARCHAR(40) | | |
| `surface` | VARCHAR(60) | | |
| `rating` | DECIMAL(2,1) | DEFAULT 0 | Admin-managed |
| `review_count` | INT | DEFAULT 0 | |
| `accent_class` | VARCHAR(80) | | Tailwind token |
| `hero_image_url` | VARCHAR(500) | | |
| `sort_order` | INT | DEFAULT 0 | |
| `active` | BOOLEAN | DEFAULT TRUE | Soft hide |
| `created_at` | TIMESTAMPTZ | NOT NULL | |
| `updated_at` | TIMESTAMPTZ | NOT NULL | |

**Indexes:** `idx_turfs_active_sort (active, sort_order)`, `idx_turfs_slug`

---

#### `turf_images`
| Column | Type | Constraints |
|--------|------|-------------|
| `id` | BIGSERIAL | PK |
| `turf_id` | BIGINT | FK → turfs, ON DELETE CASCADE |
| `image_url` | VARCHAR(500) | NOT NULL |
| `alt_text` | VARCHAR(200) | |
| `sort_order` | INT | DEFAULT 0 |
| `is_hero` | BOOLEAN | DEFAULT FALSE |

---

#### `arena_settings` (singleton row)
| Column | Type | Default | Notes |
|--------|------|---------|-------|
| `id` | SMALLINT | 1 | PK, always 1 |
| `arena_name` | VARCHAR(120) | MA Turf Park | |
| `whatsapp_number` | VARCHAR(15) | 918524940394 | Digits only |
| `contact_phone_primary` | VARCHAR(15) | | |
| `contact_phone_secondary` | VARCHAR(15) | | |
| `contact_email` | VARCHAR(120) | | |
| `address_line` | TEXT | | |
| `open_slot_index` | SMALLINT | 0 | First slot |
| `close_slot_index` | SMALLINT | 15 | Last start slot |
| `max_booking_hours` | SMALLINT | 4 | |
| `booking_window_days` | SMALLINT | 7 | Today + N days |
| `timezone` | VARCHAR(40) | Asia/Kolkata | |
| `currency` | VARCHAR(3) | INR | |

---

#### `pricing_rules`
| Column | Type | Constraints | Notes |
|--------|------|-------------|-------|
| `id` | BIGSERIAL | PK | |
| `turf_id` | BIGINT | FK → turfs, NULL | NULL = global default |
| `rule_type` | VARCHAR(20) | NOT NULL | `WEEKDAY`, `WEEKEND`, `DATE_OVERRIDE` |
| `effective_date` | DATE | | For DATE_OVERRIDE only |
| `hourly_rate` | DECIMAL(10,2) | NOT NULL | ₹800 / ₹1000 |
| `active` | BOOLEAN | DEFAULT TRUE | |
| `priority` | INT | DEFAULT 0 | Higher wins on conflict |

**Seed data:** global WEEKDAY=800, WEEKEND=1000 (matches demo).

---

#### `customers` (optional link; v1 can stay empty)
| Column | Type | Constraints |
|--------|------|-------------|
| `id` | BIGSERIAL | PK |
| `name` | VARCHAR(120) | NOT NULL |
| `mobile` | VARCHAR(10) | UNIQUE, NOT NULL |
| `email` | VARCHAR(120) | |
| `created_at` | TIMESTAMPTZ | NOT NULL |

---

#### `bookings`
| Column | Type | Constraints | Notes |
|--------|------|-------------|-------|
| `id` | BIGSERIAL | PK | |
| `booking_code` | VARCHAR(12) | UNIQUE, NOT NULL | `BK-1042` format |
| `turf_id` | BIGINT | FK → turfs | |
| `customer_id` | BIGINT | FK → customers, NULL | Future membership |
| `customer_name` | VARCHAR(120) | NOT NULL | Snapshot |
| `customer_mobile` | VARCHAR(10) | NOT NULL | Snapshot |
| `booking_date` | DATE | NOT NULL | |
| `start_slot_index` | SMALLINT | NOT NULL | 0–15 |
| `duration_hours` | SMALLINT | NOT NULL | 1–4 |
| `hourly_rate` | DECIMAL(10,2) | NOT NULL | Snapshot at booking |
| `total_amount` | DECIMAL(10,2) | NOT NULL | rate × hours |
| `status` | VARCHAR(20) | NOT NULL | PENDING, CONFIRMED, CANCELLED |
| `payment_status` | VARCHAR(20) | DEFAULT UNPAID | Future: PAID, REFUNDED |
| `notes` | TEXT | | Admin notes |
| `source` | VARCHAR(20) | DEFAULT WEB | WEB, ADMIN, WHATSAPP |
| `created_at` | TIMESTAMPTZ | NOT NULL | |
| `updated_at` | TIMESTAMPTZ | NOT NULL | |
| `cancelled_at` | TIMESTAMPTZ | | |
| `version` | INT | DEFAULT 0 | Optimistic locking |

**Indexes:**
- `idx_bookings_date_status (booking_date, status)`
- `idx_bookings_turf_date (turf_id, booking_date)`
- `idx_bookings_mobile (customer_mobile)`
- `idx_bookings_code (booking_code)`

---

#### `slot_reservations` ⭐ Critical — prevents double booking
| Column | Type | Constraints | Notes |
|--------|------|-------------|-------|
| `id` | BIGSERIAL | PK | |
| `turf_id` | BIGINT | FK → turfs | |
| `slot_date` | DATE | NOT NULL | |
| `slot_index` | SMALLINT | NOT NULL | 0–15 |
| `source_type` | VARCHAR(20) | NOT NULL | `BOOKING`, `MANUAL_BLOCK`, `TOURNAMENT` |
| `source_id` | BIGINT | NOT NULL | FK to source table (polymorphic) |
| `status` | VARCHAR(20) | NOT NULL | `ACTIVE`, `RELEASED` |
| `created_at` | TIMESTAMPTZ | NOT NULL | |

**Unique constraint (partial):**
```sql
UNIQUE (turf_id, slot_date, slot_index)
  WHERE status = 'ACTIVE'
```

**Indexes:** `idx_slot_res_turf_date (turf_id, slot_date, status)`

---

#### `slot_blocks` (manual admin blocking)
| Column | Type | Constraints |
|--------|------|-------------|
| `id` | BIGSERIAL | PK |
| `turf_id` | BIGINT | FK → turfs |
| `block_date` | DATE | NOT NULL |
| `start_slot_index` | SMALLINT | NOT NULL |
| `duration_hours` | SMALLINT | NOT NULL |
| `reason` | VARCHAR(200) | NOT NULL |
| `notes` | TEXT | |
| `created_by` | BIGINT | FK → admin_users |
| `active` | BOOLEAN | DEFAULT TRUE |
| `created_at` | TIMESTAMPTZ | NOT NULL |
| `released_at` | TIMESTAMPTZ | |

On create: insert `slot_blocks` row + N `slot_reservations` rows (`source_type=MANUAL_BLOCK`).

---

#### `booking_status_history`
| Column | Type | Constraints |
|--------|------|-------------|
| `id` | BIGSERIAL | PK |
| `booking_id` | BIGINT | FK → bookings |
| `from_status` | VARCHAR(20) | |
| `to_status` | VARCHAR(20) | NOT NULL |
| `changed_by` | BIGINT | FK → admin_users, NULL |
| `changed_at` | TIMESTAMPTZ | NOT NULL |
| `reason` | VARCHAR(200) | |

---

#### `admin_users`
| Column | Type | Constraints |
|--------|------|-------------|
| `id` | BIGSERIAL | PK |
| `username` | VARCHAR(60) | UNIQUE, NOT NULL |
| `password_hash` | VARCHAR(255) | NOT NULL |
| `full_name` | VARCHAR(120) | NOT NULL |
| `role` | VARCHAR(20) | NOT NULL — `SUPER_ADMIN`, `OPERATOR` |
| `active` | BOOLEAN | DEFAULT TRUE |
| `last_login_at` | TIMESTAMPTZ | |
| `created_at` | TIMESTAMPTZ | NOT NULL |

---

#### `notification_logs`
| Column | Type | Constraints |
|--------|------|-------------|
| `id` | BIGSERIAL | PK |
| `booking_id` | BIGINT | FK → bookings, NULL |
| `channel` | VARCHAR(20) | NOT NULL — `WHATSAPP` |
| `recipient` | VARCHAR(20) | NOT NULL |
| `message_body` | TEXT | NOT NULL |
| `delivery_type` | VARCHAR(20) | `DEEP_LINK`, `API` |
| `status` | VARCHAR(20) | `PENDING`, `SENT`, `FAILED` |
| `external_ref` | VARCHAR(100) | |
| `created_at` | TIMESTAMPTZ | NOT NULL |

---

#### `contact_inquiries`
| Column | Type | Constraints |
|--------|------|-------------|
| `id` | BIGSERIAL | PK |
| `name` | VARCHAR(120) | NOT NULL |
| `mobile` | VARCHAR(10) | |
| `email` | VARCHAR(120) | |
| `message` | TEXT | NOT NULL |
| `status` | VARCHAR(20) | `NEW`, `READ`, `CLOSED` |
| `created_at` | TIMESTAMPTZ | NOT NULL |

---

#### `audit_logs`
| Column | Type | Constraints |
|--------|------|-------------|
| `id` | BIGSERIAL | PK |
| `admin_user_id` | BIGINT | FK → admin_users |
| `action` | VARCHAR(60) | NOT NULL |
| `entity_type` | VARCHAR(40) | |
| `entity_id` | BIGINT | |
| `payload` | JSONB | |
| `created_at` | TIMESTAMPTZ | NOT NULL |

---

#### `facilities` (static CMS content)
| Column | Type | Constraints |
|--------|------|-------------|
| `id` | BIGSERIAL | PK |
| `name` | VARCHAR(80) | NOT NULL |
| `description` | VARCHAR(200) | |
| `icon_key` | VARCHAR(40) | Lucide icon name |
| `sort_order` | INT | DEFAULT 0 |
| `active` | BOOLEAN | DEFAULT TRUE |

---

### 4.2 Future Tables (Design Now — Implement Later)

These tables are **not used in Phase 1** but are shaped so they plug in without changing `bookings` or `slot_reservations`.

#### `payments`
| Column | Type | Notes |
|--------|------|-------|
| `id` | BIGSERIAL | PK |
| `booking_id` | BIGINT | FK → bookings, UNIQUE |
| `gateway` | VARCHAR(30) | RAZORPAY, PHONEPE |
| `gateway_order_id` | VARCHAR(100) | |
| `gateway_payment_id` | VARCHAR(100) | |
| `amount` | DECIMAL(10,2) | |
| `status` | VARCHAR(20) | CREATED, SUCCESS, FAILED, REFUNDED |
| `paid_at` | TIMESTAMPTZ | |

Attach via `payments.booking_id`; use existing `bookings.payment_status` column — no migration on `bookings`.

---

#### `membership_plans`
| Column | Type |
|--------|------|
| `id` | BIGSERIAL |
| `name` | VARCHAR(80) |
| `duration_days` | INT |
| `discount_percent` | DECIMAL(5,2) |
| `max_bookings_per_week` | INT |
| `hourly_rate_override` | DECIMAL(10,2) NULL |
| `active` | BOOLEAN |

#### `memberships`
| Column | Type |
|--------|------|
| `id` | BIGSERIAL |
| `customer_id` | BIGINT FK |
| `plan_id` | BIGINT FK |
| `start_date` | DATE |
| `end_date` | DATE |
| `status` | VARCHAR(20) |

`bookings.customer_id` + pricing service reads active membership — **no change to booking columns**.

---

#### `tournaments`
| Column | Type |
|--------|------|
| `id` | BIGSERIAL |
| `name` | VARCHAR(120) |
| `sport` | VARCHAR(40) |
| `start_date` | DATE |
| `end_date` | DATE |
| `status` | VARCHAR(20) |
| `entry_fee` | DECIMAL(10,2) |

#### `tournament_matches`
| Column | Type |
|--------|------|
| `id` | BIGSERIAL |
| `tournament_id` | BIGINT FK |
| `turf_id` | BIGINT FK |
| `match_date` | DATE |
| `start_slot_index` | SMALLINT |
| `duration_hours` | SMALLINT |
| `team_a_name` | VARCHAR(80) |
| `team_b_name` | VARCHAR(80) |

Tournament matches create `slot_reservations` with `source_type=TOURNAMENT`, `source_id=match.id` — **same conflict engine as bookings**.

---

#### `report_exports`
| Column | Type |
|--------|------|
| `id` | BIGSERIAL |
| `report_type` | VARCHAR(40) — REVENUE_WEEKLY, BOOKINGS_EXCEL |
| `params` | JSONB — date range, turf filter |
| `file_url` | VARCHAR(500) |
| `status` | VARCHAR(20) |
| `requested_by` | BIGINT FK → admin_users |
| `created_at` | TIMESTAMPTZ |

---

## 5. DTO Design

### 5.1 Naming Convention

| Layer | Convention | Example |
|-------|------------|---------|
| Request DTOs | `*Request` | `CreateBookingRequest` |
| Response DTOs | `*Response` | `BookingResponse` |
| Admin DTOs | `Admin*` prefix | `AdminBookingResponse` |
| Enums (API) | PascalCase strings | `"Pending"` (maps from DB `PENDING`) |

### 5.2 Public DTOs

**`TurfResponse`**
```json
{
  "id": "football-5s",
  "slug": "football-5s",
  "name": "Football 5s Arena",
  "sport": "Football",
  "tagline": "...",
  "description": "...",
  "highlights": ["..."],
  "priceWeekday": 800,
  "priceWeekend": 1000,
  "capacity": "10 players",
  "size": "40m x 20m",
  "surface": "Artificial turf",
  "rating": 4.8,
  "reviews": 214,
  "hero": "/images/football-night.png",
  "gallery": ["/images/..."],
  "accent": "from-brand-500 to-volt-400"
}
```

**`TimeSlotResponse`**
```json
{ "index": 13, "startTime": "07:00 PM", "endTime": "08:00 PM", "label": "07:00 PM – 08:00 PM" }
```

**`AvailabilityResponse`**
```json
{
  "turfId": "football-5s",
  "date": "2026-07-01",
  "bookedSlots": ["07:00 PM", "08:00 PM"],
  "availableStarts": { "1": ["06:00 AM", "08:00 AM"], "2": ["06:00 AM"], "3": [], "4": [] },
  "pricePerHour": 800,
  "isWeekend": false
}
```

**`CreateBookingRequest`**
| Field | Type | Validation |
|-------|------|------------|
| `turfId` | String | required, exists |
| `date` | String (ISO) | required, within window |
| `startSlotIndex` | int | 0–15 (or accept `time` string) |
| `hours` | int | 1–4 |
| `name` | String | min 3 chars |
| `mobile` | String | 10-digit Indian |

**`BookingResponse`** (demo-compatible)
```json
{
  "id": "BK-1042",
  "name": "Arun Kumar",
  "mobile": "9514939993",
  "turfId": "football-5s",
  "date": "2026-07-01",
  "time": "07:00 PM",
  "hours": 2,
  "status": "Pending",
  "totalAmount": 1600,
  "hourlyRate": 800,
  "createdAt": 1719820800000,
  "whatsappUrl": "https://wa.me/918524940394?text=..."
}
```

**`ContactInquiryRequest`** — `name`, `mobile?`, `email?`, `message` (required, max 2000 chars)

### 5.3 Admin DTOs

**`AdminLoginRequest` / `AdminLoginResponse`**
```json
{
  "accessToken": "eyJ...",
  "expiresIn": 28800,
  "user": { "id": 1, "username": "admin", "fullName": "...", "role": "SUPER_ADMIN" }
}
```

**`AdminDashboardStatsResponse`**
```json
{
  "totalBookings": 42,
  "confirmed": 30,
  "pending": 8,
  "cancelled": 4,
  "todayRevenue": 12400,
  "todayOpenSlots": 38,
  "confirmedPercent": 71,
  "weeklyRevenue": {
    "weekStart": "2026-06-30",
    "weekEnd": "2026-07-06",
    "totalRevenue": 48200,
    "byDay": [
      { "date": "2026-06-30", "revenue": 6400, "bookingCount": 5 },
      { "date": "2026-07-01", "revenue": 12400, "bookingCount": 9 }
    ],
    "byTurf": [ { "turfId": "football-5s", "revenue": 20000, "hours": 22 } ]
  }
}
```

**`CreateSlotBlockRequest`**
```json
{ "turfId": "football-5s", "date": "2026-07-05", "startSlotIndex": 10, "hours": 2, "reason": "Maintenance", "notes": "Resurfacing" }
```

**`UpdateBookingStatusRequest`**
```json
{ "status": "Confirmed", "reason": "Verified on WhatsApp" }
```

**`PagedResponse<T>`** — `content`, `page`, `size`, `totalElements`, `totalPages`

### 5.4 Internal / Service DTOs (not exposed)

| DTO | Purpose |
|-----|---------|
| `SlotRange` | `startIndex`, `durationHours` |
| `PricingContext` | turf, date, membership (future) |
| `ReservationConflict` | conflicting source type + id |
| `WhatsAppMessagePayload` | template variables |

---

## 6. REST API Design

**Base URL:** `/api/v1` · **Auth:** Bearer JWT for `/admin/**` · **Errors:** RFC 7807 Problem Details

```json
{
  "type": "https://api.maturfpark.in/errors/slot-unavailable",
  "title": "Slot Unavailable",
  "status": 409,
  "detail": "Slots 13–14 on football-5s for 2026-07-01 are already reserved.",
  "instance": "/api/v1/bookings"
}
```

### 6.1 Public Endpoints

| Method | Path | Description |
|--------|------|-------------|
| GET | `/turfs` | List active turfs |
| GET | `/turfs/{slug}` | Turf detail by slug |
| GET | `/turfs/{slug}/availability?date=YYYY-MM-DD` | Booked slots + available starts (1–4 hr) |
| GET | `/config/slots` | Time slot definitions + arena settings |
| GET | `/config/pricing?date=` | Resolved hourly rate for date |
| POST | `/bookings` | Create booking (transactional) |
| GET | `/bookings/{bookingCode}` | Lookup by code |
| POST | `/contact` | Submit contact inquiry |
| GET | `/facilities` | List facilities |

### 6.2 Admin Endpoints (JWT required)

| Method | Path | Description |
|--------|------|-------------|
| POST | `/admin/auth/login` | Issue JWT |
| POST | `/admin/auth/refresh` | Refresh token |
| POST | `/admin/auth/logout` | Invalidate (optional blacklist) |
| GET | `/admin/dashboard/stats` | Today + weekly revenue dashboard |
| GET | `/admin/bookings` | Paginated list (`turfId`, `status`, `q`, `dateFrom`, `dateTo`) |
| GET | `/admin/bookings/{id}` | Detail + status history |
| PATCH | `/admin/bookings/{id}/status` | Update status |
| DELETE | `/admin/bookings/{id}` | Hard delete (prefer soft cancel) |
| POST | `/admin/slot-blocks` | Manual block |
| GET | `/admin/slot-blocks` | List blocks |
| DELETE | `/admin/slot-blocks/{id}` | Release block |
| GET | `/admin/turfs` | All turfs incl. inactive |
| PUT | `/admin/turfs/{id}` | Update turf content |
| PATCH | `/admin/turfs/{id}/status` | Activate/deactivate |
| GET | `/admin/notifications` | Notification log |
| GET | `/admin/contact-inquiries` | Contact form submissions |

### 6.3 Future Endpoints (Reserved)

| Module | Base Path |
|--------|-----------|
| Payments | `/api/v1/payments` |
| Tournaments | `/api/v1/admin/tournaments` |
| Membership | `/api/v1/memberships` |
| Reports | `/api/v1/admin/reports` |

### 6.4 Key API Behaviors

**POST `/bookings`** (transactional flow):
1. Validate input
2. Resolve pricing snapshot
3. Lock target slot range (`SELECT ... FOR UPDATE` or rely on unique constraint)
4. Insert `bookings`
5. Insert N `slot_reservations` (`ACTIVE`)
6. Log WhatsApp notification
7. Return `BookingResponse` with `whatsappUrl`

**PATCH status → `Cancelled`:**
1. Update booking status
2. Set related reservations to `RELEASED`
3. Write `booking_status_history`

**Concurrency:** unique partial index on `slot_reservations` → duplicate insert returns 409.

---

## 7. Package Structure

The layout below reflects the **actual implemented** backend (`backend/src/main/java/in/maturfpark`).

```
in.maturfpark
├── MaTurfParkApplication.java
│
├── config
│   ├── SecurityConfig.java
│   ├── JwtProperties.java
│   └── AdminSeeder.java          # seeds default admin user
│
├── domain
│   ├── entity                    # 13 JPA entities: Turf, TurfImage, ArenaSettings,
│   │                             #   PricingRule, AdminUser, Booking, SlotReservation,
│   │                             #   SlotBlock, BookingStatusHistory, NotificationLog,
│   │                             #   ContactInquiry, AuditLog, Facility
│   ├── enums                     # AdminRole, BookingSource, BookingStatus, InquiryStatus,
│   │                             #   NotificationChannel, NotificationDeliveryType,
│   │                             #   NotificationStatus, PaymentStatus, PricingRuleType,
│   │                             #   ReservationSourceType, ReservationStatus
│   └── repository                # Spring Data JPA interfaces (one per aggregate)
│
├── dto
│   ├── request                   # AdminLoginRequest, CreateBookingRequest,
│   │                             #   UpdateBookingStatusRequest, CreateSlotBlockRequest,
│   │                             #   ContactInquiryRequest
│   ├── response                  # TurfResponse, AvailabilityResponse, TimeSlotResponse,
│   │                             #   BookingResponse, AdminBookingResponse, BookingStatusHistoryResponse,
│   │                             #   DashboardStatsResponse, SlotBlockResponse, NotificationLogResponse,
│   │                             #   ContactInquiryResponse, FacilityResponse, ArenaConfigResponse,
│   │                             #   AdminLoginResponse, PagedResponse
│   └── mapper                    # BookingMapper, TurfMapper
│
├── service                       # BookingService, AvailabilityService, PricingService,
│                                 #   SlotBlockService, DashboardService, TurfService,
│                                 #   ConfigService, FacilityService, ContactService,
│                                 #   NotificationService, NotificationQueryService,
│                                 #   ArenaSettingsService, AdminAuthService, AuditService
│
├── controller
│   ├── publicapi                 # TurfController, BookingController, ConfigController, ContactController
│   ├── admin                     # AdminAuthController, AdminBookingController, AdminContactController,
│   │                             #   AdminDashboardController, AdminNotificationController,
│   │                             #   AdminSlotBlockController, AdminTurfController
│   └── SpaForwardingController.java   # forwards non-API routes to the SPA index.html
│
├── security                      # JwtTokenProvider, JwtAuthFilter, AdminPrincipal, SecurityUtil
│
├── exception                     # ApiException, ErrorCode, GlobalExceptionHandler
│
└── util                          # BookingCodeGenerator, DateTimeUtil, SlotTimeUtil
```

**Notes on the implemented layout (vs. the original design sketch):**

- Entities, enums, and repositories are grouped under `domain/` (not flat top-level packages).
- Bean-level validation is handled via Jakarta Validation annotations on request DTOs plus checks inside services; there is no separate `validation` package.
- WhatsApp messaging is implemented inside `NotificationService`/`NotificationQueryService` rather than a dedicated `integration.whatsapp` package.
- Configuration (CORS, error handling) is in `SecurityConfig`/`application*.yml`; there is no separate `CorsConfig`/`JacksonConfig`/`OpenApiConfig`.

**Future packages (not yet present):** `integration.payment`, `service.tournament`, `service.membership`, `service.report`

---

## 8. Service Layer Design

### 8.1 Service Interaction

```mermaid
flowchart LR
    BC[BookingController] --> BS[BookingService]
    BS --> AV[AvailabilityService]
    BS --> PR[PricingService]
    BS --> NS[NotificationService]
    BS --> AU[AuditService]
    AV --> SR[SlotReservationRepository]
    BS --> BR[BookingRepository]
    PR --> PRR[PricingRuleRepository]
```

| Service | Responsibility | Depends On |
|---------|----------------|------------|
| **TurfService** | CRUD turfs, images, facilities | TurfRepository |
| **PricingService** | Resolve hourly rate (weekday/weekend/override/membership) | PricingRuleRepository, ArenaSettings |
| **AvailabilityService** | Compute booked slots, available starts for 1–4 hrs | SlotReservationRepository |
| **BookingService** | Create, cancel, status updates, conflict checks | BookingRepository, AvailabilityService, PricingService, NotificationService |
| **SlotBlockService** | Admin manual blocks | SlotBlockRepository, reservation logic |
| **DashboardService** | Today stats, weekly revenue, turf breakdown | BookingRepository (aggregations) |
| **NotificationService** | Build WhatsApp URL/message, log delivery | NotificationLogRepository, ArenaSettings |
| **AdminAuthService** | Login, JWT, password hashing | AdminUserRepository |
| **ContactService** | Persist inquiries | ContactInquiryRepository |
| **AuditService** | Cross-cutting admin action logs | AuditLogRepository |

### 8.2 BookingService — Core Methods

| Method | Transaction | Notes |
|--------|-------------|-------|
| `createBooking(request)` | `@Transactional` | Inserts booking + reservations |
| `updateStatus(id, request, adminId)` | `@Transactional` | Releases slots on cancel |
| `deleteBooking(id, adminId)` | `@Transactional` | Admin only; prefer cancel |
| `getByCode(code)` | read-only | Public lookup |
| `searchBookings(filter, pageable)` | read-only | Admin |

### 8.3 AvailabilityService — Core Methods

| Method | Logic |
|--------|-------|
| `getBookedSlotIndices(turfId, date)` | Active reservations → indices |
| `getAvailableStarts(turfId, date, hours)` | Sliding window over 16 slots |
| `assertSlotsAvailable(turfId, date, range)` | Throws `SlotUnavailableException` |

### 8.4 DashboardService — Weekly Revenue

```sql
SELECT booking_date,
       SUM(total_amount) AS revenue,
       COUNT(*) AS booking_count
FROM bookings
WHERE status IN ('PENDING', 'CONFIRMED')
  AND booking_date BETWEEN :weekStart AND :weekEnd
GROUP BY booking_date
ORDER BY booking_date;
```

Revenue rule (matches demo): **Pending + Confirmed** count toward revenue; **Cancelled** excluded.

### 8.5 NotificationService — Phase 1

- Build message identical to demo `buildWhatsAppUrl()` format.
- Persist `notification_logs` row.
- Return URL to frontend (client opens `wa.me`).
- Phase 2: swap `WhatsAppClient` implementation to Meta Cloud API without changing `BookingService`.

---

## 9. Validation Rules

### 9.1 Booking Creation

| Rule | Error Code | HTTP |
|------|------------|------|
| Turf exists and `active=true` | `TURF_NOT_FOUND` | 404 |
| Date ≥ today (IST) | `DATE_IN_PAST` | 400 |
| Date ≤ today + `booking_window_days` | `DATE_OUT_OF_RANGE` | 400 |
| `hours` ∈ [1, `max_booking_hours`] | `INVALID_DURATION` | 400 |
| `start_slot_index + hours - 1` ≤ 15 | `SLOT_OUT_OF_RANGE` | 400 |
| All slots in range available | `SLOT_UNAVAILABLE` | 409 |
| `name` length ≥ 3 | `INVALID_NAME` | 400 |
| `mobile` matches `^[6-9]\d{9}$` | `INVALID_MOBILE` | 400 |
| No duplicate active booking same mobile+slot | `DUPLICATE_BOOKING` | 409 (optional) |

### 9.2 Status Transitions

| From | Allowed To |
|------|------------|
| PENDING | CONFIRMED, CANCELLED |
| CONFIRMED | CANCELLED |
| CANCELLED | *(terminal)* |

Invalid transition → `INVALID_STATUS_TRANSITION` (400).

### 9.3 Slot Block

| Rule | Notes |
|------|-------|
| Same slot range rules as booking | |
| Cannot block past dates | |
| Conflict with active reservations | 409 |
| `reason` required, max 200 chars | |

### 9.4 Admin Auth

| Rule | Notes |
|------|-------|
| BCrypt password | min 8 chars at creation |
| JWT expiry | 8 hours (configurable) |
| Role `OPERATOR` | bookings + blocks, no user management |
| Role `SUPER_ADMIN` | full access |

### 9.5 Bean Validation Annotations (DTO layer)

- `@NotBlank`, `@Size`, `@Pattern` on mobile
- `@FutureOrPresent` on date (custom IST validator)
- `@Min(1) @Max(4)` on hours
- Custom `@ValidSlotRange` class-level validator on booking requests

---

## 10. Future Extension Support

### 10.1 Extension Matrix

| Feature | Integration Point | Schema Impact |
|---------|-------------------|---------------|
| **Online Payments** | `PaymentService` after `createBooking`; webhook updates `payments` + `bookings.payment_status` | New `payments` table only |
| **Tournaments** | `TournamentMatchService` writes to `slot_reservations` | New tables; same reservation engine |
| **Membership** | `PricingService.applyMembershipDiscount()` | New tables; nullable `bookings.customer_id` |
| **Excel Reports** | `ReportService` async job → `report_exports` | New table; reads existing bookings |
| **WhatsApp API** | Replace `WhatsAppClient` adapter | `notification_logs.delivery_type=API` |
| **Multi-venue** | Add `venue_id` to `turfs`, `arena_settings` per venue | Nullable column migration |

### 10.2 Why Existing Tables Won't Break

| Decision | Benefit |
|----------|---------|
| `slot_reservations.source_type` polymorphism | Tournaments/blocks don't need booking table changes |
| Price snapshot on `bookings` | New pricing rules don't rewrite history |
| `payment_status` column early (default UNPAID) | Payments attach without migration |
| `customers` optional FK | Membership links gradually |
| `arena_settings` singleton | Global rules change without code deploy |
| API versioning `/api/v1` | New fields additive; v2 if needed |

### 10.3 Reporting Views (Future)

PostgreSQL views for Excel export without touching app tables:
- `vw_daily_revenue`
- `vw_turf_utilization`
- `vw_booking_pipeline`

---

## 11. Cross-Cutting Concerns

### 11.1 Security
| Area | Approach |
|------|----------|
| Admin API | JWT Bearer, HTTPS only |
| Public booking | Rate limit by IP (e.g. 10/min) |
| CORS | Allow frontend origin only |
| Secrets | Env vars: `JWT_SECRET`, `DB_URL`, WhatsApp tokens |

### 11.2 Observability
- Spring Actuator: `/actuator/health`
- Structured logging (booking_code, turf_id in MDC)
- Slow query log on availability endpoints

### 11.3 Migrations
- **Flyway** in `backend/src/main/resources/db/migration`:
  - `V1__create_turfs.sql`, `V2__create_turf_images.sql`, `V3__create_arena_settings.sql`,
    `V4__create_pricing_rules.sql`, `V5__create_admin_users.sql`, `V6__create_bookings.sql`,
    `V7__create_slot_reservations.sql`, `V8__create_slot_blocks.sql`, `V9__create_booking_status_history.sql`,
    `V10__create_notification_logs.sql`, `V11__create_contact_inquiries.sql`, `V12__create_audit_logs.sql`,
    `V13__create_facilities.sql`, `V14__seed_reference_data.sql`,
    `V15__create_users.sql`, `V16__create_otp_verifications.sql`
- Seed (`V14`): turfs, pricing rules, arena settings, default admin, facilities.
- `AdminSeeder` (config) ensures a default admin user exists on startup.
- `V15`/`V16` add the **customer accounts** and **WhatsApp OTP** tables — see §14.

### 11.4 Environment Profiles
Configured via `spring.profiles.active` (defaults to `dev` in `application.yml`).

| Profile | File | Use |
|---------|------|-----|
| `dev` | `application-dev.yml` | Local PostgreSQL, verbose SQL, stacktraces on request |
| `prod` | `application-prod.yml` | Hosted API + managed PostgreSQL, secrets from env, minimal logging |

---

## 12. Demo → Production Mapping

| Demo (`BookingContext`) | Production |
|-------------------------|------------|
| `addBooking()` | `POST /api/v1/bookings` |
| `updateStatus()` | `PATCH /api/v1/admin/bookings/{id}/status` |
| `removeBooking()` | `DELETE /api/v1/admin/bookings/{id}` |
| `getBookedSlots()` | `GET /api/v1/turfs/{slug}/availability` |
| `stats.todayRevenue` | `GET /api/v1/admin/dashboard/stats` |
| `BOOKED_DEMO_SLOTS` | `POST /api/v1/admin/slot-blocks` |
| `buildWhatsAppUrl()` | `NotificationService` → `whatsappUrl` in response |
| `localStorage ssa_bookings_v1` | PostgreSQL `bookings` |

---

## 13. Implementation Phases

| Phase | Scope |
|-------|-------|
| **1** | Maven project, Flyway schema, entities, turf + availability APIs |
| **2** | Booking create/cancel, slot reservations, conflict handling |
| **3** | Admin auth, dashboard stats (today + weekly), slot blocks |
| **4** | WhatsApp logging, contact inquiries, frontend API integration |
| **5** | Payments, tournaments, membership, reports (per priority) |

---

## 14. User Authentication & WhatsApp OTP (Phase 2)

Phase 2 adds **customer self-service accounts**: registration with **WhatsApp OTP mobile
verification**, password **login**, and OTP-based **password reset**. It reuses the existing
Spring Security + JWT + BCrypt foundation and the `RestClient`-based Meta WhatsApp Cloud API.

**New tables** (`V15`, `V16`)

| Table | Purpose |
|-------|---------|
| `users` | Customer accounts — `full_name`, `email` (unique), `mobile_number` (unique), `password_hash`, `is_mobile_verified`, `active`, timestamps |
| `otp_verifications` | WhatsApp OTPs — `mobile_number`, `otp_code` (BCrypt hash), `purpose`, `attempts`, `expires_at`, `used`, `created_at` |

**New endpoints** (`/api/v1/auth/**`, public)

| Method | Path | Purpose |
|--------|------|---------|
| POST | `/register` | Create unverified account + send OTP |
| POST | `/verify-otp` | Verify mobile, activate, auto-login |
| POST | `/resend-otp` | Re-issue OTP (registration/reset) |
| POST | `/login` | Password login (verified users) |
| POST | `/forgot-password` | Send reset OTP |
| POST | `/reset-password` | Verify OTP + set new password |

**OTP policy:** 6-digit code · 5-minute TTL · max 3 attempts · 60-second resend cool-down ·
codes stored as BCrypt hashes · only the newest code valid.

**Security update:** JWTs now carry a `type` claim (`USER`/`ADMIN`). `/api/v1/admin/**` now
requires `ROLE_ADMIN` (closing a prior gap where any authenticated token qualified); `/api/v1/auth/**`
is public; `/api/v1/user/**` requires `ROLE_USER`.

> **Full details, ER diagram, and sequence diagrams:** see
> [`USER_AUTHENTICATION.md`](./USER_AUTHENTICATION.md).

---

This architecture is aligned with the approved demo: same turfs, slot window (6 AM–10 PM, max 4 hours, 7-day window), weekend pricing (₹800/₹1000), booking statuses, and WhatsApp flow — with production-grade concurrency, admin security, and extension points for the roadmap features.
