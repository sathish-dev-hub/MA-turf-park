-- Tournaments / events. Posters & banners reference media_assets (bytea).
-- Optional block_* columns let a published event auto-reserve slots on its
-- event_date (source_type = TOURNAMENT in slot_reservations).
CREATE TABLE events (
    id                BIGSERIAL PRIMARY KEY,
    title             VARCHAR(160) NOT NULL,
    description       TEXT,
    poster_media_id   BIGINT,
    banner_media_id   BIGINT,
    event_date        DATE         NOT NULL,
    display_from      DATE         NOT NULL,
    display_until     DATE         NOT NULL,
    registration_link VARCHAR(500),
    status            VARCHAR(20)  NOT NULL DEFAULT 'DRAFT',
    block_turf_slug   VARCHAR(64),
    block_start_slot  SMALLINT,
    block_end_slot    SMALLINT,
    created_by        BIGINT,
    created_at        TIMESTAMPTZ  NOT NULL DEFAULT now(),
    updated_at        TIMESTAMPTZ  NOT NULL DEFAULT now(),
    CONSTRAINT fk_events_poster FOREIGN KEY (poster_media_id) REFERENCES media_assets (id),
    CONSTRAINT fk_events_banner FOREIGN KEY (banner_media_id) REFERENCES media_assets (id),
    CONSTRAINT fk_events_admin  FOREIGN KEY (created_by)      REFERENCES admin_users (id),
    CONSTRAINT ck_events_status CHECK (status IN ('DRAFT', 'PUBLISHED', 'EXPIRED'))
);

CREATE INDEX idx_events_status_display ON events (status, display_from, display_until);

CREATE TABLE event_display_locations (
    event_id BIGINT      NOT NULL,
    location VARCHAR(30) NOT NULL,
    CONSTRAINT pk_event_display PRIMARY KEY (event_id, location),
    CONSTRAINT fk_event_display_event FOREIGN KEY (event_id) REFERENCES events (id) ON DELETE CASCADE
);
