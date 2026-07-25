# 01 — Project Overview

> **Document status:** Verified against source code in `D:\AGENT\MA-turf-park` (backend package `in.maturfpark`, frontend `frontend/src`).
> Every fact below was confirmed by reading the actual project files. File paths are cited inline.

---

## 1. Project Name

**MA Turf Park** — a full-stack sports turf / arena online booking platform.

| Attribute | Value | Source |
|-----------|-------|--------|
| Maven groupId / artifactId | `in.maturfpark` / `maturf` | `backend/pom.xml` (lines 14–16) |
| Version | `1.0.0` | `backend/pom.xml` |
| Application name | `maturfpark-backend` | `backend/src/main/resources/application.yml` |
| Description | "MA Turf Park — unified backend + frontend (Phase 1)" | `backend/pom.xml` (line 18) |
| Frontend package | `ma-turf-park-frontend` v1.0.0 | `frontend/package.json` |
| Locale conventions | Timezone `Asia/Kolkata` (IST), currency INR | `application.yml` (`app.timezone`), `BookingService` |

---

## 2. Purpose

MA Turf Park is a **single-arena, multi-turf booking system**. It lets the public discover the turf facilities, check **hour-by-hour slot availability** for a chosen date, and **book a slot online**, while giving the arena owner an **admin dashboard** to approve/reject bookings, block slots for maintenance or tournaments, manage the gallery/events, broadcast WhatsApp notifications, and view business statistics.

The system is deployed as a **unified Spring Boot application** that serves both the REST API and the compiled React single-page app (SPA) from one artifact, with an alternative **containerised split deployment** (separate nginx frontend + backend + PostgreSQL) via Docker Compose.

---

## 3. Business Problem

Independent turf/arena operators typically manage bookings over phone calls and WhatsApp messages. This causes:

| Problem | How MA Turf Park solves it |
|---------|----------------------------|
| Double-booking of the same time slot | Slot reservations are persisted per hour with an **optimistic-lock `@Version` on `Booking`** and a `SlotReservationCoordinator`; `AvailabilityService.assertRangeAvailable(...)` re-checks every requested hour inside the booking transaction (`service/AvailabilityService.java`, `service/BookingService.java`, `domain/entity/Booking.java`). |
| No self-service visibility of free slots | Public `GET /api/v1/turfs/{slug}/availability?date=` returns booked, blocked, and available start times per duration (`controller/publicapi/TurfController.java`). |
| Manual identity / no verified customers | Customer registration with **WhatsApp OTP mobile verification**, login, and OTP password reset issue a stateless **JWT** (`controller/publicapi/AuthController.java`, `service/UserAuthService.java`, `service/OtpService.java`). |
| No booking lifecycle / audit trail | Bookings move through a controlled `PENDING → CONFIRMED / REJECTED / CANCELLED` state machine; each change is written to `booking_status_history` and `audit_logs` (`service/BookingService.java`, `service/AuditService.java`). |
| Owner cannot manage promotions/tournaments | Admin CRUD for events/tournaments with publish/unpublish and an auto-expiry scheduler (`controller/admin/AdminEventController.java`, `scheduler/EventLifecycleScheduler.java`). |
| Ad-hoc customer messaging | Notification logging + WhatsApp Cloud API broadcast (`service/NotificationService.java`, `service/WhatsAppClient.java`, `controller/admin/AdminNotificationController.java`). |

---

## 4. Features

Features below are **derived from the real controllers and React pages**, not assumed.

### 4.1 Public / Customer features

| Feature | REST endpoint(s) | Frontend page/route |
|---------|------------------|---------------------|
| Browse turfs + details | `GET /api/v1/turfs`, `GET /api/v1/turfs/{slug}` | `pages/Home.jsx`, `pages/TurfDetail.jsx` (`/turf/:slug`) |
| Slot availability by date | `GET /api/v1/turfs/{slug}/availability` | `pages/Booking.jsx` (`/booking`) |
| Create booking / lookup by code | `POST /api/v1/bookings`, `GET /api/v1/bookings/{bookingCode}` | `pages/Booking.jsx` |
| Arena slot config + facilities | `GET /api/v1/config/slots`, `GET /api/v1/facilities` | `data/facilities.js`, Home |
| Register + WhatsApp OTP verify | `POST /api/v1/auth/register`, `/verify-otp`, `/resend-otp` | `pages/Auth.jsx` (`/register`, `/verify-otp`) |
| Login | `POST /api/v1/auth/login` | `pages/Auth.jsx` (`/login`) |
| Forgot / reset password (OTP) | `POST /api/v1/auth/forgot-password`, `/reset-password` | `/forgot-password` |
| My bookings (upcoming/history) | `GET /api/v1/user/bookings` | `pages/MyBookings.jsx` (`/my-bookings`, `/booking-history`) |
| Self-cancel a booking | `POST /api/v1/user/bookings/{code}/cancel` | `MyBookings` |
| Profile view/update + photo + change mobile | `GET/PUT /api/v1/user/profile`, `POST /profile/image`, `/change-mobile/*` | `pages/Profile.jsx`, `components/EditProfileModal.jsx` |
| Gallery | `GET /api/v1/gallery` | `pages/Gallery.jsx` |
| Events / tournament details | `GET /api/v1/events/active`, `GET /api/v1/events/{id}` | `pages/EventDetails.jsx`, `components/EventAnnouncement.jsx` |
| Contact inquiry | `POST /api/v1/contact` | `pages/Contact.jsx` |
| Google reviews (live + fallback) | `GET /api/public/google-reviews` | `components/GoogleReviews.jsx` |
| Serve media images | `GET /api/v1/media/{id}` | `lib/api.js` `mediaUrl()` |

### 4.2 Admin features

All admin routes are under `/api/v1/admin/**` and require an `ADMIN` role JWT (`config/SecurityConfig.java`). The admin UI is a separate shell rendered under `/admin/**` (`frontend/src/App.jsx`).

| Feature | REST endpoint(s) | Frontend page |
|---------|------------------|---------------|
| Admin login | `POST /api/v1/admin/auth/login` | `pages/admin/AdminLogin.jsx` |
| Dashboard statistics | `GET /api/v1/admin/dashboard/stats` | `pages/admin/Dashboard.jsx` |
| Manage bookings (search/approve/reject/status/delete) | `GET/PATCH/POST/DELETE /api/v1/admin/bookings/**` | `pages/admin/Bookings.jsx` |
| Block slots (maintenance/tournament) | `GET/POST/DELETE /api/v1/admin/slot-blocks` | `pages/admin/BlockSlots.jsx` |
| Events / tournaments CRUD + publish | `/api/v1/admin/events/**` (`publish`, `unpublish`) | `pages/admin/Tournaments.jsx` |
| Gallery management | `GET/POST/DELETE /api/v1/admin/gallery` | `pages/admin/GalleryAdmin.jsx` |
| Notifications (logs + WhatsApp broadcast) | `GET /api/v1/admin/notifications`, `POST /broadcast` | `pages/admin/Notifications.jsx` |
| Users (list, activate/deactivate) | `GET /api/v1/admin/users`, `PATCH /{id}/active` | `pages/admin/Users.jsx` |
| Arena settings | `GET/PUT /api/v1/admin/settings` | `pages/admin/Settings.jsx` |
| Contact inquiries | `GET /api/v1/admin/contact-inquiries` | (admin) |
| Turf management | `GET /api/v1/admin/turfs` … | (admin) |
| Media upload/delete | `POST/DELETE /api/v1/admin/media/**` | `components/admin/ImageUpload.jsx` |

### 4.3 Background / cross-cutting features

- **Scheduled event expiry** — `@Scheduled(cron = "0 5 0 * * *", zone = "Asia/Kolkata")` in `scheduler/EventLifecycleScheduler.java` auto-expires published events past their display window (`@EnableScheduling` on `MaTurfParkApplication`).
- **Default SUPER_ADMIN seeding** on first startup (`config/AdminSeeder.java`, env-driven).
- **RFC 7807 Problem Details** error contract for all failures (`exception/GlobalExceptionHandler.java`, `exception/ProblemDetailFactory.java`).
- **Media stored as `bytea` in PostgreSQL** and streamed with 30-day cache headers (`controller/MediaController.java`).

---

## 5. High-Level Architecture

MA Turf Park is a **layered monolith**. The React SPA talks only to a versioned REST API (`/api/v1`); Spring MVC controllers delegate to a service layer that holds all business rules and transaction boundaries; services use Spring Data JPA repositories backed by PostgreSQL. A stateless JWT filter authenticates every request, and a scheduler runs time-based maintenance. In the packaged build the same Spring Boot process also serves the compiled SPA.

```mermaid
flowchart TB
    subgraph Browser["Client (Browser)"]
        SPA["React 18 SPA<br/>Vite + Tailwind + Context API<br/>native fetch (lib/api.js)"]
    end

    subgraph Boot["Spring Boot 3.3 Monolith (in.maturfpark)"]
        STATIC["Static SPA assets<br/>(dist/ copied into /static)"]
        SEC["JWT Security Filter<br/>(stateless, ADMIN/USER)"]
        subgraph Web["Web Layer — Spring MVC REST"]
            PUB["publicapi/* controllers"]
            USER["user/* controllers"]
            ADM["admin/* controllers"]
        end
        SVC["Service Layer<br/>Booking, Availability, Pricing,<br/>UserAuth, Otp, Notification, Event…"]
        REPO["Spring Data JPA Repositories"]
        SCHED["EventLifecycleScheduler<br/>(@Scheduled cron)"]
        INTEG["Integrations:<br/>WhatsAppClient, GooglePlacesService"]
    end

    DB[("PostgreSQL 16<br/>Flyway-managed schema")]
    WA["Meta WhatsApp Cloud API"]
    GP["Google Places API"]

    SPA -->|"HTTPS JSON /api/v1/**"| SEC
    SEC --> Web
    STATIC -.serves SPA.-> SPA
    Web --> SVC
    SVC --> REPO
    REPO --> DB
    SCHED --> SVC
    SVC --> INTEG
    INTEG --> WA
    INTEG --> GP
```

### Layer responsibilities

| Layer | Package / location | Responsibility |
|-------|--------------------|----------------|
| Client | `frontend/src` | Public site + admin UI; state via React Context; API calls via native `fetch` |
| Security | `in.maturfpark.security`, `config/SecurityConfig` | Stateless JWT auth, CORS, role authorization, RFC 7807 auth errors |
| Web (Controllers) | `in.maturfpark.controller.*` | HTTP mapping, request validation (`@Valid`), response shaping |
| Service | `in.maturfpark.service` | Business rules, transactions (`@Transactional`), orchestration, integrations |
| Persistence | `in.maturfpark.domain.repository` | Spring Data JPA repositories, JPA Specifications |
| Domain | `in.maturfpark.domain.entity` / `enums` | JPA entities + enums |
| Database | Flyway migrations `src/main/resources/db/migration/V1..V25` | PostgreSQL schema/constraints |

See **`02-Overall-Architecture.md`** for the deeper architecture-style analysis and **`03-Technology-Stack.md`** for the verified technology breakdown.
