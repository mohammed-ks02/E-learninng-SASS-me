CREATE TABLE audit_log (
  id             VARCHAR(26)  PRIMARY KEY,
  tenant_id      VARCHAR(26),
  actor_id       VARCHAR(100) NOT NULL,
  actor_role     VARCHAR(20),
  action         VARCHAR(100) NOT NULL,
  entity_type    VARCHAR(50)  NOT NULL,
  entity_id      VARCHAR(26),
  before_state   TEXT,
  after_state    TEXT,
  correlation_id VARCHAR(26)  NOT NULL,
  ip_address     VARCHAR(45),
  occurred_at    TIMESTAMPTZ  NOT NULL DEFAULT NOW(),
  service_name   VARCHAR(50)
);
CREATE INDEX idx_audit_tenant ON audit_log(tenant_id);
CREATE INDEX idx_audit_occurred ON audit_log(tenant_id, occurred_at DESC);
CREATE INDEX idx_audit_actor ON audit_log(tenant_id, actor_id);
CREATE INDEX idx_audit_entity ON audit_log(tenant_id, entity_type, entity_id);
CREATE INDEX idx_audit_correlation ON audit_log(correlation_id);

CREATE OR REPLACE FUNCTION prevent_audit_log_mutation()
RETURNS TRIGGER AS $$
BEGIN
  RAISE EXCEPTION 'audit_log is append-only';
END;
$$ LANGUAGE plpgsql;

CREATE TRIGGER trg_prevent_audit_log_update
BEFORE UPDATE ON audit_log
FOR EACH ROW EXECUTE FUNCTION prevent_audit_log_mutation();

CREATE TRIGGER trg_prevent_audit_log_delete
BEFORE DELETE ON audit_log
FOR EACH ROW EXECUTE FUNCTION prevent_audit_log_mutation();
