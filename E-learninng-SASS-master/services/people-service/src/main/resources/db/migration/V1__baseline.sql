CREATE TABLE profile (
  id VARCHAR(26) PRIMARY KEY,
  tenant_id VARCHAR(26) NOT NULL,
  keycloak_user_id VARCHAR(100) NOT NULL,
  role VARCHAR(20) NOT NULL,
  first_name VARCHAR(100) NOT NULL,
  last_name VARCHAR(100) NOT NULL,
  email VARCHAR(200) NOT NULL,
  phone VARCHAR(30),
  avatar_media_id VARCHAR(26),
  status VARCHAR(20) NOT NULL DEFAULT 'ACTIVE',
  created_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
  updated_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
  CONSTRAINT chk_profile_role CHECK (role IN ('SCHOOL_ADMIN','DIRECTION','TEACHER','ACCOUNTING','PARENT','STUDENT')),
  CONSTRAINT chk_profile_status CHECK (status IN ('ACTIVE','INACTIVE','SUSPENDED')),
  UNIQUE (tenant_id, keycloak_user_id)
);
CREATE INDEX idx_profile_tenant ON profile(tenant_id);
CREATE INDEX idx_profile_role ON profile(tenant_id, role);

CREATE TABLE teacher_assignment (
  id VARCHAR(26) PRIMARY KEY,
  tenant_id VARCHAR(26) NOT NULL,
  teacher_id VARCHAR(26) NOT NULL REFERENCES profile(id),
  class_group_id VARCHAR(26) NOT NULL,
  subject_id VARCHAR(26) NOT NULL,
  academic_year_id VARCHAR(26) NOT NULL,
  created_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
  UNIQUE (tenant_id, teacher_id, class_group_id, subject_id, academic_year_id)
);
CREATE INDEX idx_assignment_tenant ON teacher_assignment(tenant_id);
CREATE INDEX idx_assignment_teacher ON teacher_assignment(tenant_id, teacher_id);

CREATE TABLE parent_student_link (
  id VARCHAR(26) PRIMARY KEY,
  tenant_id VARCHAR(26) NOT NULL,
  parent_id VARCHAR(26) NOT NULL REFERENCES profile(id),
  student_id VARCHAR(26) NOT NULL REFERENCES profile(id),
  relationship VARCHAR(50),
  created_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
  UNIQUE (tenant_id, parent_id, student_id)
);
CREATE INDEX idx_link_tenant ON parent_student_link(tenant_id);
CREATE INDEX idx_link_parent ON parent_student_link(tenant_id, parent_id);
CREATE INDEX idx_link_student ON parent_student_link(tenant_id, student_id);

CREATE TABLE outbox_event (
  id VARCHAR(26) PRIMARY KEY,
  tenant_id VARCHAR(26) NOT NULL,
  aggregate_type VARCHAR(50) NOT NULL,
  aggregate_id VARCHAR(26) NOT NULL,
  event_type VARCHAR(100) NOT NULL,
  payload TEXT NOT NULL,
  status VARCHAR(20) NOT NULL DEFAULT 'PENDING',
  created_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
  published_at TIMESTAMPTZ,
  CONSTRAINT chk_outbox_status CHECK (status IN ('PENDING', 'PUBLISHED', 'FAILED'))
);
CREATE INDEX idx_outbox_status ON outbox_event(status, created_at);
