-- One-time passwords delivered over WhatsApp for mobile verification and
-- password reset. `otp_code` stores a BCrypt HASH of the 6-digit code (never
-- the plaintext). `attempts` tracks failed verify tries so the service can
-- enforce the "max 3 attempts" rule; `expires_at` enforces the 5-minute TTL.
CREATE TABLE otp_verifications (
    id            BIGSERIAL PRIMARY KEY,
    mobile_number VARCHAR(10)  NOT NULL,
    otp_code      VARCHAR(255) NOT NULL,
    purpose       VARCHAR(20)  NOT NULL,
    attempts      SMALLINT     NOT NULL DEFAULT 0,
    expires_at    TIMESTAMPTZ  NOT NULL,
    used          BOOLEAN      NOT NULL DEFAULT FALSE,
    created_at    TIMESTAMPTZ  NOT NULL DEFAULT now(),
    CONSTRAINT ck_otp_purpose CHECK (purpose IN ('REGISTRATION', 'PASSWORD_RESET'))
);

-- Fast lookup of the latest OTP per mobile + purpose during verify / resend.
CREATE INDEX idx_otp_mobile_purpose ON otp_verifications (mobile_number, purpose, created_at DESC);
CREATE INDEX idx_otp_expires        ON otp_verifications (expires_at);
