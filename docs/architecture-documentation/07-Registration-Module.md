# 07 — Registration Module

> **Scope:** Customer sign-up (mobile + password) with **WhatsApp OTP mobile verification**, plus the closely related **forgot/reset password** OTP flow. Traced end to end and verified against source.

---

## 1. How Registration Actually Works

Registration is a **two-step, OTP-gated** flow:

1. **Register (step 1):** `POST /api/v1/auth/register` creates an *unverified* `users` row (with a BCrypt-hashed password) and dispatches a **6-digit OTP over WhatsApp**. Returns an **OTP challenge** (not a JWT).
2. **Verify OTP (step 2):** `POST /api/v1/auth/verify-otp` validates the code, flips `is_mobile_verified = true`, and **auto-logs the user in** by returning a JWT (`AuthResponse`).

OTP policy (from `OtpProperties`, `app.otp.*`): **6 digits, 5-minute TTL, max 3 attempts, 60-second resend cool-down.** Codes are stored **only as BCrypt hashes** in `otp_verifications`. When `app.whatsapp.enabled=false` (dev default) the code is **logged** instead of sent, so the flow is testable without Meta credentials.

The same OTP machinery powers **forgot password** (`OtpPurpose.PASSWORD_RESET`).

---

## 2. Components Involved

### Frontend (`frontend/src/`)

| File | Responsibility |
| --- | --- |
| `pages/Auth.jsx` | `register` / `verify` / `forgot` / `reset` views + handlers, resend cool-down timer. |
| `components/OtpInput.jsx` | 6-box OTP entry control. |
| `context/AuthContext.jsx` | `register`, `verifyOtp`, `resendOtp`, `forgotPassword`, `resetPassword`; persists session after verify. |
| `services/authService.js` | HTTP calls to `/auth/*`. |
| `lib/api.js` | `apiFetch` transport + `ApiError`. |

### Backend (`backend/src/main/java/in/maturfpark/`)

| File | Layer | Responsibility |
| --- | --- | --- |
| `controller/publicapi/AuthController.java` | Controller | `register`, `verify-otp`, `resend-otp`, `forgot-password`, `reset-password`. |
| `service/UserAuthService.java` | Service | Registration/verify/reset business rules. |
| `service/OtpService.java` | Service | Generate/verify OTP, TTL, attempts, cool-down. |
| `service/WhatsAppClient.java` | Service | Sends OTP via Meta WhatsApp Cloud API (or logs if disabled). |
| `security/JwtTokenProvider.java` | Security | Issues the JWT on successful verify. |
| `config/OtpProperties.java` | Config | `app.otp.*` policy knobs. |
| `config/WhatsAppProperties.java` | Config | `app.whatsapp.*` (enabled, url, token, template). |
| `config/AuthConfig.java` | Config | WhatsApp `RestClient` bean + enables OTP/WhatsApp/Google props. |
| `domain/entity/User.java` | Entity | `users` table. |
| `domain/entity/OtpVerification.java` | Entity | `otp_verifications` table (hashed code, attempts, expiry, used). |
| `domain/enums/OtpPurpose.java` | Enum | `REGISTRATION`, `PASSWORD_RESET`. |
| `domain/repository/UserRepository.java` | Repository | `findByMobileNumber`, `save`. |
| `domain/repository/OtpVerificationRepository.java` | Repository | Active-OTP lookups, `invalidateActive`. |
| `dto/request/RegisterRequest.java`, `VerifyOtpRequest.java`, `ResendOtpRequest.java`, `ForgotPasswordRequest.java`, `ResetPasswordRequest.java` | DTO | Request bodies. |
| `dto/response/OtpChallengeResponse.java` | DTO | Step-1 challenge (message, purpose, ttl, resend). |
| `dto/response/AuthResponse.java` | DTO | Step-2 auto-login token. |
| `dto/response/MessageResponse.java` | DTO | Reset-password confirmation. |
| `dto/mapper/UserMapper.java` | Mapper | `User` → `UserSummary`. |

---

## 3. Registration + Verify — Sequence Diagram

```mermaid
sequenceDiagram
    autonumber
    actor U as New Customer
    participant AJSX as Auth.jsx
    participant CTX as AuthContext.jsx
    participant AS as authService.js
    participant AC as AuthController
    participant UAS as UserAuthService
    participant PE as BCryptPasswordEncoder
    participant UR as UserRepository
    participant OS as OtpService
    participant OR as OtpVerificationRepository
    participant WA as WhatsAppClient
    participant DB as PostgreSQL
    participant JTP as JwtTokenProvider

    rect rgb(235,245,255)
    note over U,WA: Step 1 — Register (create unverified account + send OTP)
    U->>AJSX: full name, mobile, password → submit
    AJSX->>CTX: register(payload)
    CTX->>AS: authService.register(payload)
    AS->>AC: POST /api/v1/auth/register
    AC->>UAS: register(RegisterRequest)
    UAS->>UR: findByMobileNumber(mobile)
    UR->>DB: SELECT ... FROM users
    alt verified account already exists
        UAS-->>AC: throw ApiException(MOBILE_ALREADY_EXISTS)
    else new or unverified
        UAS->>PE: encode(password)
        UAS->>UR: save(User{verified=false, active=true})
        UR->>DB: INSERT/UPDATE users
        UAS->>OS: generateAndSend(mobile, REGISTRATION)
        OS->>OS: enforceResendCooldown()
        OS->>OR: invalidateActive(mobile, purpose)
        OS->>OR: save(OtpVerification{hash(code), expiresAt})
        OR->>DB: INSERT otp_verifications
        OS->>WA: sendOtp(mobile, code, REGISTRATION)
        WA-->>OS: dispatched (or logged if disabled)
        UAS-->>AC: OtpChallengeResponse
        AC-->>AS: 201 Created
        AS-->>AJSX: challenge (ttl, resendAvailableIn)
        AJSX->>U: switch to "verify" view, start cool-down
    end
    end

    rect rgb(235,255,240)
    note over U,JTP: Step 2 — Verify OTP (activate + auto-login)
    U->>AJSX: enter 6-digit OTP → submit
    AJSX->>CTX: verifyOtp(mobile, otp)
    CTX->>AS: authService.verifyOtp(mobile, otp)
    AS->>AC: POST /api/v1/auth/verify-otp
    AC->>UAS: verifyRegistrationOtp(request)
    UAS->>UR: findByMobileNumber(mobile)
    UAS->>OS: verify(mobile, REGISTRATION, otp)  [REQUIRES_NEW tx]
    OS->>OR: find latest unused OTP
    OS->>PE: matches(otp, storedHash)
    alt invalid/expired/max-attempts
        OS-->>UAS: OtpVerifyResult(non-success)
        UAS-->>AC: ensureSuccess → throw ApiException(OTP_*)
        AC-->>AJSX: error toast (attempts remaining)
    else success
        OS->>OR: mark used=true
        UAS->>UR: user.setMobileVerified(true), lastLoginAt
        UAS->>JTP: generateUserToken(id, mobile, fullName)
        JTP-->>UAS: JWT
        UAS-->>AC: AuthResponse(accessToken, user)
        AC-->>AJSX: 200 JSON
        AJSX->>CTX: applyAuth(res) → persist session
        AJSX->>U: navigate to app (logged in)
    end
    end
```

---

## 4. Step-by-Step

### 4.1 Step 1 — Register

`AuthController.register` returns **201 Created** with an `OtpChallengeResponse`:

```25:29:backend/src/main/java/in/maturfpark/controller/publicapi/AuthController.java
	@PostMapping("/register")
	@ResponseStatus(HttpStatus.CREATED)
	public OtpChallengeResponse register(@Valid @RequestBody RegisterRequest request) {
		return userAuthService.register(request);
	}
```

`UserAuthService.register` — note the **idempotent re-registration** rule: only a *verified* account blocks re-signup; an abandoned unverified account is refreshed and re-sent an OTP:

```39:63:backend/src/main/java/in/maturfpark/service/UserAuthService.java
	public OtpChallengeResponse register(RegisterRequest request) {
		String mobile = request.mobile().trim();

		User user = userRepository.findByMobileNumber(mobile).orElse(null);
		if (user != null && Boolean.TRUE.equals(user.getMobileVerified())) {
			throw new ApiException(ErrorCode.MOBILE_ALREADY_EXISTS);
		}

		if (user == null) {
			user = User.builder().mobileNumber(mobile).mobileVerified(false).active(true).build();
		}
		user.setFullName(request.fullName().trim());
		user.setPasswordHash(passwordEncoder.encode(request.password()));
		userRepository.save(user);

		otpService.generateAndSend(mobile, OtpPurpose.REGISTRATION);
		log.info("Registration OTP issued for {} (pending mobile verification)", mobile);

		return otpChallenge(OtpPurpose.REGISTRATION,
				"OTP sent to your WhatsApp number. Verify to activate your account.");
	}
```

### 4.2 OTP generation & dispatch

`OtpService.generateAndSend` runs in the caller's transaction, so a WhatsApp failure rolls back the whole registration:

```42:54:backend/src/main/java/in/maturfpark/service/OtpService.java
	public void generateAndSend(String mobileNumber, OtpPurpose purpose) {
		enforceResendCooldown(mobileNumber, purpose);
		otpRepository.invalidateActive(mobileNumber, purpose);

		String code = generateCode();
		OtpVerification otp = OtpVerification.builder().mobileNumber(mobileNumber).otpCode(passwordEncoder.encode(code))
				.purpose(purpose).attempts((short) 0).used(false)
				.expiresAt(OffsetDateTime.now().plusSeconds(otpProperties.ttlSeconds())).build();
		otpRepository.save(otp);

		whatsAppClient.sendOtp(mobileNumber, code, purpose);
	}
```

`WhatsAppClient.sendOtp` logs the code in dev, or posts a pre-approved **template** message to the Meta Cloud API in prod:

```36:41:backend/src/main/java/in/maturfpark/service/WhatsAppClient.java
	public void sendOtp(String mobileNumber, String code, OtpPurpose purpose) {
		if (!properties.enabled()) {
			log.warn("[WhatsApp DISABLED] OTP for {} [{}] = {} (enable app.whatsapp.enabled to dispatch)", mobileNumber,
					purpose, code);
			return;
		}
```

### 4.3 Step 2 — Verify OTP

`UserAuthService.verifyRegistrationOtp` verifies, marks the mobile verified, and builds the auto-login `AuthResponse`:

```68:83:backend/src/main/java/in/maturfpark/service/UserAuthService.java
	public AuthResponse verifyRegistrationOtp(VerifyOtpRequest request) {
		String mobile = request.mobile().trim();
		User user = userRepository.findByMobileNumber(mobile)
				.orElseThrow(() -> new ApiException(ErrorCode.USER_NOT_FOUND));

		if (Boolean.TRUE.equals(user.getMobileVerified())) {
			throw new ApiException(ErrorCode.MOBILE_ALREADY_VERIFIED);
		}

		OtpService.ensureSuccess(otpService.verify(mobile, OtpPurpose.REGISTRATION, request.otp()));

		user.setMobileVerified(true);
		user.setLastLoginAt(OffsetDateTime.now());
		return buildAuthResponse(user);
	}
```

**Why `OtpService.verify` runs in a `REQUIRES_NEW` transaction:** so the attempt counter / `used` flag persist even if the outer flow later rolls back. The result is returned (not thrown) so the caller maps it via the static `ensureSuccess`:

```62:97:backend/src/main/java/in/maturfpark/service/OtpService.java
	@Transactional(propagation = Propagation.REQUIRES_NEW)
	public OtpVerifyResult verify(String mobileNumber, OtpPurpose purpose, String code) {
		OtpVerification otp = otpRepository
				.findFirstByMobileNumberAndPurposeAndUsedFalseOrderByCreatedAtDesc(mobileNumber, purpose).orElse(null);

		if (otp == null) { return new OtpVerifyResult(OtpVerifyStatus.NOT_FOUND, 0); }
		if (otp.isExpired()) { otp.setUsed(true); otpRepository.save(otp); return new OtpVerifyResult(OtpVerifyStatus.EXPIRED, 0); }
		if (otp.getAttempts() >= otpProperties.maxAttempts()) { ... return new OtpVerifyResult(OtpVerifyStatus.MAX_ATTEMPTS, 0); }

		if (!passwordEncoder.matches(code, otp.getOtpCode())) {
			short attempts = (short) (otp.getAttempts() + 1);
			otp.setAttempts(attempts);
			int remaining = otpProperties.maxAttempts() - attempts;
			...
			return new OtpVerifyResult(OtpVerifyStatus.INVALID, remaining);
		}

		otp.setUsed(true);
		otpRepository.save(otp);
		return new OtpVerifyResult(OtpVerifyStatus.SUCCESS, 0);
	}
```

### 4.4 Resend

`AuthContext.resendOtp` → `POST /api/v1/auth/resend-otp`. `UserAuthService.resendOtp` re-issues for `REGISTRATION` (requires an existing, unverified account) or silently for `PASSWORD_RESET` (to avoid user enumeration). The cool-down is enforced by `OtpService.enforceResendCooldown`.

---

## 5. Forgot / Reset Password (OTP) — Diagram

```mermaid
sequenceDiagram
    autonumber
    actor U as Customer
    participant AJSX as Auth.jsx
    participant AS as authService.js
    participant AC as AuthController
    participant UAS as UserAuthService
    participant OS as OtpService
    participant WA as WhatsAppClient
    participant UR as UserRepository
    participant DB as PostgreSQL

    U->>AJSX: enter mobile (forgot view)
    AJSX->>AS: forgotPassword(mobile)
    AS->>AC: POST /api/v1/auth/forgot-password
    AC->>UAS: forgotPassword(request)
    UAS->>UR: findByMobileNumber + filter(active)
    alt account exists & active
        UAS->>OS: generateAndSend(mobile, PASSWORD_RESET)
        OS->>WA: sendOtp(...)
    end
    UAS-->>AC: OtpChallengeResponse (always success msg)
    AC-->>AJSX: switch to "reset" view
    U->>AJSX: enter OTP + new password
    AJSX->>AS: resetPassword({mobile, otp, newPassword})
    AS->>AC: POST /api/v1/auth/reset-password
    AC->>UAS: resetPassword(request)
    UAS->>OS: verify(mobile, PASSWORD_RESET, otp) → ensureSuccess
    UAS->>UR: user.setPasswordHash(encode(newPassword))
    UR->>DB: UPDATE users
    UAS-->>AC: MessageResponse("Password reset successful")
    AC-->>AJSX: 200 → back to login
```

`forgotPassword` deliberately always returns a success message (anti-enumeration):

```133:141:backend/src/main/java/in/maturfpark/service/UserAuthService.java
	public OtpChallengeResponse forgotPassword(ForgotPasswordRequest request) {
		String mobile = request.mobile().trim();
		userRepository.findByMobileNumber(mobile).filter(u -> Boolean.TRUE.equals(u.getActive()))
				.ifPresent(u -> otpService.generateAndSend(mobile, OtpPurpose.PASSWORD_RESET));

		return otpChallenge(OtpPurpose.PASSWORD_RESET,
				"If the number is registered, an OTP has been sent to your WhatsApp.");
	}
```

---

## 6. Data Model

### `users` (`domain/entity/User.java`)

| Column | Type | Notes |
| --- | --- | --- |
| `id` | bigserial | PK |
| `full_name` | varchar(120) | required |
| `email` | varchar(160) unique | optional (not collected at signup) |
| `mobile_number` | varchar(10) unique | identity |
| `password_hash` | varchar(255) | BCrypt |
| `is_mobile_verified` | boolean | flips true after OTP verify |
| `active` | boolean | default true |
| `profile_image_id` | bigint | FK-ish to media |
| `last_login_at`, `created_at`, `updated_at` | timestamptz | audit |

### `otp_verifications` (`domain/entity/OtpVerification.java`)

| Column | Type | Notes |
| --- | --- | --- |
| `id` | bigserial | PK |
| `mobile_number` | varchar(10) | recipient |
| `otp_code` | varchar(255) | **BCrypt hash** of the 6-digit code |
| `purpose` | varchar(20) | `REGISTRATION` / `PASSWORD_RESET` |
| `attempts` | smallint | incremented on wrong guess |
| `expires_at` | timestamptz | now + TTL (300s) |
| `used` | boolean | consumed / invalidated |
| `created_at` | timestamptz | for cool-down math |

---

## 7. Validation & Error Codes

| Stage | Client validation (`Auth.jsx`) | Server error codes |
| --- | --- | --- |
| Register | name ≥ 3, mobile `^[6-9]\d{9}$`, password ≥ 8 | `MOBILE_ALREADY_EXISTS` |
| Verify | 6-digit OTP | `USER_NOT_FOUND`, `MOBILE_ALREADY_VERIFIED`, `OTP_NOT_FOUND`, `OTP_EXPIRED`, `OTP_INVALID`, `OTP_MAX_ATTEMPTS` |
| Resend | — | `USER_NOT_FOUND`, `MOBILE_ALREADY_VERIFIED`, `OTP_RESEND_TOO_SOON` |
| Reset | OTP + new password ≥ 8 | `OTP_*`, `USER_NOT_FOUND` |

All map to RFC 7807 `ProblemDetail` via `GlobalExceptionHandler`; the frontend reads `code`/`detail` through `ApiError`.

---

## 8. Key Takeaways

1. Sign-up = **create unverified account → WhatsApp OTP → verify → auto-login (JWT)**.
2. OTP codes are **hashed at rest**, expire in 5 min, allow 3 attempts, 60s resend cool-down.
3. WhatsApp can be disabled in dev (code logged), keeping the flow fully testable.
4. Re-registration of an unverified number is **idempotent**; verified numbers are blocked.
5. Forgot-password reuses OTP and is **enumeration-safe**.
