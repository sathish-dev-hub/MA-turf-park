-- Customer accounts (self-service registration + login).
-- `is_mobile_verified` starts FALSE and is flipped TRUE only after WhatsApp OTP
-- verification (see V16 / OtpService). Mobile number is globally unique.
CREATE TABLE users (
    id                 BIGSERIAL PRIMARY KEY,
    full_name          VARCHAR(120) NOT NULL,
    email              VARCHAR(160) NOT NULL,
    mobile_number      VARCHAR(10)  NOT NULL,
    password_hash      VARCHAR(255) NOT NULL,
    is_mobile_verified BOOLEAN      NOT NULL DEFAULT FALSE,
    active             BOOLEAN      NOT NULL DEFAULT TRUE,
    last_login_at      TIMESTAMPTZ,
    created_at         TIMESTAMPTZ  NOT NULL DEFAULT now(),
    updated_at         TIMESTAMPTZ  NOT NULL DEFAULT now(),
    CONSTRAINT uq_users_email  UNIQUE (email),
    CONSTRAINT uq_users_mobile UNIQUE (mobile_number),
    CONSTRAINT ck_users_mobile CHECK (mobile_number ~ '^[6-9][0-9]{9}$')
);

CREATE INDEX idx_users_mobile ON users (mobile_number);
CREATE INDEX idx_users_email  ON users (email);
