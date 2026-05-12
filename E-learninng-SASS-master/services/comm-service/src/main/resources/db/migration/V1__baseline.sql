CREATE TABLE media_object (
  id                VARCHAR(26)  PRIMARY KEY,
  tenant_id         VARCHAR(26)  NOT NULL,
  uploaded_by       VARCHAR(26)  NOT NULL,
  bucket            VARCHAR(100) NOT NULL DEFAULT 'school-media',
  object_key        VARCHAR(500) NOT NULL,
  original_filename VARCHAR(500),
  content_type      VARCHAR(100),
  size_bytes        BIGINT,
  status            VARCHAR(20)  NOT NULL DEFAULT 'PENDING',
  uploaded_at       TIMESTAMPTZ,
  created_at        TIMESTAMPTZ  NOT NULL DEFAULT NOW(),
  CONSTRAINT chk_media_status CHECK (status IN ('PENDING','UPLOADED','DELETED'))
);
CREATE INDEX idx_media_tenant ON media_object(tenant_id);

CREATE TABLE notification (
  id           VARCHAR(26) PRIMARY KEY,
  tenant_id    VARCHAR(26) NOT NULL,
  recipient_id VARCHAR(26) NOT NULL,
  type         VARCHAR(50) NOT NULL,
  title        VARCHAR(500) NOT NULL,
  body         TEXT,
  entity_type  VARCHAR(50),
  entity_id    VARCHAR(26),
  read_at      TIMESTAMPTZ,
  created_at   TIMESTAMPTZ NOT NULL DEFAULT NOW()
);
CREATE INDEX idx_notif_tenant ON notification(tenant_id);
CREATE INDEX idx_notif_recipient ON notification(tenant_id, recipient_id);
CREATE INDEX idx_notif_unread ON notification(tenant_id, recipient_id, read_at) WHERE read_at IS NULL;

CREATE TABLE announcement (
  id              VARCHAR(26)  PRIMARY KEY,
  tenant_id       VARCHAR(26)  NOT NULL,
  author_id       VARCHAR(26)  NOT NULL,
  scope           VARCHAR(20)  NOT NULL DEFAULT 'SCHOOL',
  target_class_id VARCHAR(26),
  title           VARCHAR(500) NOT NULL,
  body            TEXT         NOT NULL,
  published       BOOLEAN      NOT NULL DEFAULT false,
  published_at    TIMESTAMPTZ,
  created_at      TIMESTAMPTZ  NOT NULL DEFAULT NOW()
);
CREATE INDEX idx_announcement_tenant ON announcement(tenant_id);

CREATE TABLE outbox_event (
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
CREATE INDEX idx_outbox_status ON outbox_event(status, created_at);
