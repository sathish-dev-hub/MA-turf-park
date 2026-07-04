CREATE TABLE contact_inquiries (
    id         BIGSERIAL PRIMARY KEY,
    name       VARCHAR(120) NOT NULL,
    mobile     VARCHAR(10),
    email      VARCHAR(120),
    message    TEXT         NOT NULL,
    status     VARCHAR(20)  NOT NULL DEFAULT 'NEW',
    created_at TIMESTAMPTZ  NOT NULL DEFAULT now(),
    CONSTRAINT ck_contact_status CHECK (status IN ('NEW', 'READ', 'CLOSED'))
);

CREATE INDEX idx_contact_status ON contact_inquiries (status, created_at);
