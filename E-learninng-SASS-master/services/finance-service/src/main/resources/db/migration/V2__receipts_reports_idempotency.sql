ALTER TABLE invoice ADD COLUMN IF NOT EXISTS idempotency_key VARCHAR(100);
CREATE UNIQUE INDEX IF NOT EXISTS idx_invoice_idempotency
  ON invoice(tenant_id, idempotency_key)
  WHERE idempotency_key IS NOT NULL;

ALTER TABLE payment ADD COLUMN IF NOT EXISTS receipt_media_id VARCHAR(26);
ALTER TABLE payment ADD COLUMN IF NOT EXISTS receipt_generated_at TIMESTAMPTZ;
