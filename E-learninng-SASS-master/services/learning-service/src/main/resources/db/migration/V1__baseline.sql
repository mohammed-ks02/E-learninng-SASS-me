CREATE TABLE assessment (
  id              VARCHAR(26)  PRIMARY KEY,
  tenant_id       VARCHAR(26)  NOT NULL,
  class_group_id  VARCHAR(26)  NOT NULL,
  subject_id      VARCHAR(26)  NOT NULL,
  teacher_id      VARCHAR(26)  NOT NULL,
  title           VARCHAR(200) NOT NULL,
  assessment_date DATE         NOT NULL,
  max_score       NUMERIC(6,2) NOT NULL DEFAULT 20,
  coefficient     NUMERIC(4,2) NOT NULL DEFAULT 1,
  published       BOOLEAN      NOT NULL DEFAULT false,
  published_at    TIMESTAMPTZ,
  created_at      TIMESTAMPTZ  NOT NULL DEFAULT NOW()
);
CREATE INDEX idx_assessment_tenant ON assessment(tenant_id);
CREATE INDEX idx_assessment_class ON assessment(tenant_id, class_group_id);

CREATE TABLE grade (
  id            VARCHAR(26) PRIMARY KEY,
  tenant_id     VARCHAR(26) NOT NULL,
  assessment_id VARCHAR(26) NOT NULL REFERENCES assessment(id),
  student_id    VARCHAR(26) NOT NULL,
  score         NUMERIC(6,2),
  comment       TEXT,
  entered_by    VARCHAR(26) NOT NULL,
  entered_at    TIMESTAMPTZ NOT NULL DEFAULT NOW(),
  updated_at    TIMESTAMPTZ NOT NULL DEFAULT NOW(),
  UNIQUE (assessment_id, student_id)
);
CREATE INDEX idx_grade_tenant ON grade(tenant_id);
CREATE INDEX idx_grade_student ON grade(tenant_id, student_id);

CREATE TABLE report_card (
  id               VARCHAR(26) PRIMARY KEY,
  tenant_id        VARCHAR(26) NOT NULL,
  student_id       VARCHAR(26) NOT NULL,
  academic_year_id VARCHAR(26) NOT NULL,
  term_id          VARCHAR(26),
  overall_average  NUMERIC(5,2),
  pdf_media_id     VARCHAR(26),
  generated_at     TIMESTAMPTZ,
  published        BOOLEAN     NOT NULL DEFAULT false,
  created_at       TIMESTAMPTZ NOT NULL DEFAULT NOW()
);
CREATE INDEX idx_reportcard_tenant ON report_card(tenant_id);
CREATE INDEX idx_reportcard_student ON report_card(tenant_id, student_id);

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
