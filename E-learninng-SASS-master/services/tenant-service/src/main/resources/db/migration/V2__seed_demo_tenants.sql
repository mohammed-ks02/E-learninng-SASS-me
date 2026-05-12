INSERT INTO tenant (id, name, slug, status, plan, contact_email)
SELECT 'tenant_alpha', 'Alpha School', 'alpha-school', 'ACTIVE', 'STANDARD', 'admin@alpha.com'
WHERE NOT EXISTS (
  SELECT 1 FROM tenant WHERE id = 'tenant_alpha'
);

INSERT INTO tenant (id, name, slug, status, plan, contact_email)
SELECT 'tenant_beta', 'Beta School', 'beta-school', 'ACTIVE', 'STANDARD', 'admin@beta.com'
WHERE NOT EXISTS (
  SELECT 1 FROM tenant WHERE id = 'tenant_beta'
);
