CREATE TABLE fee_plan (
  id               VARCHAR(26) PRIMARY KEY,
  tenant_id        VARCHAR(26)  NOT NULL,
  academic_year_id VARCHAR(26)  NOT NULL,
  name             VARCHAR(200) NOT NULL,
  description      TEXT,
  amount           NUMERIC(12,2) NOT NULL,
  currency         VARCHAR(3)   NOT NULL DEFAULT 'MAD',
  applicable_to    VARCHAR(50),
  due_date         DATE,
  created_at       TIMESTAMPTZ  NOT NULL DEFAULT NOW(),
  CONSTRAINT chk_fee_currency CHECK (currency IN ('MAD','EUR','USD','XOF','XAF'))
);
CREATE INDEX idx_feeplan_tenant ON fee_plan(tenant_id);

CREATE TABLE invoice (
  id               VARCHAR(26) PRIMARY KEY,
  tenant_id        VARCHAR(26) NOT NULL,
  student_id       VARCHAR(26) NOT NULL,
  parent_id        VARCHAR(26) NOT NULL,
  fee_plan_id      VARCHAR(26) NOT NULL REFERENCES fee_plan(id),
  amount           NUMERIC(12,2) NOT NULL,
  currency         VARCHAR(3) NOT NULL,
  status           VARCHAR(20) NOT NULL DEFAULT 'DRAFT',
  due_date         DATE,
  issued_at        TIMESTAMPTZ,
  created_at       TIMESTAMPTZ NOT NULL DEFAULT NOW(),
  updated_at       TIMESTAMPTZ NOT NULL DEFAULT NOW(),
  CONSTRAINT chk_invoice_status CHECK (status IN ('DRAFT','ISSUED','PARTIALLY_PAID','PAID','OVERDUE','CANCELLED'))
);
CREATE INDEX idx_invoice_tenant ON invoice(tenant_id);
CREATE INDEX idx_invoice_student ON invoice(tenant_id, student_id);
CREATE INDEX idx_invoice_parent ON invoice(tenant_id, parent_id);
CREATE INDEX idx_invoice_status ON invoice(tenant_id, status);

CREATE TABLE payment (
  id            VARCHAR(26) PRIMARY KEY,
  tenant_id     VARCHAR(26) NOT NULL,
  invoice_id    VARCHAR(26) NOT NULL REFERENCES invoice(id),
  amount        NUMERIC(12,2) NOT NULL,
  currency      VARCHAR(3) NOT NULL,
  method        VARCHAR(20) NOT NULL,
  reference     VARCHAR(100),
  paid_at       TIMESTAMPTZ NOT NULL,
  recorded_by   VARCHAR(26) NOT NULL,
  created_at    TIMESTAMPTZ NOT NULL DEFAULT NOW(),
  CONSTRAINT chk_payment_method CHECK (method IN ('CASH','BANK_TRANSFER','CHECK','ONLINE'))
);
CREATE INDEX idx_payment_tenant ON payment(tenant_id);
CREATE INDEX idx_payment_invoice ON payment(invoice_id);

CREATE TABLE outbox_event (
  id              VARCHAR(26) PRIMARY KEY,
  tenant_id       VARCHAR(26)  NOT NULL,
  aggregate_type  VARCHAR(50)  NOT NULL,
  aggregate_id    VARCHAR(26)  NOT NULL,
  event_type      VARCHAR(100) NOT NULL,
  payload         TEXT         NOT NULL,
  status          VARCHAR(20)  NOT NULL DEFAULT 'PENDING',
  created_at      TIMESTAMPTZ  NOT NULL DEFAULT NOW(),
  published_at    TIMESTAMPTZ,
  CONSTRAINT chk_outbox_status CHECK (status IN ('PENDING','PUBLISHED','FAILED'))
);
CREATE INDEX idx_outbox_status ON outbox_event(status, created_at);
