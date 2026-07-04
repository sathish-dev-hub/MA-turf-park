CREATE TABLE facilities (
    id          BIGSERIAL PRIMARY KEY,
    name        VARCHAR(80)  NOT NULL,
    description VARCHAR(200),
    icon_key    VARCHAR(40),
    sort_order  INTEGER      NOT NULL DEFAULT 0,
    active      BOOLEAN      NOT NULL DEFAULT TRUE
);

CREATE INDEX idx_facilities_active_sort ON facilities (active, sort_order);
