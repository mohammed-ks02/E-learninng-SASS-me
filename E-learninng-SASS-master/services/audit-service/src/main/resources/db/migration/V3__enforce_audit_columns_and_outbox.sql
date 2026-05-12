DO $$
BEGIN
  IF EXISTS (SELECT 1 FROM audit_log WHERE tenant_id IS NULL) THEN
    RAISE EXCEPTION 'audit_log contains NULL tenant_id rows; manual backfill required before enforcing NOT NULL';
  END IF;

  IF EXISTS (SELECT 1 FROM audit_log WHERE dedupe_key IS NULL) THEN
    RAISE EXCEPTION 'audit_log contains NULL dedupe_key rows; manual backfill required before enforcing NOT NULL';
  END IF;
END;
$$;

ALTER TABLE audit_log
  ALTER COLUMN tenant_id SET NOT NULL;

ALTER TABLE audit_log
  ALTER COLUMN dedupe_key SET NOT NULL;

CREATE TABLE IF NOT EXISTS outbox_event (
  id             VARCHAR(26)  PRIMARY KEY,
  tenant_id      VARCHAR(26)  NOT NULL,
  aggregate_type VARCHAR(50)  NOT NULL,
  aggregate_id   VARCHAR(26)  NOT NULL,
  event_type     VARCHAR(100) NOT NULL,
  payload        TEXT         NOT NULL,
  status         VARCHAR(20)  NOT NULL DEFAULT 'PENDING',
  created_at     TIMESTAMPTZ  NOT NULL DEFAULT NOW(),
  published_at   TIMESTAMPTZ,
  CONSTRAINT chk_outbox_status CHECK (status IN ('PENDING','PUBLISHED','FAILED'))
);

CREATE INDEX IF NOT EXISTS idx_outbox_status ON outbox_event(status, created_at);
