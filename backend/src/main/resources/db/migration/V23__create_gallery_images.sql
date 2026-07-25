-- Admin-managed gallery. MANUAL rows point at an uploaded media asset; the
-- public gallery also auto-includes published event images tagged GALLERY.
CREATE TABLE gallery_images (
    id         BIGSERIAL PRIMARY KEY,
    media_id   BIGINT       NOT NULL,
    caption    VARCHAR(200),
    sort_order INTEGER      NOT NULL DEFAULT 0,
    source     VARCHAR(20)  NOT NULL DEFAULT 'MANUAL',
    event_id   BIGINT,
    active     BOOLEAN      NOT NULL DEFAULT TRUE,
    created_at TIMESTAMPTZ  NOT NULL DEFAULT now(),
    CONSTRAINT fk_gallery_media FOREIGN KEY (media_id) REFERENCES media_assets (id),
    CONSTRAINT fk_gallery_event FOREIGN KEY (event_id) REFERENCES events (id) ON DELETE CASCADE,
    CONSTRAINT ck_gallery_source CHECK (source IN ('MANUAL', 'EVENT'))
);

CREATE INDEX idx_gallery_active ON gallery_images (active, sort_order);
