ALTER TABLE audit_log
  ADD COLUMN dedupe_key VARCHAR(64);

ALTER TABLE audit_log
  ADD CONSTRAINT uq_audit_dedupe_key UNIQUE (dedupe_key);
