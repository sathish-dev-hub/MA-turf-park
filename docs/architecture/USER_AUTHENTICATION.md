# MA Turf Park — User Authentication & WhatsApp OTP (Phase 2)

> Adds customer self-service accounts with **WhatsApp OTP mobile verification**,
> **login**, and **OTP-based password reset**. Built on Spring Security + JWT +
> BCrypt + PostgreSQL + Flyway, and the **Meta WhatsApp Cloud API** for OTP delivery.

- **Base package:** `in.maturfpark`
- **Public routes:** `/api/v1/auth/**` (permitted; no token required)
- **Token type:** JWT with a `type` claim (`USER` vs `ADMIN`) → `ROLE_USER` / `ROLE_ADMIN`
- **Status:** Implemented / backend build verified (`mvn compile` clean)

---

## Table of Contents

1. [Feature Summary](#1-feature-summary)
2. [OTP Rules](#2-otp-rules)
3. [Database Design & ER Diagram](#3-database-design--er-diagram)
4. [Sequence Diagrams](#4-sequence-diagrams)
5. [REST API Reference](#5-rest-api-reference)
6. [DTO Reference](#6-dto-reference)
7. [Security & JWT Changes](#7-security--jwt-changes)
8. [WhatsApp Cloud API Integration](#8-whatsapp-cloud-api-integration)
9. [Configuration Reference](#9-configuration-reference)
10. [New / Changed Files](#10-new--changed-files)
11. [Design Decisions](#11-design-decisions)

---

## 1. Feature Summary

| # | Feature | Flow |
|---|---------|------|
| 1 | **Registration** | Collect Full Name, Email, Mobile, Password, Confirm Password → create *unverified* account → send OTP |
| 2 | **Mobile Verification** | `Register → Send OTP (WhatsApp) → Enter OTP → Verify → Account active (auto-login)` |
| 3 | **Forgot Password** | `Enter Mobile → Send OTP (WhatsApp) → Verify OTP → Reset Password` |
| 4 | **Login** | Mobile + Password → (must be verified) → JWT |
| 5 | **Resend OTP** | Re-issue a code for `REGISTRATION` or `PASSWORD_RESET` (respects cool-down) |

---

## 2. OTP Rules

| Rule | Value | Where enforced |
|------|-------|----------------|
| Length | **6 digits** | `OtpService.generateCode()` (`app.otp.length`) |
| Validity | **5 minutes** | `expires_at`, `OtpVerification.isExpired()` (`app.otp.ttl-seconds`) |
| Max attempts | **3** | `otp_verifications.attempts` counter (`app.otp.max-attempts`) |
| Resend cool-down | **60 seconds** | `OtpService.enforceResendCooldown()` (`app.otp.resend-cooldown-seconds`) |
| Mobile uniqueness | **Unique** | `uq_users_mobile` constraint + service pre-check |
| Storage | **BCrypt hash** | `otp_code` stores a hash, never the plaintext |
| Single active code | **Newest only** | `invalidateActive()` marks older codes `used=true` before issuing |

---

## 3. Database Design & ER Diagram

### 3.1 New / changed tables

**`users`** (new — `V15__create_users.sql`)

| Column | Type | Notes |
|--------|------|-------|
| `id` | BIGSERIAL PK | |
| `full_name` | VARCHAR(120) NOT NULL | |
| `email` | VARCHAR(160) NOT NULL | `uq_users_email` |
| `mobile_number` | VARCHAR(10) NOT NULL | `uq_users_mobile`, CHECK `^[6-9][0-9]{9}$` |
| `password_hash` | VARCHAR(255) NOT NULL | BCrypt |
| `is_mobile_verified` | BOOLEAN NOT NULL DEFAULT FALSE | flipped TRUE after OTP verify |
| `active` | BOOLEAN NOT NULL DEFAULT TRUE | |
| `last_login_at` | TIMESTAMPTZ | |
| `created_at` / `updated_at` | TIMESTAMPTZ NOT NULL | |

**`otp_verifications`** (new — `V16__create_otp_verifications.sql`)

| Column | Type | Notes |
|--------|------|-------|
| `id` | BIGSERIAL PK | |
| `mobile_number` | VARCHAR(10) NOT NULL | |
| `otp_code` | VARCHAR(255) NOT NULL | **BCrypt hash** of the code |
| `purpose` | VARCHAR(20) NOT NULL | CHECK `('REGISTRATION','PASSWORD_RESET')` |
| `attempts` | SMALLINT NOT NULL DEFAULT 0 | for the max-3 rule |
| `expires_at` | TIMESTAMPTZ NOT NULL | 5-min TTL |
| `used` | BOOLEAN NOT NULL DEFAULT FALSE | |
| `created_at` | TIMESTAMPTZ NOT NULL DEFAULT now() | |

> **Note on the requested schema.** The prompt listed `otp_verifications(id, mobile_number,
> otp_code, purpose, expires_at, used, created_at)`. We added an `attempts` column because the
> "maximum 3 attempts" rule cannot be enforced without tracking tries. `otp_code` holds a BCrypt
> **hash** (security best practice). Since the `users` table did not previously exist, its
> `is_mobile_verified` column is created with the table (V15) rather than via a separate `ALTER`.

### 3.2 Updated ER Diagram

```mermaid
erDiagram
    USERS ||--o{ BOOKINGS : "places (bookings.customer_id, optional)"
    USERS {
        bigint id PK
        varchar full_name
        varchar email UK
        varchar mobile_number UK
        varchar password_hash
        boolean is_mobile_verified
        boolean active
        timestamptz last_login_at
        timestamptz created_at
        timestamptz updated_at
    }
    OTP_VERIFICATIONS {
        bigint id PK
        varchar mobile_number
        varchar otp_code
        varchar purpose
        smallint attempts
        timestamptz expires_at
        boolean used
        timestamptz created_at
    }
    BOOKINGS {
        bigint id PK
        varchar booking_code UK
        bigint turf_id FK
        bigint customer_id
        varchar customer_mobile
        varchar status
    }
    ADMIN_USERS {
        bigint id PK
        varchar username UK
        varchar password_hash
        varchar role
    }
```

> `OTP_VERIFICATIONS` links to `USERS` **by `mobile_number` (business key)**, not a hard FK,
> because a code is issued during registration/reset before or independently of an active session.
> `BOOKINGS.customer_id` remains a soft link so guest (WEB/ADMIN/WHATSAPP) bookings still work.

---

## 4. Sequence Diagrams

### 4.1 Registration + Mobile Verification

```mermaid
sequenceDiagram
    participant U as User
    participant FE as Frontend
    participant AC as AuthController
    participant UAS as UserAuthService
    participant OS as OtpService
    participant WA as WhatsAppClient
    participant DB as PostgreSQL

    U->>FE: Full Name, Email, Mobile, Password, Confirm
    FE->>AC: POST /api/v1/auth/register
    AC->>UAS: register(request)
    UAS->>UAS: validate + passwords match
    UAS->>DB: unique email & mobile? create user (is_mobile_verified=false)
    UAS->>OS: generateAndSend(mobile, REGISTRATION)
    OS->>OS: cooldown check + invalidate old codes
    OS->>DB: save OTP (BCrypt hash, expires in 5m)
    OS->>WA: sendOtp(mobile, code)
    WA-->>U: WhatsApp OTP (or dev log)
    AC-->>FE: 201 OtpChallengeResponse (expiry, resend timer)

    U->>FE: Enter 6-digit OTP
    FE->>AC: POST /api/v1/auth/verify-otp
    AC->>UAS: verifyRegistrationOtp(request)
    UAS->>OS: verifyOrThrow(mobile, REGISTRATION, otp)
    OS->>DB: check latest unused code (expiry/attempts/match)
    OS-->>UAS: SUCCESS
    UAS->>DB: user.is_mobile_verified = true
    UAS-->>AC: AuthResponse (JWT + user)
    AC-->>FE: 200 accessToken (auto-login)
```

### 4.2 Resend OTP

```mermaid
sequenceDiagram
    participant FE as Frontend
    participant AC as AuthController
    participant UAS as UserAuthService
    participant OS as OtpService
    participant DB as PostgreSQL

    FE->>AC: POST /api/v1/auth/resend-otp {mobile, purpose}
    AC->>UAS: resendOtp(request)
    UAS->>OS: generateAndSend(mobile, purpose)
    OS->>DB: latest code created < 60s ago?
    alt within cool-down
        OS-->>FE: 429 OTP_RESEND_TOO_SOON (wait N s)
    else allowed
        OS->>DB: invalidate old + save new code
        OS-->>FE: 200 OtpChallengeResponse
    end
```

### 4.3 Login

```mermaid
sequenceDiagram
    participant U as User
    participant FE as Frontend
    participant AC as AuthController
    participant UAS as UserAuthService
    participant DB as PostgreSQL

    U->>FE: Mobile + Password
    FE->>AC: POST /api/v1/auth/login
    AC->>UAS: login(request)
    UAS->>DB: find user by mobile (active)
    UAS->>UAS: BCrypt.matches(password)
    alt not verified
        UAS-->>FE: 403 MOBILE_NOT_VERIFIED
    else ok
        UAS->>DB: last_login_at = now
        UAS-->>FE: 200 AuthResponse (JWT + user)
    end
```

### 4.4 Forgot / Reset Password

```mermaid
sequenceDiagram
    participant U as User
    participant FE as Frontend
    participant AC as AuthController
    participant UAS as UserAuthService
    participant OS as OtpService
    participant WA as WhatsAppClient
    participant DB as PostgreSQL

    U->>FE: Enter Mobile
    FE->>AC: POST /api/v1/auth/forgot-password
    AC->>UAS: forgotPassword(request)
    UAS->>DB: find user (active) by mobile
    opt user exists
        UAS->>OS: generateAndSend(mobile, PASSWORD_RESET)
        OS->>WA: sendOtp(mobile, code)
        WA-->>U: WhatsApp OTP
    end
    AC-->>FE: 200 generic "OTP sent if registered" (anti-enumeration)

    U->>FE: Enter OTP + New Password + Confirm
    FE->>AC: POST /api/v1/auth/reset-password
    AC->>UAS: resetPassword(request)
    UAS->>UAS: passwords match?
    UAS->>OS: verifyOrThrow(mobile, PASSWORD_RESET, otp)
    OS-->>UAS: SUCCESS
    UAS->>DB: user.password_hash = BCrypt(new)
    UAS-->>FE: 200 MessageResponse
```

---

## 5. REST API Reference

Base path `/api/v1/auth` — all public. Errors follow RFC-7807 `ProblemDetail` with a `code`.

| Method | Path | Body (DTO) | Success | Purpose |
|--------|------|-----------|---------|---------|
| POST | `/register` | `RegisterRequest` | `201` `OtpChallengeResponse` | Create unverified account + send OTP |
| POST | `/verify-otp` | `VerifyOtpRequest` | `200` `AuthResponse` | Verify mobile, activate, auto-login |
| POST | `/resend-otp` | `ResendOtpRequest` | `200` `OtpChallengeResponse` | Re-issue OTP (registration/reset) |
| POST | `/login` | `UserLoginRequest` | `200` `AuthResponse` | Password login (verified users) |
| POST | `/forgot-password` | `ForgotPasswordRequest` | `200` `OtpChallengeResponse` | Send password-reset OTP |
| POST | `/reset-password` | `ResetPasswordRequest` | `200` `MessageResponse` | Verify OTP + set new password |

### Error codes

| Code | HTTP | When |
|------|------|------|
| `VALIDATION_ERROR` | 400 | Bean validation failed (bad email/mobile/password, OTP not 6 digits, passwords mismatch) |
| `PASSWORD_MISMATCH` | 400 | password ≠ confirmPassword |
| `EMAIL_ALREADY_EXISTS` | 409 | Email already registered |
| `MOBILE_ALREADY_EXISTS` | 409 | Mobile already registered |
| `MOBILE_ALREADY_VERIFIED` | 409 | Verify/resend on an already-verified mobile |
| `OTP_NOT_FOUND` | 400 | No active OTP to verify |
| `OTP_INVALID` | 400 | Wrong code (message includes attempts remaining) |
| `OTP_EXPIRED` | 400 | Code older than 5 minutes |
| `OTP_MAX_ATTEMPTS` | 429 | 3 wrong tries reached |
| `OTP_RESEND_TOO_SOON` | 429 | Resend within 60s |
| `MOBILE_NOT_VERIFIED` | 403 | Login before verification |
| `UNAUTHORIZED` | 401 | Bad login credentials |
| `USER_NOT_FOUND` | 404 | Unknown mobile (verify/registration-resend) |
| `WHATSAPP_SEND_FAILED` | 502 | Meta Cloud API dispatch error |

### Example — Register

```http
POST /api/v1/auth/register
Content-Type: application/json

{
  "fullName": "Arun Kumar",
  "email": "arun@example.com",
  "mobile": "9876543210",
  "password": "Str0ngPass",
  "confirmPassword": "Str0ngPass"
}
```
```json
201 Created
{
  "message": "OTP sent to your WhatsApp number. Verify to activate your account.",
  "purpose": "REGISTRATION",
  "expiresInSeconds": 300,
  "resendAvailableInSeconds": 60
}
```

### Example — Verify OTP (auto-login)

```http
POST /api/v1/auth/verify-otp
{ "mobile": "9876543210", "otp": "482915" }
```
```json
200 OK
{
  "accessToken": "eyJhbGciOiJIUzI1NiJ9...",
  "expiresIn": 28800,
  "user": { "id": 12, "fullName": "Arun Kumar", "email": "arun@example.com",
            "mobileNumber": "9876543210", "mobileVerified": true }
}
```

---

## 6. DTO Reference

**Requests** (`in.maturfpark.dto.request`)

| DTO | Fields (validation) |
|-----|---------------------|
| `RegisterRequest` | `fullName` (3–120), `email` (@Email), `mobile` (`^[6-9]\d{9}$`), `password` (8–72), `confirmPassword`; `@AssertTrue` passwords match |
| `VerifyOtpRequest` | `mobile`, `otp` (`^\d{6}$`) |
| `ResendOtpRequest` | `mobile`, `purpose` (enum `OtpPurpose`) |
| `UserLoginRequest` | `mobile`, `password` |
| `ForgotPasswordRequest` | `mobile` |
| `ResetPasswordRequest` | `mobile`, `otp`, `newPassword` (8–72), `confirmPassword`; `@AssertTrue` match |

**Responses** (`in.maturfpark.dto.response`)

| DTO | Fields |
|-----|--------|
| `AuthResponse` | `accessToken`, `expiresIn`, `user{ id, fullName, email, mobileNumber, mobileVerified }` |
| `OtpChallengeResponse` | `message`, `purpose`, `expiresInSeconds`, `resendAvailableInSeconds` |
| `MessageResponse` | `message` |

---

## 7. Security & JWT Changes

- **`JwtTokenProvider`** now stamps a `type` claim: `ADMIN` (existing `generateToken`) or `USER`
  (new `generateUserToken(userId, mobile, fullName)`).
- **`JwtAuthFilter`** branches on `type`:
  - `USER` → `UserPrincipal(id, mobile, fullName)` + authority `ROLE_USER`.
  - `ADMIN` (or legacy tokens with no `type`) → `AdminPrincipal` + `ROLE_ADMIN` **and** `ROLE_<role>`.
- **`SecurityConfig`** authorization tightened:
  - `/api/v1/admin/**` now requires **`ROLE_ADMIN`** (previously only `authenticated()`, which a
    user token would have satisfied — this closes that gap).
  - `/api/v1/auth/**` → `permitAll`; `/api/v1/user/**` → `ROLE_USER` (reserved for future user area).
- **`SecurityUtil`** adds `currentUser()` / `currentUserId()` alongside the admin helpers.
- Passwords and OTPs are hashed with the shared **`BCryptPasswordEncoder`** bean.

---

## 8. WhatsApp Cloud API Integration

`WhatsAppClient` (`service` package) posts to the Meta Graph endpoint
`{apiBaseUrl}/{apiVersion}/{phoneNumberId}/messages` using Spring's `RestClient` with a
`Bearer` access token, sending a **template** message (Meta requires templates for
business-initiated messages) whose body has one `{{1}}` parameter — the OTP.

```json
{
  "messaging_product": "whatsapp",
  "to": "919876543210",
  "type": "template",
  "template": {
    "name": "otp_verification",
    "language": { "code": "en_US" },
    "components": [
      { "type": "body", "parameters": [ { "type": "text", "text": "482915" } ] }
    ]
  }
}
```

- **Dev mode:** with `app.whatsapp.enabled=false` (default) the client **logs** the OTP
  (`[WhatsApp DISABLED] OTP for ... = ......`) instead of calling Meta, so the whole flow is
  testable without credentials.
- **Prod:** set `WHATSAPP_ENABLED=true` plus `WHATSAPP_PHONE_NUMBER_ID`, `WHATSAPP_ACCESS_TOKEN`,
  and a `WHATSAPP_TEMPLATE_NAME` matching a pre-approved template. The 10-digit mobile is prefixed
  with `default-country-code` (91).
- A dispatch failure raises `WHATSAPP_SEND_FAILED` (502). Because sending happens inside the
  registration transaction, a failure rolls back the just-created account (atomic).

---

## 9. Configuration Reference

```yaml
app:
  otp:
    length: 6                    # OTP_LENGTH
    ttl-seconds: 300             # OTP_TTL_SECONDS (5 min)
    max-attempts: 3              # OTP_MAX_ATTEMPTS
    resend-cooldown-seconds: 60  # OTP_RESEND_COOLDOWN_SECONDS
  whatsapp:
    enabled: false               # WHATSAPP_ENABLED (true in prod)
    api-base-url: https://graph.facebook.com
    api-version: v21.0
    phone-number-id: ""          # WHATSAPP_PHONE_NUMBER_ID
    access-token: ""             # WHATSAPP_ACCESS_TOKEN (secret)
    template-name: otp_verification
    template-language: en_US
    default-country-code: "91"
```

---

## 10. New / Changed Files

**New**

```
resources/db/migration/V15__create_users.sql
resources/db/migration/V16__create_otp_verifications.sql
domain/enums/OtpPurpose.java
domain/entity/User.java
domain/entity/OtpVerification.java
domain/repository/UserRepository.java
domain/repository/OtpVerificationRepository.java
config/OtpProperties.java
config/WhatsAppProperties.java
config/AuthConfig.java                     (@EnableConfigurationProperties + RestClient bean)
security/UserPrincipal.java
dto/request/{Register,VerifyOtp,ResendOtp,UserLogin,ForgotPassword,ResetPassword}Request.java
dto/response/{AuthResponse,OtpChallengeResponse,MessageResponse}.java
dto/mapper/UserMapper.java
service/WhatsAppClient.java
service/OtpService.java
service/UserAuthService.java
controller/publicapi/AuthController.java
```

**Changed**

```
security/JwtTokenProvider.java   (type claim + generateUserToken)
security/JwtAuthFilter.java      (branch ADMIN vs USER principal/authorities)
security/SecurityUtil.java       (currentUser / currentUserId)
config/SecurityConfig.java       (ROLE_ADMIN on /admin/**, /auth/** public, /user/** ROLE_USER)
exception/ErrorCode.java         (auth/OTP error codes)
resources/application.yml        (app.otp + app.whatsapp)
```

---

## 11. Design Decisions

1. **Account created before verification** (`is_mobile_verified=false`) — matches the schema
   (the flag lives on `users`) and lets "resend" work without a temp store. Verification flips the
   flag; login is blocked until then (`MOBILE_NOT_VERIFIED`).
2. **`verify()` runs in `REQUIRES_NEW`** so the `attempts` increment / `used` flag **persist even
   when the calling flow throws** — otherwise the rollback would erase the attempt count and defeat
   the max-3 rule.
3. **OTP stored as BCrypt hash** — a DB leak never exposes live codes.
4. **Only the newest code is valid** — issuing invalidates prior codes for that mobile+purpose.
5. **Anti-enumeration on forgot-password** — always returns a generic success; the OTP is sent only
   if the account exists.
6. **`type` claim on JWT** keeps one token scheme for both admins and users while enforcing distinct
   roles, and fixes the prior gap where any authenticated token could reach `/admin/**`.
7. **WhatsApp disabled by default** — OTP is logged in dev, so the flow is testable without Meta
   credentials; flip one flag for prod.
```
