CREATE TABLE booking_status_history (
    id          BIGSERIAL PRIMARY KEY,
    booking_id  BIGINT      NOT NULL,
    from_status VARCHAR(20),
    to_status   VARCHAR(20) NOT NULL,
    changed_by  BIGINT,
    changed_at  TIMESTAMPTZ NOT NULL DEFAULT now(),
    reason      VARCHAR(200),
    CONSTRAINT fk_bsh_booking FOREIGN KEY (booking_id) REFERENCES bookings (id) ON DELETE CASCADE,
    CONSTRAINT fk_bsh_admin   FOREIGN KEY (changed_by) REFERENCES admin_users (id)
);

CREATE INDEX idx_bsh_booking ON booking_status_history (booking_id, changed_at);
