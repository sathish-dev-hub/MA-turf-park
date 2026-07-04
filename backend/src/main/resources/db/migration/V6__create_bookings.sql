CREATE TABLE bookings (
    id                BIGSERIAL PRIMARY KEY,
    booking_code      VARCHAR(12)   NOT NULL,
    turf_id           BIGINT        NOT NULL,
    customer_id       BIGINT,
    customer_name     VARCHAR(120)  NOT NULL,
    customer_mobile   VARCHAR(10)   NOT NULL,
    booking_date      DATE          NOT NULL,
    start_slot_index  SMALLINT      NOT NULL,
    duration_hours    SMALLINT      NOT NULL,
    hourly_rate       NUMERIC(10,2) NOT NULL,
    total_amount      NUMERIC(10,2) NOT NULL,
    status            VARCHAR(20)   NOT NULL DEFAULT 'PENDING',
    payment_status    VARCHAR(20)   NOT NULL DEFAULT 'UNPAID',
    notes             TEXT,
    source            VARCHAR(20)   NOT NULL DEFAULT 'WEB',
    created_at        TIMESTAMPTZ   NOT NULL DEFAULT now(),
    updated_at        TIMESTAMPTZ   NOT NULL DEFAULT now(),
    cancelled_at      TIMESTAMPTZ,
    version           INTEGER       NOT NULL DEFAULT 0,
    CONSTRAINT uq_bookings_code UNIQUE (booking_code),
    CONSTRAINT fk_bookings_turf FOREIGN KEY (turf_id) REFERENCES turfs (id),
    CONSTRAINT ck_bookings_status CHECK (status IN ('PENDING', 'CONFIRMED', 'CANCELLED')),
    CONSTRAINT ck_bookings_payment_status CHECK (payment_status IN ('UNPAID', 'PAID', 'REFUNDED')),
    CONSTRAINT ck_bookings_source CHECK (source IN ('WEB', 'ADMIN', 'WHATSAPP')),
    CONSTRAINT ck_bookings_duration CHECK (duration_hours BETWEEN 1 AND 4),
    CONSTRAINT ck_bookings_slot_index CHECK (start_slot_index BETWEEN 0 AND 15)
);

CREATE INDEX idx_bookings_date_status ON bookings (booking_date, status);
CREATE INDEX idx_bookings_turf_date   ON bookings (turf_id, booking_date);
CREATE INDEX idx_bookings_mobile      ON bookings (customer_mobile);
