CREATE TABLE turfs (
    id             BIGSERIAL PRIMARY KEY,
    slug           VARCHAR(64)  NOT NULL,
    name           VARCHAR(120) NOT NULL,
    sport          VARCHAR(40)  NOT NULL,
    tagline        VARCHAR(200),
    description    TEXT,
    highlights     JSONB,
    capacity       VARCHAR(40),
    size           VARCHAR(40),
    surface        VARCHAR(60),
    rating         NUMERIC(2,1) NOT NULL DEFAULT 0,
    review_count   INTEGER      NOT NULL DEFAULT 0,
    accent_class   VARCHAR(80),
    hero_image_url VARCHAR(500),
    sort_order     INTEGER      NOT NULL DEFAULT 0,
    active         BOOLEAN      NOT NULL DEFAULT TRUE,
    created_at     TIMESTAMPTZ  NOT NULL DEFAULT now(),
    updated_at     TIMESTAMPTZ  NOT NULL DEFAULT now(),
    CONSTRAINT uq_turfs_slug UNIQUE (slug)
);

CREATE INDEX idx_turfs_active_sort ON turfs (active, sort_order);
