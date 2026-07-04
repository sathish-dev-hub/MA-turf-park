CREATE TABLE slot_reservations (
    id          BIGSERIAL PRIMARY KEY,
    turf_id     BIGINT      NOT NULL,
    slot_date   DATE        NOT NULL,
    slot_index  SMALLINT    NOT NULL,
    source_type VARCHAR(20) NOT NULL,
    source_id   BIGINT      NOT NULL,
    status      VARCHAR(20) NOT NULL DEFAULT 'ACTIVE',
    created_at  TIMESTAMPTZ NOT NULL DEFAULT now(),
    CONSTRAINT fk_slot_res_turf FOREIGN KEY (turf_id) REFERENCES turfs (id),
    CONSTRAINT ck_slot_res_source_type CHECK (source_type IN ('BOOKING', 'MANUAL_BLOCK', 'TOURNAMENT')),
    CONSTRAINT ck_slot_res_status CHECK (status IN ('ACTIVE', 'RELEASED')),
    CONSTRAINT ck_slot_res_index CHECK (slot_index BETWEEN 0 AND 15)
);

-- Only one ACTIVE reservation per turf/date/slot: this enforces no double-booking.
CREATE UNIQUE INDEX uq_slot_res_active
    ON slot_reservations (turf_id, slot_date, slot_index)
    WHERE status = 'ACTIVE';

CREATE INDEX idx_slot_res_turf_date ON slot_reservations (turf_id, slot_date, status);
CREATE INDEX idx_slot_res_source    ON slot_reservations (source_type, source_id);
