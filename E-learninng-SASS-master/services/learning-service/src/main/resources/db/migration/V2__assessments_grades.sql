CREATE TABLE IF NOT EXISTS timetable_slot (
  id               VARCHAR(26) PRIMARY KEY,
  tenant_id        VARCHAR(26) NOT NULL,
  academic_year_id VARCHAR(26) NOT NULL,
  class_group_id   VARCHAR(26) NOT NULL,
  subject_id       VARCHAR(26) NOT NULL,
  teacher_id       VARCHAR(26) NOT NULL,
  day_of_week      VARCHAR(10) NOT NULL,
  start_time       TIME        NOT NULL,
  end_time         TIME        NOT NULL,
  room             VARCHAR(50),
  created_at       TIMESTAMPTZ NOT NULL DEFAULT NOW(),
  CONSTRAINT chk_day CHECK (day_of_week IN ('MONDAY', 'TUESDAY', 'WEDNESDAY', 'THURSDAY', 'FRIDAY', 'SATURDAY')),
  CONSTRAINT chk_slot_time CHECK (start_time < end_time)
);

CREATE INDEX IF NOT EXISTS idx_slot_tenant ON timetable_slot(tenant_id);
CREATE INDEX IF NOT EXISTS idx_slot_class ON timetable_slot(tenant_id, class_group_id, day_of_week);
CREATE INDEX IF NOT EXISTS idx_slot_teacher ON timetable_slot(tenant_id, teacher_id, day_of_week);
