CREATE TABLE audit_logs (
    id            BIGSERIAL PRIMARY KEY,
    admin_user_id BIGINT,
    action        VARCHAR(60) NOT NULL,
    entity_type   VARCHAR(40),
    entity_id     BIGINT,
    payload       JSONB,
    created_at    TIMESTAMPTZ NOT NULL DEFAULT now(),
    CONSTRAINT fk_audit_admin FOREIGN KEY (admin_user_id) REFERENCES admin_users (id)
);

CREATE INDEX idx_audit_admin   ON audit_logs (admin_user_id, created_at);
CREATE INDEX idx_audit_entity  ON audit_logs (entity_type, entity_id);
