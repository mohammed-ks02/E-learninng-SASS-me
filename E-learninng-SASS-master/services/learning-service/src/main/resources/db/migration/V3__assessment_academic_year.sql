ALTER TABLE assessment
  ADD COLUMN IF NOT EXISTS academic_year_id VARCHAR(26);

CREATE INDEX IF NOT EXISTS idx_assessment_year
  ON assessment(tenant_id, academic_year_id, class_group_id);
