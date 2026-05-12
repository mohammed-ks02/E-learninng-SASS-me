import { expect, test } from '../test/fixtures/app.fixture';
import { assertApiHeaders } from '../test/utilities/api-mock';
import { openBackOfficePage } from '../test/utilities/session';

test('super admin can create a tenant and update its lifecycle status', async ({
  page,
  apiMock,
}) => {
  let tenant = {
    id: 'ten-0000000000000000000001',
    name: 'Atlas Academy',
    slug: 'atlas-academy',
    status: 'ACTIVE',
    plan: 'PRO',
    contactEmail: 'ops@atlas.academy',
    createdAt: '2026-03-28T08:00:00Z',
    updatedAt: '2026-03-28T08:00:00Z',
  };

  apiMock.post('/api/tenant/v1/tenants', ({ request, json }) => {
    assertApiHeaders(request, { tenantId: null });
    const payload = json<{
      name: string;
      slug: string;
      plan: string | null;
      contactEmail: string | null;
    }>()!;

    tenant = {
      ...tenant,
      name: payload.name,
      slug: payload.slug,
      plan: payload.plan,
      contactEmail: payload.contactEmail,
    };

    return { body: tenant };
  });

  apiMock.get(/\/api\/tenant\/v1\/tenants\/[^/]+$/, ({ request }) => {
    assertApiHeaders(request, { tenantId: null });
    return { body: tenant };
  });

  apiMock.patch(/\/api\/tenant\/v1\/tenants\/[^/]+\/status$/, ({ request, json }) => {
    assertApiHeaders(request, { tenantId: null });
    const payload = json<{ status: 'ACTIVE' | 'SUSPENDED' | 'ARCHIVED' }>()!;
    tenant = {
      ...tenant,
      status: payload.status,
      updatedAt: '2026-03-28T09:15:00Z',
    };

    return { body: tenant };
  });

  await openBackOfficePage(page, {
    appId: 'operator',
    profile: 'super-admin',
    path: '/tenants',
  });

  await expect(
    page.getByRole('heading', { name: 'Tenant provisioning' }),
  ).toBeVisible();

  await page.getByLabel('Name').fill('Atlas Academy');
  await page.getByLabel('Slug').fill('atlas-academy');
  await page.getByLabel('Plan').fill('PRO');
  await page.getByLabel('Contact email').fill('ops@atlas.academy');
  await page.getByRole('button', { name: 'Create tenant' }).click();

  await expect(page.getByText('Tenant detail')).toBeVisible();
  await expect(page.getByRole('heading', { name: 'Atlas Academy' })).toBeVisible();

  await page.getByRole('button', { name: 'Update status' }).click();
  await page.getByLabel('Lifecycle status').selectOption({
    label: 'Suspended',
  });
  await page.getByRole('button', { name: 'Apply status' }).click();

  await expect(
    page.getByText('Tenant lifecycle updated to Suspended.'),
  ).toBeVisible();
  await expect(
    page.getByRole('strong').filter({ hasText: 'Suspended' }),
  ).toBeVisible();
});
