CREATE TABLE pricing_rules (
    id             BIGSERIAL PRIMARY KEY,
    turf_id        BIGINT,
    rule_type      VARCHAR(20)   NOT NULL,
    effective_date DATE,
    hourly_rate    NUMERIC(10,2) NOT NULL,
    active         BOOLEAN       NOT NULL DEFAULT TRUE,
    priority       INTEGER       NOT NULL DEFAULT 0,
    CONSTRAINT fk_pricing_rules_turf FOREIGN KEY (turf_id)
        REFERENCES turfs (id) ON DELETE CASCADE,
    CONSTRAINT ck_pricing_rules_type
        CHECK (rule_type IN ('WEEKDAY', 'WEEKEND', 'DATE_OVERRIDE'))
);

CREATE INDEX idx_pricing_rules_lookup ON pricing_rules (active, turf_id, rule_type, effective_date);
