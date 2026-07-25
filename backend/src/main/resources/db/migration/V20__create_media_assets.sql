-- Binary image storage in Postgres (bytea). Chosen over local-disk storage so
-- uploaded posters/banners/gallery images survive redeploys on ephemeral free
-- hosts. Served to clients via GET /api/v1/media/{id}.
CREATE TABLE media_assets (
    id           BIGSERIAL PRIMARY KEY,
    content_type VARCHAR(100) NOT NULL,
    file_name    VARCHAR(255),
    byte_size    BIGINT       NOT NULL,
    data         BYTEA        NOT NULL,
    created_by   BIGINT,
    created_at   TIMESTAMPTZ  NOT NULL DEFAULT now(),
    CONSTRAINT fk_media_assets_admin FOREIGN KEY (created_by) REFERENCES admin_users (id)
);
