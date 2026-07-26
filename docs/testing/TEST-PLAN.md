# MA Turf Park — Testing Plan / QA Flow

> **Project:** MA Turf Park (public turf-booking site + admin console + REST API)
> **Testers:** **Geetha** (Customer / Public side) & **Nithin** (Admin side + API / data integrity)
> **Version:** 1.0 · **Owner sign-off required before release.**

This document is written so **anyone** — not just developers — can run the tests. Each test case tells you exactly **what to do**, **what data to use**, and **what you should see**. Just follow the steps top to bottom and tick the boxes.

---

## Table of Contents

1. [Overview & Scope](#1-overview--scope)
2. [Test Environment Setup](#2-test-environment-setup)
3. [Entry & Exit Criteria](#3-entry--exit-criteria)
4. [Ownership Split](#4-ownership-split)
5. [Detailed Test Cases — Geetha (Customer / Public)](#5-detailed-test-cases--geetha-customer--public)
6. [Detailed Test Cases — Nithin (Admin + API / Data Integrity)](#6-detailed-test-cases--nithin-admin--api--data-integrity)
7. [Shared / Cross-Testing](#7-shared--cross-testing)
8. [Bug Reporting Template](#8-bug-reporting-template)
9. [Sign-Off Checklist](#9-sign-off-checklist)

---

## 1. Overview & Scope

**What this app does:** Customers browse turfs, register with a mobile number (verified by a WhatsApp OTP), log in, and book 1-hour slots (up to 4 hours) on a turf for a date within the next 7 days. Bookings start **Pending** and are confirmed/rejected by an admin over WhatsApp. Admins manage bookings, tournaments/events, users, gallery, settings and notifications from an admin console.

**In scope for this cycle:**

| Area | Included |
| --- | --- |
| Public site | Home (hero banner + announcement + event details), Gallery, Contact, responsive + dark mode |
| Auth | Customer registration + WhatsApp OTP, login, forgot/reset password, mobile-change OTP |
| Booking | Availability, slot selection, create booking, WhatsApp hand-off, My Bookings (track/cancel), Profile |
| Admin | Login/RBAC, Bookings mgmt, Tournaments/Events CRUD + publish + image upload + block slots, Users, Settings, Gallery/Media, Notifications, Dashboard |
| API | Status codes, validation errors, 401/403/404/409, double-booking, DB/Flyway sanity |

**Out of scope this cycle:** load/performance testing, live WhatsApp Cloud API delivery (dev logs the OTP instead), payment gateway (bookings are confirmed manually over WhatsApp), Docker/Nginx production deployment (`:8081`).

**High-priority focus areas (recently changed — test these first and hardest):**

- **HP-1** Home page hero banner + announcement layout (stats-strip overlap bug fixed).
- **HP-2** New Event/Tournament **Details page** at `/events/:id`.
- **HP-3** Tournament admin: create/edit/publish/unpublish/delete + poster/banner upload + display locations + block slots.
- **HP-4** Booking double-booking prevention + BookingService null-turf (NPE) fix.

---

## 2. Test Environment Setup

### 2.1 Prerequisites

- **Node.js 18+**, **Java 17 (JDK)**, **Maven 3.9+**
- **PostgreSQL 15+** running locally (database `maturfpark`)
- Modern browser (Chrome + Edge), plus a phone or browser device-emulation for mobile testing

### 2.2 Database

Default dev connection (from `backend/src/main/resources/application-dev.yml`):

| Setting | Value |
| --- | --- |
| URL | `jdbc:postgresql://localhost:5432/maturfpark` |
| Username | `maturfpark` |
| Password | `maturfpark` |

Flyway migrations (`V1__…` → `V14__seed_reference_data.sql`) run automatically on backend startup and create/seed all tables. **No manual SQL is needed.**

### 2.3 Start the backend (`:8080`)

```bash
cd backend
mvn spring-boot:run "-Dspring-boot.run.profiles=dev"
```

- API base URL: `http://localhost:8080/api/v1`
- Health check: open `http://localhost:8080/actuator/health` → should return `{"status":"UP"}`.
- **WhatsApp is disabled in dev**, so OTP codes are **printed in the backend console**. Watch for a line like:
  `[WhatsApp DISABLED] OTP for 9XXXXXXXXX [REGISTRATION] = 123456`
  Use that 6-digit code to complete OTP steps.

### 2.4 Start the frontend (`:5173`)

```bash
cd frontend
npm install
npm run dev
```

- App URL: `http://localhost:5173`
- Copy `frontend/.env.example` → `frontend/.env` and set:
  `VITE_API_BASE_URL=http://localhost:8080/api/v1`

### 2.5 Test accounts

| Account | How to get it | Credentials |
| --- | --- | --- |
| **Test Admin** | Seeded automatically at backend startup (`AdminSeeder`) | Mobile/username **`9655042238`** · Password **`Admin@123`** |
| **Test Customer** | Register a new one (Geetha's TC-G01) using any valid 10-digit mobile starting 6–9, then read the OTP from the backend console | e.g. `9000000001` / `Test@1234` |

### 2.6 How to reach the admin UI

- Public login page: `http://localhost:5173/login`. The single login form tries **customer** login first, and if that fails it **automatically retries as admin** — so entering the admin mobile + password logs you straight into the admin console.
- Direct admin login route: `http://localhost:5173/admin/login`.
- After login the admin lands on `http://localhost:5173/admin/dashboard`; the left sidebar links to Bookings, Tournaments, Users, Settings, Gallery, Block Slots, Notifications.

### 2.7 Useful API test tools

- Browser DevTools → Network tab (inspect status codes / JSON error bodies).
- Optional: Postman / `curl` for the API/negative cases (Nithin's section). Admin calls need an `Authorization: Bearer <token>` header — copy the token from the admin login response or from `localStorage` key `ssa_admin_token`.

---

## 3. Entry & Exit Criteria

### Entry criteria (before testing starts)

- [ ] Backend starts cleanly on `:8080`; `/actuator/health` is `UP`.
- [ ] Frontend runs on `:5173` and loads the Home page with no console errors.
- [ ] Flyway migrations applied (backend log shows `Successfully applied` migrations; tables exist).
- [ ] Test admin login works; a test customer can be registered.
- [ ] This test plan is shared with both testers and the build/commit under test is recorded.

### Exit criteria (before sign-off)

- [ ] All **High** priority test cases executed and **Pass**.
- [ ] No open **Blocker** or **Critical** bugs.
- [ ] All 4 high-priority focus areas (HP-1…HP-4) verified.
- [ ] Regression checklist (Section 7) passed after the recent fixes.
- [ ] Cross-testing done (each tester re-checked the other's critical flows).
- [ ] Both testers signed off (Section 9).

**Priority legend:** High = must pass to release · Med = important, fix soon · Low = minor/cosmetic.
**Status legend:** Pass · Fail · Blocked · N/T (not tested yet).

---

## 4. Ownership Split

| Owner | Area of responsibility | Test IDs | # Cases |
| --- | --- | --- | --- |
| **Geetha** | Customer / public side: Home + hero/announcement + event details, registration + WhatsApp OTP, customer login, booking flow, My Bookings, Profile (+ mobile-change OTP), Gallery, Contact, responsive/mobile + dark mode | `TC-G01` … `TC-G38` | **38** |
| **Nithin** | Admin side + API/data integrity: admin login/RBAC, Tournaments/Events CRUD + publish + image upload + block slots, Bookings management, Users, Settings, Gallery/media, Notifications, Dashboard, and API/negative testing (validation, 401/403/404/409, double-booking, Flyway/DB) | `TC-N01` … `TC-N40` | **40** |
| **Both** | Shared cross-testing, cross-browser, regression of recent fixes | `TC-S01` … `TC-S08` | **8** |

---

## 5. Detailed Test Cases — Geetha (Customer / Public)

> Owner: **Geetha** for every case in this section.

### 5.1 Home page, Hero & Announcement (High-priority HP-1)

| ID | Area | Steps | Test data | Expected result | Priority | Status |
| --- | --- | --- | --- | --- | --- | --- |
| TC-G01 | Home load | Open `http://localhost:5173/` | — | Hero section loads (default slideshow if no event banner), the 4-stat strip (Premium Arenas / Happy Players / Avg. Rating / Open Daily), Arenas, About, Facilities, Google Reviews, CTA all render; no console errors | High | ☐ |
| TC-G02 | Stats-strip overlap (regression) | Load Home on desktop **and** narrow the window / open on phone width | — | The glass stats strip sits neatly overlapping the bottom of the hero (`-mt-12`), **does not overlap or clip** the hero text or the announcement below it; layout looks correct at all widths | High | ☐ |
| TC-G03 | Hero banner shows only when eligible | Precondition (ask Nithin/admin): an event **published**, with **HOME_HERO** display location, a **Banner image**, and today within its display window | Event "Summer 5s Cup" | Hero background is replaced by the event banner image (slideshow dots hidden since single image) | High | ☐ |
| TC-G04 | Hero banner NOT shown when ineligible | Event is HOME_HERO but has **no banner image**, OR is **unpublished**, OR today is **outside** display window | — | Hero falls back to the default slideshow; no broken image | High | ☐ |
| TC-G05 | Announcement card | Precondition: an event published with **HOME_ANNOUNCEMENT** location, in window | — | An "Upcoming Tournament" card appears below the stats strip with poster (or trophy placeholder), title, formatted date, description | High | ☐ |
| TC-G06 | Announcement "View Details" → event page | On the announcement card click **View Details** | — | Navigates to `/events/{id}` and the Event Details page loads for that event | High | ☐ |
| TC-G07 | Announcement "Register Now" | Announcement for an event **with** a registration link → click **Register Now** | registrationLink set | Opens the external registration link in a **new tab**; no "Register Now" button shown when the link is empty | Med | ☐ |
| TC-G08 | No active event | Precondition: no published/in-window events | — | Home renders normally with the default hero slideshow and **no** announcement card (no empty box, no error) | Med | ☐ |

### 5.2 Event / Tournament Details page (High-priority HP-2)

| ID | Area | Steps | Test data | Expected result | Priority | Status |
| --- | --- | --- | --- | --- | --- | --- |
| TC-G09 | View active event details | Open `/events/{id}` for a published, in-window event (via View Details) | valid id | Page shows banner (or poster fallback) hero image, "Tournament" chip, title, formatted event date, description (line breaks preserved), and a "Back to Home" link | High | ☐ |
| TC-G10 | Register Now button | Open event details for an event **with** a registration link | registrationLink set | A **Register Now** button opens the external link in a new tab; "Contact Us" also present | High | ☐ |
| TC-G11 | Book a Slot fallback | Open event details for an event **without** a registration link | registrationLink empty | Instead of Register Now, a **Book a Slot** button links to `/booking` | High | ☐ |
| TC-G12 | Poster + banner both shown | Event has **both** a banner and a distinct poster | both set | Banner used as hero; the poster is shown lower under an "Event Poster" heading | Med | ☐ |
| TC-G13 | 404 for non-active event | Open `/events/{id}` for a **draft**, **expired**, out-of-window, or non-existent id | e.g. `/events/999999` | Friendly "Event not available" screen with a trophy icon and "Back to Home" button (no crash / no leaked draft) | High | ☐ |
| TC-G14 | Booking-page event notice → View Event | Precondition: event with **BOOKING_PAGE** location published. Open `/booking` | — | A notice banner shows the event title + date and a **View Event** link that opens `/events/{id}` | Med | ☐ |

### 5.3 Registration + WhatsApp OTP

| ID | Area | Steps | Test data | Expected result | Priority | Status |
| --- | --- | --- | --- | --- | --- | --- |
| TC-G15 | Register (happy path) | Go to `/register` (or Login → Register). Enter name, mobile, password → submit. Read OTP from backend console, enter it | Name `Geetha Test`, mobile `9000000001`, pwd `Test@1234` | Step 1 returns "OTP sent…"; after entering correct OTP the account is verified and **auto-logged-in** (redirected into the app) | High | ☐ |
| TC-G16 | Register validation | Submit with name < 3 chars, an invalid mobile (e.g. `12345`), and password < 8 chars | bad data | Inline client errors; server rejects with 400 if bypassed. Mobile must match `[6-9]` + 9 digits | High | ☐ |
| TC-G17 | Duplicate verified mobile | Register with a mobile that already belongs to a **verified** account | existing `9000000001` | Error **"mobile already exists"** (MOBILE_ALREADY_EXISTS); no OTP sent | Med | ☐ |
| TC-G18 | Wrong OTP + attempts | On verify, enter a wrong 6-digit code 3 times | `000000` | Each wrong try shows "invalid, N attempts remaining"; after 3, further tries report max-attempts | High | ☐ |
| TC-G19 | OTP resend cool-down | Click Resend OTP immediately, then again within 60s | — | First resend works (new code in console); a too-soon second resend is blocked (OTP_RESEND_TOO_SOON / 429) | Med | ☐ |
| TC-G20 | Forgot / reset password | `/forgot-password` → enter registered mobile → read OTP → set a new password → log in with it | mobile `9000000001` | Always shows a neutral "if the number is registered…" message; reset succeeds; new password logs in | Med | ☐ |

### 5.4 Customer Login

| ID | Area | Steps | Test data | Expected result | Priority | Status |
| --- | --- | --- | --- | --- | --- | --- |
| TC-G21 | Login (happy path) | `/login` → enter verified mobile + password → submit | `9000000001` / `Test@1234` | Logged in; redirected to home or the page you came from; navbar shows the account | High | ☐ |
| TC-G22 | Wrong password | Login with a correct mobile but wrong password | wrong pwd | Error "Invalid mobile or password" (401); no login | High | ☐ |
| TC-G23 | Unverified account login | Register but do NOT verify, then try to log in | unverified mobile | App routes you to the OTP verify view (MOBILE_NOT_VERIFIED) | Med | ☐ |
| TC-G24 | Auth-guarded pages | While logged out, open `/booking`, `/my-bookings`, `/profile` directly | — | Redirected to login (RequireAuth); after login you return to the requested page | High | ☐ |

### 5.5 Booking flow

| ID | Area | Steps | Test data | Expected result | Priority | Status |
| --- | --- | --- | --- | --- | --- | --- |
| TC-G25 | Availability + slot grid | Log in, open `/booking`, pick a turf and today's date | — | Live slot grid loads; legend shows Available / Booked / Blocked; grid auto-refreshes (~30s). Past hours for **today** are struck-through and not selectable | High | ☐ |
| TC-G26 | Create booking (happy path) | Choose turf, valid date (today…+7), duration (1–4 hrs), an available slot → Confirm & Send on WhatsApp | 2 hrs, evening slot | Confirmation modal with a booking code + summary; WhatsApp deep-link opens in a new tab; the slot then shows as booked on refresh | High | ☐ |
| TC-G27 | Booking window limits | Try a **past** date and a date **> 7 days** ahead | yesterday / +10 days | Date picker limits to today…+7; if forced, backend rejects (DATE_IN_PAST / DATE_OUT_OF_RANGE) | High | ☐ |
| TC-G28 | Booked/blocked slot cannot be selected | Click a red (booked) and a grey (blocked) slot | — | Not selectable; a toast explains "already booked" / "unavailable due to <reason>"; blocked reason (e.g. Tournament/Maintenance) is shown | Med | ☐ |
| TC-G29 | Duration changes valid starts | Switch duration 1→4 hrs and use the AM/Morning / PM/Evening filter | — | Slot options recompute so a multi-hour block fits the arena window (closes 22:00); the previously chosen start clears if it no longer fits | Med | ☐ |

### 5.6 My Bookings, Profile, Gallery, Contact, Responsive & Dark mode

| ID | Area | Steps | Test data | Expected result | Priority | Status |
| --- | --- | --- | --- | --- | --- | --- |
| TC-G30 | My Bookings — view/track/cancel | Open `/my-bookings`. View a booking's details. For an upcoming booking > 2h away, click Cancel → confirm. Also observe a booking after admin changes its status | own bookings | Upcoming vs History sections; live status badge (Pending/Confirmed/Rejected/Cancelled) refreshes (~20s); rejected shows the arena's reason; cancel only offered > 2h before start and releases the slot | High | ☐ |
| TC-G31 | Cancel too close to start | Try to cancel a booking whose slot starts in < 2 hours | slot within 2h | No Cancel button (or server blocks with a "more than 2 hours before" message) | Med | ☐ |
| TC-G32 | Profile edit (name + photo) | `/profile` → Edit Profile → change name, upload a JPG/PNG/WEBP under 5MB → Save | valid image | Name and avatar update and persist after reload; name must be 3–50 chars | Med | ☐ |
| TC-G33 | Profile photo — bad file | In Edit Profile, try a non-image (e.g. .pdf/.gif) and a > 5MB image | bad file, 6MB img | Toast: only JPG/PNG/WEBP; image must be 5MB or smaller; upload rejected | Med | ☐ |
| TC-G34 | Change mobile via OTP | In Edit Profile → Change Mobile → enter a new 10-digit number → Send OTP → read console OTP → Verify | new mobile | OTP sent to new number; on correct OTP the profile mobile updates; invalid number blocked client-side | Med | ☐ |
| TC-G35 | Gallery | Open `/gallery` | — | Public gallery images load from the API; images render (served via `/api/v1/media/{id}` or external URL); no broken thumbnails | Med | ☐ |
| TC-G36 | Contact form | Open `/contact`, submit a valid inquiry; then submit with missing/invalid fields | valid + invalid | Valid submit succeeds (201, success message); invalid submit shows validation errors | Med | ☐ |
| TC-G37 | Responsive / mobile | View Home, Booking (sticky mobile action bar + total), My Bookings, Event Details at phone width (or real phone) | — | Layouts adapt; no horizontal scroll/overlap; booking sticky bar shows total + Confirm; tap targets usable | High | ☐ |
| TC-G38 | Dark mode | Toggle theme (ThemeToggle) across Home, Booking, Event Details, Profile | — | Colors/contrast switch cleanly; text remains readable; preference persists on reload | Med | ☐ |

> Geetha total: **TC-G01 … TC-G38 = 38 test cases.** (Owner column = Geetha for all.)

---

## 6. Detailed Test Cases — Nithin (Admin + API / Data Integrity)

> Owner: **Nithin** for every case in this section.

### 6.1 Admin login & RBAC

| ID | Area | Steps | Test data | Expected result | Priority | Status |
| --- | --- | --- | --- | --- | --- | --- |
| TC-N01 | Admin login (happy path) | Go to `/admin/login` (or `/login`), enter admin mobile + password | `9655042238` / `Admin@123` | Logged in as admin; redirected to `/admin/dashboard`; token stored as `ssa_admin_token` | High | ☐ |
| TC-N02 | Admin login wrong creds | Enter wrong admin password | wrong pwd | 401 "Invalid username or password"; no access | High | ☐ |
| TC-N03 | Admin route guard (frontend) | While logged out, open `/admin/dashboard` directly | — | Redirected away (RequireAdmin); cannot see admin pages | High | ☐ |
| TC-N04 | RBAC on API (no token) | `curl`/Postman `GET http://localhost:8080/api/v1/admin/bookings` with **no** Authorization header | — | **401 Unauthorized** (RFC-7807 problem+json) | High | ☐ |
| TC-N05 | RBAC on API (customer token) | Call an `/api/v1/admin/**` endpoint using a **customer** JWT | customer token | **403 Forbidden** (wrong role) | High | ☐ |
| TC-N06 | Customer endpoint needs USER | `GET /api/v1/user/bookings` with no token / admin token | — | 401 without token; admin token is not ROLE_USER → 403 | Med | ☐ |

### 6.2 Tournaments / Events (High-priority HP-3)

| ID | Area | Steps | Test data | Expected result | Priority | Status |
| --- | --- | --- | --- | --- | --- | --- |
| TC-N07 | Create event (DRAFT) | Admin → Tournaments → Add. Fill title, description, event date, display from/until, choose display locations → Create | Title "Summer 5s Cup" | Event saved as **DRAFT**; appears in the admin list; **not** visible on the public site yet | High | ☐ |
| TC-N08 | Poster upload | In the modal, upload a **poster** (aspect 3/4) JPG/PNG/WEBP < 5MB | poster.jpg | Live preview shows; media id stored on the event | High | ☐ |
| TC-N09 | Banner upload | Upload a **banner** (aspect video) image | banner.png | Preview shows; banner id stored (used for Home hero / event page) | High | ☐ |
| TC-N10 | Image type/size guard | Try to upload a .gif / .pdf and a > 5MB image | bad files | Rejected: "Only JPG, PNG or WEBP…" and "Image must be 5 MB or smaller." (server enforces 5MB / type too → 4xx) | High | ☐ |
| TC-N11 | Replace / remove image | Upload an image, then Replace it, then Remove it before saving | — | Orphan upload made this session is cleaned up (best effort); no broken preview | Low | ☐ |
| TC-N12 | Display date validation | Set **Display From** after **Display Until** → save | from > until | Blocked with "Display from must be on or before until" (client) / EVENT_INVALID_DATES (server 4xx) | Med | ☐ |
| TC-N13 | Publish event | Open a draft → Publish. Confirm HOME_HERO/ANNOUNCEMENT/BOOKING_PAGE locations set as needed | — | Status → **PUBLISHED**; becomes visible on the chosen public locations; first publish triggers a WhatsApp broadcast (logged in dev) | High | ☐ |
| TC-N14 | Publish broadcast once | Unpublish then Publish the same event again | — | Re-publish does **not** re-broadcast (only first publish broadcasts) | Med | ☐ |
| TC-N15 | Block slots on publish | Create/edit an event with a block: choose turf, start & end time; Publish | Turf A, 18:00–20:00 | On the event date those hours show as **Blocked** in public booking availability (source TOURNAMENT) | High | ☐ |
| TC-N16 | Block validation | Provide only start (no end/turf), or end ≤ start | partial block | Rejected: "provide turf, start and end together" / "block end must be after start" | Med | ☐ |
| TC-N17 | Edit published re-syncs block | Edit a published event's block window and save | change hours | Old reservations released and new ones reserved; availability reflects the new window | Med | ☐ |
| TC-N18 | Unpublish frees slots | Unpublish a published event that blocked slots | — | Status → DRAFT; the previously blocked slots become **available** again | High | ☐ |
| TC-N19 | Delete event | Delete a draft and a published event | — | 204; event removed from list; any reserved slots released; audit recorded | Med | ☐ |
| TC-N20 | Public single-event API gate | `GET /api/v1/events/{id}` for a DRAFT / expired / out-of-window event, then for a published in-window one | ids | Draft/expired/out-of-window → **404 EVENT_NOT_FOUND**; active → 200 with details (verifies HP-2 backend) | High | ☐ |

### 6.3 Bookings management

| ID | Area | Steps | Test data | Expected result | Priority | Status |
| --- | --- | --- | --- | --- | --- | --- |
| TC-N21 | List & filter bookings | Admin → Bookings. Filter by turf, status, date range, and search text (name/mobile/code) | — | Paged list returns matching bookings; filters combine correctly; sorted newest first | High | ☐ |
| TC-N22 | Approve booking | Open a PENDING booking → Approve | pending booking | Status → CONFIRMED; customer's My Bookings reflects it on next poll; audit + history recorded | High | ☐ |
| TC-N23 | Reject booking (with reason) | Reject a PENDING booking with a reason | reason text | Status → REJECTED; slots **freed**; customer sees the reason in My Bookings | High | ☐ |
| TC-N24 | Invalid status transition | Try to move a CONFIRMED→PENDING or REJECTED→CONFIRMED (via API PATCH) | bad transition | 4xx INVALID_STATUS_TRANSITION; state unchanged | Med | ☐ |
| TC-N25 | Delete booking | Delete a booking | — | 204; booking gone; its slot reservations released | Med | ☐ |

### 6.4 Block Slots (manual), Users, Settings, Gallery, Notifications, Dashboard

| ID | Area | Steps | Test data | Expected result | Priority | Status |
| --- | --- | --- | --- | --- | --- | --- |
| TC-N26 | Manual block create/release | Admin → Block Slots → create a block (turf/date/start/hours/reason); then release it | Turf A, tomorrow | Blocked slots appear as unavailable in public availability; release frees them | Med | ☐ |
| TC-N27 | Block overlaps existing | Create a block over an already booked slot | conflicting | Rejected (SLOT_UNAVAILABLE) — cannot double-hold a slot | Med | ☐ |
| TC-N28 | Users list & activate/deactivate | Admin → Users. Toggle a customer's Active flag off | test customer | Deactivated user **cannot log in** afterwards; toggling back on restores login | Med | ☐ |
| TC-N29 | Settings update | Admin → Settings. Change booking window days / max hours / WhatsApp number → Save | window=5, max=3 | Saved; new limits reflected in booking availability + date picker; WhatsApp number used in deep-links | Med | ☐ |
| TC-N30 | Gallery/media manage | Admin → Gallery. Add an image (uploaded media or external URL); delete one | — | Added image appears in public `/gallery`; delete removes it | Med | ☐ |
| TC-N31 | Media delete while in use | Try to delete a media asset still used by an event poster/banner or gallery entry | in-use id | **409 MEDIA_IN_USE** — "used by an event or the gallery. Remove it there first." | Med | ☐ |
| TC-N32 | Notifications | Admin → Notifications. View the log; send a broadcast message | test message | Broadcast targets active, mobile-verified users; each send is logged (dev logs instead of real WhatsApp) | Low | ☐ |
| TC-N33 | Dashboard stats | Admin → Dashboard | — | Stat cards load (bookings counts/status breakdown, etc.); numbers match the Bookings list | Med | ☐ |

### 6.5 API / negative testing & data integrity (High-priority HP-4)

| ID | Area | Steps | Test data | Expected result | Priority | Status |
| --- | --- | --- | --- | --- | --- | --- |
| TC-N34 | Double-booking prevention | Create a booking for a slot; then attempt a second booking (API) for the **same** turf/date/overlapping hour. For a stronger check, fire two near-simultaneous create requests for the same slot | same slot twice | Exactly one succeeds (201). The other gets **409 SLOT_UNAVAILABLE** ("just booked by someone else"). DB partial unique index prevents any duplicate active reservation (verifies HP-4) | High | ☐ |
| TC-N35 | Null-turf NPE fix — view by code | Create a booking, then simulate its turf missing (e.g. delete/deactivate the turf row so `turfId` no longer resolves). Call `GET /api/v1/bookings/{bookingCode}` | orphaned booking | Returns 200 with booking details (turf fields null/blank) — **no 500 / NullPointerException** (verifies HP-4 fix) | High | ☐ |
| TC-N36 | Null-turf NPE fix — cancel own | With the same missing-turf booking, have the owning customer self-cancel via `POST /api/v1/user/bookings/{code}/cancel` | orphaned booking | Cancellation succeeds (or fails only on business rules like < 2h), and the response builds **without an NPE** on the missing turf | High | ☐ |
| TC-N37 | Body validation errors | POST create-booking / register with missing or malformed fields (blank name, bad mobile, hours out of 1–4, past date) | bad JSON | **400 VALIDATION_ERROR** with a clear per-field message (RFC-7807 problem+json) | High | ☐ |
| TC-N38 | Not-found paths | `GET /api/v1/bookings/{unknownCode}`, `GET /api/v1/turfs/{unknownSlug}/availability`, `GET /api/v1/admin/bookings/{unknownId}` | bad ids | Consistent **404** with `code` + `detail`; no stack trace leaked in dev responses beyond configured level | Med | ☐ |
| TC-N39 | Pagination bounds | `GET /api/v1/admin/bookings?page=-1&size=1000` | bad paging | **400** (page ≥ 0, size 1–200 enforced) | Low | ☐ |
| TC-N40 | Flyway / DB sanity | On backend startup, check logs; inspect DB | — | All migrations `V1…V14` applied with no failures; core tables exist (`users`, `admin_users`, `bookings`, `slot_reservations`, `events`, `media_assets`, `gallery_images`, `arena_settings`, `otp_verifications`, `notification_logs`, `audit_logs`); default admin seeded once | High | ☐ |

> Nithin total: **TC-N01 … TC-N40 = 40 test cases.** (Owner column = Nithin for all.)

---

## 7. Shared / Cross-Testing

Both testers do these together (or swap areas). Goal: each person re-tests the **other's critical flows** once, plus cross-browser and regression of the recent fixes.

### 7.1 Cross-testing (swap critical flows)

| ID | Flow | Primary owner | Cross-tester | Expected | Priority | Status |
| --- | --- | --- | --- | --- | --- | --- |
| TC-S01 | End-to-end booking (register → book → admin approve → customer sees Confirmed) | Geetha books | Nithin approves | Full loop works across both sides; statuses stay in sync | High | ☐ |
| TC-S02 | Event lifecycle visible to customer (admin publishes HOME_HERO + BOOKING_PAGE event → customer sees hero/announcement/notice + `/events/:id`) | Nithin publishes | Geetha verifies public | HP-1/HP-2/HP-3 all reflect on the public site; unpublish hides them | High | ☐ |
| TC-S03 | Nithin re-runs Geetha's booking + My Bookings cancel | Geetha | Nithin | Same results; slot released on cancel | Med | ☐ |
| TC-S04 | Geetha re-runs Nithin's event create/publish/unpublish | Nithin | Geetha | Same results; usable by a non-admin-expert | Med | ☐ |

### 7.2 Cross-browser & device

| ID | Check | Expected | Priority | Status |
| --- | --- | --- | --- | --- |
| TC-S05 | Run Home, Booking, Event Details, Admin login in **Chrome** and **Edge** | Consistent behavior/layout in both | High | ☐ |
| TC-S06 | Run Home + Booking on **mobile** (real phone or emulation) | Responsive, no overlap, sticky booking bar works | High | ☐ |

### 7.3 Regression checklist for the recent fixes

| ID | Regression item | Expected | Priority | Status |
| --- | --- | --- | --- | --- |
| TC-S07 | **Stats-strip overlap fix** (HP-1) | Stats strip overlaps hero cleanly; no overlap of hero text or announcement at desktop, tablet, and mobile widths, light + dark mode | High | ☐ |
| TC-S08 | **BookingService null-turf fix** (HP-4) | View-by-code and self-cancel work when a booking's turf is missing — no 500/NPE (re-confirm TC-N35 & TC-N36) | High | ☐ |

Also re-verify quickly: HP-2 `/events/:id` 404 for non-active events, and HP-3 publish/unpublish block-slot sync.

---

## 8. Bug Reporting Template

Log every defect using this format (in the tracker / shared sheet). Keep it short but reproducible.

```
Bug ID:        BUG-<sequential number>
Title:         <one-line summary, e.g. "Home stats strip overlaps announcement on mobile">
Reported by:   Geetha / Nithin
Date:          <YYYY-MM-DD>
Related Test:  <TC-Gxx / TC-Nxx / TC-Sxx>
Area:          <Home / Booking / Admin Events / API / ...>
Environment:   Frontend :5173, Backend :8080, Browser <Chrome/Edge + version>, Device <desktop/mobile>

Severity:      Blocker / Critical / Major / Minor / Cosmetic
Priority:      High / Med / Low

Steps to Reproduce:
  1. ...
  2. ...
  3. ...

Test Data:     <accounts, ids, files used>

Expected Result:
  <what should happen>

Actual Result:
  <what actually happened; include error code / message, e.g. 500, NPE, 409>

Evidence:      <screenshot(s) / screen recording / console log / network response body>
Status:        Open / In Progress / Fixed / Retest / Closed
```

**Severity guide:** Blocker = can't test/use the app · Critical = core flow broken (booking, login, publish) · Major = feature broken with a workaround · Minor = small functional issue · Cosmetic = visual only.

**Always attach a screenshot** for UI bugs and the **Network response body / backend console line** for API/500 bugs.

---

## 9. Sign-Off Checklist

Release is approved only when **both** testers complete their checklist and no Blocker/Critical bugs remain open.

### Geetha (Customer / Public side)

- [ ] All **High** priority customer cases (TC-G01–G38 highs) executed and Pass
- [ ] HP-1 Home hero + announcement + stats-strip overlap verified (TC-G02–G08)
- [ ] HP-2 Event Details `/events/:id` incl. 404 verified (TC-G09–G14)
- [ ] Registration + WhatsApp OTP, login, booking, My Bookings, Profile all Pass
- [ ] Responsive/mobile + dark mode Pass
- [ ] All my bugs logged with the template; no open Blocker/Critical in my areas
- [ ] Cross-tested Nithin's critical flows (TC-S02, TC-S04)

Name: **Geetha** ___________________  Build/commit: ____________  Date: __________  Result: ☐ Pass ☐ Pass w/ notes ☐ Fail

### Nithin (Admin + API / Data integrity)

- [ ] All **High** priority admin/API cases (TC-N01–N40 highs) executed and Pass
- [ ] HP-3 Tournament CRUD + publish/unpublish + image upload + block slots verified (TC-N07–N20)
- [ ] HP-4 Double-booking prevention + null-turf NPE fix verified (TC-N34–N36)
- [ ] RBAC (401/403), validation (400), not-found (404), conflict (409) all Pass
- [ ] Flyway/DB sanity Pass (TC-N40)
- [ ] All my bugs logged with the template; no open Blocker/Critical in my areas
- [ ] Cross-tested Geetha's critical flows (TC-S01, TC-S03)

Name: **Nithin** ___________________  Build/commit: ____________  Date: __________  Result: ☐ Pass ☐ Pass w/ notes ☐ Fail

### Joint sign-off

- [ ] Shared/cross-testing (TC-S01–S08) complete
- [ ] Entry & Exit criteria (Section 3) satisfied
- [ ] Final go / no-go decision recorded below

Decision: ☐ **GO** ☐ **NO-GO** — Notes: ______________________________________________

---

*End of MA Turf Park Testing Plan.*
