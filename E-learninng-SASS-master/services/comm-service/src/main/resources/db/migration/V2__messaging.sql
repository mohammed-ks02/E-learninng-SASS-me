CREATE TABLE conversation (
  id               VARCHAR(26) PRIMARY KEY,
  tenant_id        VARCHAR(26) NOT NULL,
  parent_id        VARCHAR(26) NOT NULL,
  teacher_id       VARCHAR(26) NOT NULL,
  student_id       VARCHAR(26) NOT NULL,
  subject          VARCHAR(500),
  last_message_at  TIMESTAMPTZ,
  created_at       TIMESTAMPTZ NOT NULL DEFAULT NOW(),
  CONSTRAINT uk_conversation_participants UNIQUE (tenant_id, parent_id, teacher_id, student_id)
);
CREATE INDEX idx_conv_tenant ON conversation(tenant_id);
CREATE INDEX idx_conv_parent ON conversation(tenant_id, parent_id);
CREATE INDEX idx_conv_teacher ON conversation(tenant_id, teacher_id);

CREATE TABLE message (
  id               VARCHAR(26) PRIMARY KEY,
  tenant_id        VARCHAR(26) NOT NULL,
  conversation_id  VARCHAR(26) NOT NULL REFERENCES conversation(id),
  sender_id        VARCHAR(26) NOT NULL,
  sender_role      VARCHAR(20) NOT NULL,
  body             TEXT NOT NULL,
  media_id         VARCHAR(26),
  read_at          TIMESTAMPTZ,
  created_at       TIMESTAMPTZ NOT NULL DEFAULT NOW()
);
CREATE INDEX idx_msg_tenant ON message(tenant_id);
CREATE INDEX idx_msg_conv ON message(tenant_id, conversation_id, created_at DESC);

CREATE TABLE notification_preference (
  id          VARCHAR(26) PRIMARY KEY,
  tenant_id   VARCHAR(26) NOT NULL,
  user_id     VARCHAR(26) NOT NULL,
  event_type  VARCHAR(100) NOT NULL,
  in_app      BOOLEAN NOT NULL DEFAULT true,
  email       BOOLEAN NOT NULL DEFAULT false,
  sms         BOOLEAN NOT NULL DEFAULT false,
  CONSTRAINT uk_notification_preference UNIQUE (tenant_id, user_id, event_type)
);
CREATE INDEX idx_pref_user ON notification_preference(tenant_id, user_id);
