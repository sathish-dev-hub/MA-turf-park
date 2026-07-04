CREATE TABLE turf_images (
    id         BIGSERIAL PRIMARY KEY,
    turf_id    BIGINT       NOT NULL,
    image_url  VARCHAR(500) NOT NULL,
    alt_text   VARCHAR(200),
    sort_order INTEGER      NOT NULL DEFAULT 0,
    is_hero    BOOLEAN      NOT NULL DEFAULT FALSE,
    CONSTRAINT fk_turf_images_turf FOREIGN KEY (turf_id)
        REFERENCES turfs (id) ON DELETE CASCADE
);

CREATE INDEX idx_turf_images_turf ON turf_images (turf_id, sort_order);
