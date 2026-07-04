CREATE TABLE slot_blocks (
    id               BIGSERIAL PRIMARY KEY,
    turf_id          BIGINT       NOT NULL,
    block_date       DATE         NOT NULL,
    start_slot_index SMALLINT     NOT NULL,
    duration_hours   SMALLINT     NOT NULL,
    reason           VARCHAR(200) NOT NULL,
    notes            TEXT,
    created_by       BIGINT,
    active           BOOLEAN      NOT NULL DEFAULT TRUE,
    created_at       TIMESTAMPTZ  NOT NULL DEFAULT now(),
    released_at      TIMESTAMPTZ,
    CONSTRAINT fk_slot_blocks_turf  FOREIGN KEY (turf_id)    REFERENCES turfs (id),
    CONSTRAINT fk_slot_blocks_admin FOREIGN KEY (created_by) REFERENCES admin_users (id),
    CONSTRAINT ck_slot_blocks_duration CHECK (duration_hours BETWEEN 1 AND 4),
    CONSTRAINT ck_slot_blocks_index CHECK (start_slot_index BETWEEN 0 AND 15)
);

CREATE INDEX idx_slot_blocks_turf_date ON slot_blocks (turf_id, block_date, active);
