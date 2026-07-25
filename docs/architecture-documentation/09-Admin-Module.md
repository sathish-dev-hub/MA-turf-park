# 09 — Admin Module

> **Scope:** The admin control center — authentication/authorization, bookings management, tournaments/events, users, arena settings, gallery/media, block slots, notifications, and dashboard stats. Traced end to end and verified against source.

---

## 1. Overview

The admin area lives under `/admin/**` on the frontend and `/api/v1/admin/**` on the backend.

- **Auth:** `POST /api/v1/admin/auth/login` (public) issues an `ADMIN`-typed JWT. Every other `/api/v1/admin/**` route requires `ROLE_ADMIN` (`SecurityConfig`).
- **Frontend gating:** `RequireAdmin` guards the admin routes; the admin JWT is stored under `ssa_admin_token` and auto-attached by `apiFetch({ auth: true })`.
- **Shell:** `components/admin/AdminLayout.jsx` renders the sidebar/header and an `<Outlet/>` for each admin page.
- **Default admin:** seeded at startup by `AdminSeeder` (`SUPER_ADMIN`) from `app.admin.default-*`.

### Route authorization (backend)

```43:49:backend/src/main/java/in/maturfpark/config/SecurityConfig.java
				.authorizeHttpRequests(auth -> auth.requestMatchers("/api/v1/admin/auth/**").permitAll()
						.requestMatchers("/api/v1/admin/**").hasRole("ADMIN").requestMatchers("/api/v1/auth/**")
						.permitAll().requestMatchers("/api/v1/user/**").hasRole("USER")
						.requestMatchers(HttpMethod.GET, "/api/v1/**").permitAll()
						.requestMatchers(HttpMethod.GET, "/api/public/**").permitAll()
						.requestMatchers(HttpMethod.POST, "/api/v1/bookings", "/api/v1/contact").permitAll()
						.requestMatchers("/actuator/health").permitAll().anyRequest().authenticated())
```

---

## 2. Admin Surface Map

| Frontend page (`frontend/src/pages/admin/`) | Service fn (`services/adminService.js`) | Backend controller | Service | Key endpoints |
| --- | --- | --- | --- | --- |
| `AdminLogin.jsx` | `login` | `AdminAuthController` | `AdminAuthService` | `POST /admin/auth/login` |
| `Dashboard.jsx` | `getStats` | `AdminDashboardController` | `DashboardService` | `GET /admin/dashboard/stats` |
| `Bookings.jsx` | `listBookings`, `updateBookingStatus`, `deleteBooking` | `AdminBookingController` | `BookingService` | `GET/PATCH/DELETE /admin/bookings` |
| `Tournaments.jsx` | `listEvents`, `createEvent`, `updateEvent`, `publishEvent`, `unpublishEvent`, `deleteEvent` | `AdminEventController` | `EventService` | `.../admin/events*` |
| `Users.jsx` | `listUsers`, `setUserActive` | `AdminUserController` | `AdminUserService` | `GET /admin/users`, `PATCH /admin/users/{id}/active` |
| `Settings.jsx` | `getSettings`, `updateSettings` | `AdminSettingsController` | `ArenaSettingsService` | `GET/PUT /admin/settings` |
| `GalleryAdmin.jsx` | `listGalleryImages`, `addGalleryImage`, `deleteGalleryImage`, `uploadMedia` | `AdminGalleryController`, `MediaController` | `GalleryService`, `MediaService` | `.../admin/gallery*`, `POST /admin/media` |
| `BlockSlots.jsx` | `listSlotBlocks`, `createSlotBlock`, `releaseSlotBlock` | `AdminSlotBlockController` | `SlotBlockService` | `.../admin/slot-blocks*` |
| `Notifications.jsx` | `listNotifications`, `broadcastNotification` | `AdminNotificationController` | `NotificationQueryService`, `NotificationService` | `.../admin/notifications*` |

Supporting components: `components/admin/AdminLayout.jsx`, `TournamentModal.jsx`, `BlockSlotModal.jsx`, `ImageUpload.jsx`. Frontend admin session lives in `context/BookingContext.jsx`.

---

## 3. Admin Auth & Authorization — Diagram

```mermaid
sequenceDiagram
    autonumber
    actor A as Admin
    participant AL as AdminLogin.jsx
    participant BC as BookingContext
    participant ADS as adminService.js
    participant API as lib/api.js
    participant JF as JwtAuthFilter
    participant AAC as AdminAuthController
    participant AAS as AdminAuthService
    participant AUR as AdminUserRepository
    participant JTP as JwtTokenProvider
    participant DB as PostgreSQL

    A->>AL: username(mobile) + password
    AL->>BC: login(username, password)
    BC->>ADS: adminService.login(...)
    ADS->>API: POST /admin/auth/login
    API->>AAC: (permitAll)
    AAC->>AAS: login(AdminLoginRequest)
    AAS->>AUR: findByUsername + filter(active)
    AUR->>DB: SELECT admin_users
    AAS->>AAS: passwordEncoder.matches(...)
    AAS->>JTP: generateToken(id, username, role)
    JTP-->>AAS: JWT (type=ADMIN)
    AAS-->>AAC: AdminLoginResponse
    AAC-->>API: 200 {accessToken, user}
    API-->>BC: setToken('ssa_admin_token')
    BC-->>AL: isAdmin=true → navigate /admin/dashboard

    note over A,DB: Every later /admin/** call carries Bearer token
    A->>API: apiFetch(..., { auth: true })
    API->>JF: Authorization: Bearer <jwt>
    JF->>JF: parse → AdminPrincipal + ROLE_ADMIN, ROLE_<role>
    JF->>DB: (no DB hit; claims only)
    JF-->>API: SecurityContext set → controller runs
```

`JwtAuthFilter` builds the admin authority set from the token's claims (no DB round-trip):

```62:69:backend/src/main/java/in/maturfpark/security/JwtAuthFilter.java
	private UsernamePasswordAuthenticationToken buildAdminAuthentication(Long id, Claims claims) {
		String username = claims.get("username", String.class);
		String role = claims.get("role", String.class);
		AdminPrincipal principal = new AdminPrincipal(id, username, role);
		List<SimpleGrantedAuthority> authorities = List.of(new SimpleGrantedAuthority("ROLE_ADMIN"),
				new SimpleGrantedAuthority("ROLE_" + role));
		return new UsernamePasswordAuthenticationToken(principal, null, authorities);
	}
```

---

## 4. Bookings Management

`AdminBookingController` offers filtered/paged search, status change, approve/reject shortcuts, and delete. `turfId` is the public **slug** (not DB id):

```30:75:backend/src/main/java/in/maturfpark/controller/admin/AdminBookingController.java
    @GetMapping
    public PagedResponse<AdminBookingResponse> search(
            @RequestParam(required = false) String turfId,
            @RequestParam(required = false) BookingStatus status,
            @RequestParam(required = false, name = "q") String query,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate dateFrom,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate dateTo,
            @RequestParam(defaultValue = "0") @Min(0) int page,
            @RequestParam(defaultValue = "20") @Min(1) @Max(200) int size) {
        ...
    }

    @PatchMapping("/{id}/status")
    public AdminBookingResponse updateStatus(@PathVariable Long id,
                                             @Valid @RequestBody UpdateBookingStatusRequest request) {
        return bookingService.updateStatus(id, request);
    }
```

`BookingService.updateStatus` enforces the allowed transition map, frees slots on `CANCELLED`/`REJECTED`, writes status history, and records an audit entry (see [`08-Booking-Module.md`](./08-Booking-Module.md) §5). The dashboard normalizes stats and remaps display statuses in `BookingContext`.

---

## 5. Tournaments / Events

`AdminEventController` provides full CRUD plus `publish`/`unpublish`. `EventService` implements a lifecycle (`DRAFT → PUBLISHED → EXPIRED`), optional **slot blocking** on the event date, and a **first-publish WhatsApp broadcast**:

```69:83:backend/src/main/java/in/maturfpark/service/EventService.java
	public EventResponse publish(Long id) {
		Event event = require(id);
		boolean wasPublished = event.getStatus() == EventStatus.PUBLISHED;
		event.setStatus(EventStatus.PUBLISHED);
		reserveSlots(event);
		event = eventRepository.save(event);
		auditService.record("EVENT_PUBLISH", "Event", event.getId(), Map.of("title", event.getTitle()));
		if (!wasPublished) {
			notificationService.broadcastEventPublished(event);
		}
		return toResponse(event);
	}
```

When an event blocks slots, `reserveSlots` inserts `SlotReservation` rows with source `TOURNAMENT` (via the same `SlotReservationCoordinator`), which then surface as *blocked* in availability. `unpublish`/`delete`/`expireOverdue` release them. A scheduler (`EventLifecycleScheduler`) periodically calls `expireOverdue`.

```mermaid
stateDiagram-v2
    [*] --> DRAFT: create
    DRAFT --> PUBLISHED: publish (reserve slots + broadcast once)
    PUBLISHED --> DRAFT: unpublish (release slots)
    PUBLISHED --> EXPIRED: expireOverdue (past event date)
    DRAFT --> [*]: delete
    PUBLISHED --> [*]: delete
    EXPIRED --> [*]: delete
```

---

## 6. Block Slots (Manual)

`AdminSlotBlockController` → `SlotBlockService.createBlock` reuses `AvailabilityService.assertRangeAvailable` and `SlotReservationCoordinator.reserve` with source `MANUAL_BLOCK`, so a manual block competes for the same reservation index as bookings and tournaments. Release deactivates the block and frees its reservations:

```71:82:backend/src/main/java/in/maturfpark/service/SlotBlockService.java
	public void releaseBlock(Long blockId) {
		SlotBlock block = slotBlockRepository.findById(blockId)
				.orElseThrow(() -> new ApiException(ErrorCode.SLOT_BLOCK_NOT_FOUND, "Slot block not found: " + blockId));
		if (Boolean.TRUE.equals(block.getActive())) {
			block.setActive(false);
			block.setReleasedAt(OffsetDateTime.now());
			slotReservationRepository.releaseBySource(ReservationSourceType.MANUAL_BLOCK, block.getId());
			slotBlockRepository.save(block);
			auditService.record("SLOT_BLOCK_RELEASE", "SlotBlock", block.getId(), Map.of());
		}
	}
```

---

## 7. Users

`AdminUserController` lists customers and toggles their active flag:

```17:25:backend/src/main/java/in/maturfpark/controller/admin/AdminUserController.java
	@GetMapping
	public List<AdminUserResponse> list() {
		return adminUserService.listAll();
	}

	@PatchMapping("/{id}/active")
	public AdminUserResponse setActive(@PathVariable Long id, @RequestParam boolean active) {
		return adminUserService.setActive(id, active);
	}
```

Deactivating a user (`active=false`) makes `UserAuthService.login` reject their sign-in (the `filter(active)` guard).

---

## 8. Settings (Arena)

`AdminSettingsController` exposes a single arena-settings singleton (`ArenaSettingsService`). These values drive booking rules elsewhere: `bookingWindowDays` (booking window), `maxBookingHours` (duration options + availability computation), `whatsappNumber` (deep-link target), open/close slot indices, contact info, timezone, currency.

```23:34:backend/src/main/java/in/maturfpark/controller/admin/AdminSettingsController.java
	@PutMapping
	public SettingsResponse update(@Valid @RequestBody SettingsRequest request) {
		return toResponse(arenaSettingsService.update(request));
	}
```

---

## 9. Gallery & Media

Two cooperating pieces:

- **Media** (`MediaController` → `MediaService`): binary upload stored as `bytea` in `media_assets`; served at `GET /api/v1/media/{id}` (frontend uses `mediaUrl(id)` from `lib/api.js`). Upload uses `apiUpload` (multipart, no JSON content-type).
- **Gallery** (`AdminGalleryController` → `GalleryService`): CRUD of `gallery_images` that reference either an uploaded media id or an external URL (`GalleryImageSource`). Public listing via `GalleryController`.

```25:35:backend/src/main/java/in/maturfpark/controller/admin/AdminGalleryController.java
	@PostMapping
	@ResponseStatus(HttpStatus.CREATED)
	public GalleryImageResponse add(@Valid @RequestBody GalleryImageRequest request) {
		return galleryService.add(request);
	}

	@DeleteMapping("/{id}")
	@ResponseStatus(HttpStatus.NO_CONTENT)
	public void delete(@PathVariable Long id) {
		galleryService.delete(id);
	}
```

---

## 10. Notifications

`AdminNotificationController` lists the `notification_logs` (paged, via `NotificationQueryService`) and triggers a broadcast via `NotificationService.broadcast`, which messages every **active, mobile-verified** customer over WhatsApp and logs each send:

```39:50:backend/src/main/java/in/maturfpark/service/NotificationService.java
	public int broadcast(String message) {
		List<User> recipients = userRepository.findByActiveTrueAndMobileVerifiedTrue();
		for (User user : recipients) {
			whatsAppClient.sendAnnouncement(user.getMobileNumber(), message);
			NotificationLog log = NotificationLog.builder().channel(NotificationChannel.WHATSAPP)
					.recipient(user.getMobileNumber()).messageBody(message)
					.deliveryType(NotificationDeliveryType.API).status(NotificationStatus.SENT).build();
			notificationLogRepository.save(log);
		}
		return recipients.size();
	}
```

---

## 11. Consolidated Admin Flow

```mermaid
flowchart LR
    subgraph FE["Admin Frontend (/admin)"]
        AL[AdminLogin.jsx] --> RG{RequireAdmin}
        RG --> LY[AdminLayout.jsx]
        LY --> P1[Dashboard]
        LY --> P2[Bookings]
        LY --> P3[Tournaments]
        LY --> P4[Users]
        LY --> P5[Settings]
        LY --> P6[Gallery]
        LY --> P7[BlockSlots]
        LY --> P8[Notifications]
    end
    P1 & P2 & P3 & P4 & P5 & P6 & P7 & P8 -->|apiFetch auth:true| SEC[JwtAuthFilter → ROLE_ADMIN]
    SEC --> CTRL["/api/v1/admin/** controllers"]
    CTRL --> SVC["Services (Booking/Event/AdminUser/ArenaSettings/Gallery/Media/SlotBlock/Notification/Dashboard)"]
    SVC --> REPO[Spring Data JPA repositories]
    REPO --> DB[(PostgreSQL)]
    SVC -.audit.-> AUD[AuditService → audit_logs]
    SVC -.whatsapp.-> WA[WhatsAppClient]
```

---

## 12. Key Takeaways

1. Admin JWTs are `type=ADMIN`; `ROLE_ADMIN` gates all `/api/v1/admin/**` except login.
2. Bookings, tournaments, and manual blocks **all** funnel occupancy through `SlotReservation` + `SlotReservationCoordinator`, so availability stays consistent across sources.
3. Publishing an event **reserves slots** and **broadcasts once**; unpublish/expire release the slots.
4. Media is stored as `bytea` and served by id; gallery entries reference media or external URLs.
5. Nearly every mutating admin action writes an `AuditService` record.
