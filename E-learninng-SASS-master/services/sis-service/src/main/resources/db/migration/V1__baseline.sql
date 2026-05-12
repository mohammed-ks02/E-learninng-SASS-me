CREATE TABLE admission_application (
  id                 VARCHAR(26)  PRIMARY KEY,
  tenant_id          VARCHAR(26)  NOT NULL,
  academic_year_id   VARCHAR(26)  NOT NULL,
  level_id           VARCHAR(26)  NOT NULL,
  student_first_name VARCHAR(100) NOT NULL,
  student_last_name  VARCHAR(100) NOT NULL,
  student_birth_date DATE,
  parent_id          VARCHAR(26)  NOT NULL,
  status             VARCHAR(20)  NOT NULL DEFAULT 'SUBMITTED',
  rejection_reason   TEXT,
  submitted_at       TIMESTAMPTZ  NOT NULL DEFAULT NOW(),
  reviewed_at        TIMESTAMPTZ,
  reviewed_by        VARCHAR(26),
  created_at         TIMESTAMPTZ  NOT NULL DEFAULT NOW(),
  updated_at         TIMESTAMPTZ  NOT NULL DEFAULT NOW(),
  CONSTRAINT chk_admission_status CHECK (status IN ('SUBMITTED','UNDER_REVIEW','APPROVED','REJECTED','WITHDRAWN'))
);
CREATE INDEX idx_admission_tenant ON admission_application(tenant_id);
CREATE INDEX idx_admission_status ON admission_application(tenant_id, status);
CREATE INDEX idx_admission_parent ON admission_application(tenant_id, parent_id);

CREATE TABLE admission_document (
  id            VARCHAR(26) PRIMARY KEY,
  tenant_id     VARCHAR(26) NOT NULL,
  admission_id  VARCHAR(26) NOT NULL REFERENCES admission_application(id),
  document_type VARCHAR(50) NOT NULL,
  media_id      VARCHAR(26) NOT NULL,
  uploaded_at   TIMESTAMPTZ NOT NULL DEFAULT NOW()
);
CREATE INDEX idx_admdoc_tenant ON admission_document(tenant_id);
CREATE INDEX idx_admdoc_admission ON admission_document(admission_id);

CREATE TABLE student (
  id               VARCHAR(26)  PRIMARY KEY,
  tenant_id        VARCHAR(26)  NOT NULL,
  keycloak_user_id VARCHAR(100),
  admission_id     VARCHAR(26) REFERENCES admission_application(id),
  first_name       VARCHAR(100) NOT NULL,
  last_name        VARCHAR(100) NOT NULL,
  birth_date       DATE,
  class_group_id   VARCHAR(26),
  level_id         VARCHAR(26),
  status           VARCHAR(20)  NOT NULL DEFAULT 'ACTIVE',
  medical_notes    TEXT,
  enrolled_at      TIMESTAMPTZ,
  created_at       TIMESTAMPTZ  NOT NULL DEFAULT NOW(),
  updated_at       TIMESTAMPTZ  NOT NULL DEFAULT NOW()
);
CREATE INDEX idx_student_tenant ON student(tenant_id);
CREATE INDEX idx_student_class ON student(tenant_id, class_group_id);

CREATE TABLE attendance_session (
  id             VARCHAR(26) PRIMARY KEY,
  tenant_id      VARCHAR(26) NOT NULL,
  class_group_id VARCHAR(26) NOT NULL,
  subject_id     VARCHAR(26),
  teacher_id     VARCHAR(26) NOT NULL,
  session_date   DATE        NOT NULL,
  start_time     TIME,
  end_time       TIME,
  status         VARCHAR(20) NOT NULL DEFAULT 'OPEN',
  created_at     TIMESTAMPTZ NOT NULL DEFAULT NOW(),
  CONSTRAINT chk_session_status CHECK (status IN ('OPEN','CLOSED'))
);
CREATE INDEX idx_session_tenant ON attendance_session(tenant_id);
CREATE INDEX idx_session_class ON attendance_session(tenant_id, class_group_id, session_date);

CREATE TABLE attendance_record (
  id         VARCHAR(26)  PRIMARY KEY,
  tenant_id  VARCHAR(26)  NOT NULL,
  session_id VARCHAR(26)  NOT NULL REFERENCES attendance_session(id),
  student_id VARCHAR(26)  NOT NULL,
  status     VARCHAR(20)  NOT NULL,
  reason     VARCHAR(200),
  media_id   VARCHAR(26),
  marked_by  VARCHAR(26)  NOT NULL,
  marked_at  TIMESTAMPTZ  NOT NULL DEFAULT NOW(),
  CONSTRAINT chk_attendance_status CHECK (status IN ('PRESENT','ABSENT','LATE','EXCUSED')),
  UNIQUE (session_id, student_id)
);
CREATE INDEX idx_attendance_tenant ON attendance_record(tenant_id);
CREATE INDEX idx_attendance_student ON attendance_record(tenant_id, student_id);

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
