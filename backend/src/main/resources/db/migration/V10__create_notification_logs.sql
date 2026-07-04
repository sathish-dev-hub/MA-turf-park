CREATE TABLE notification_logs (
    id            BIGSERIAL PRIMARY KEY,
    booking_id    BIGINT,
    channel       VARCHAR(20)  NOT NULL,
    recipient     VARCHAR(20)  NOT NULL,
    message_body  TEXT         NOT NULL,
    delivery_type VARCHAR(20)  NOT NULL,
    status        VARCHAR(20)  NOT NULL DEFAULT 'PENDING',
    external_ref  VARCHAR(100),
    created_at    TIMESTAMPTZ  NOT NULL DEFAULT now(),
    CONSTRAINT fk_notif_booking FOREIGN KEY (booking_id) REFERENCES bookings (id) ON DELETE SET NULL,
    CONSTRAINT ck_notif_channel CHECK (channel IN ('WHATSAPP')),
    CONSTRAINT ck_notif_delivery CHECK (delivery_type IN ('DEEP_LINK', 'API')),
    CONSTRAINT ck_notif_status CHECK (status IN ('PENDING', 'SENT', 'FAILED'))
);

CREATE INDEX idx_notif_booking ON notification_logs (booking_id);
CREATE INDEX idx_notif_created ON notification_logs (created_at);
