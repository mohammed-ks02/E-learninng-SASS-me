import { expect, test } from '../test/fixtures/app.fixture';
import {
  assertApiHeaders,
  createPaginatedEnvelope,
} from '../test/utilities/api-mock';
import {
  TEST_TENANT_ID,
  openBackOfficePage,
} from '../test/utilities/session';

test('school admin can search audit logs and open a correlation timeline', async ({
  page,
  apiMock,
}) => {
  const searchRow = {
    id: 'aud-0000000000000000000001',
    tenantId: TEST_TENANT_ID,
    actorId: 'usr-school-admin-01',
    actorRole: 'SCHOOL_ADMIN',
    action: 'ADMISSION_APPROVED',
    entityType: 'Admission',
    entityId: 'adm-0000000000000000000001',
    beforeState: {
      status: 'UNDER_REVIEW',
    },
    afterState: {
      status: 'APPROVED',
    },
    correlationId: 'corr-000000000000000000001',
    ipAddress: '10.0.0.10',
    occurredAt: '2026-03-25T09:00:00Z',
    serviceName: 'sis-service',
  };
  const timelineRows = [
    {
      ...searchRow,
      id: 'aud-0000000000000000000000',
      action: 'ADMISSION_REVIEWED',
      beforeState: {
        status: 'SUBMITTED',
      },
      afterState: {
        status: 'UNDER_REVIEW',
      },
      occurredAt: '2026-03-25T08:50:00Z',
    },
    searchRow,
  ];

  apiMock.get('/api/audit/v1/audit-logs', ({ request, url }) => {
    assertApiHeaders(request, { tenantId: TEST_TENANT_ID });
    expect(url.searchParams.get('tenantId')).toBe(TEST_TENANT_ID);

    if (!url.searchParams.get('actorId') && !url.searchParams.get('action')) {
      return {
        body: createPaginatedEnvelope([], {
          size: 20,
        }),
      };
    }

    expect(url.searchParams.get('actorId')).toBe('usr-school-admin-01');
    expect(url.searchParams.get('action')).toBe('ADMISSION_APPROVED');

    return {
      body: createPaginatedEnvelope([searchRow], {
        size: 20,
      }),
    };
  });

  apiMock.get(
    /\/api\/audit\/v1\/audit-logs\/by-correlation\/[^/]+$/,
    ({ request }) => {
      assertApiHeaders(request, { tenantId: TEST_TENANT_ID });
      return {
        body: createPaginatedEnvelope(timelineRows, {
          size: 20,
        }),
      };
    },
  );

  await openBackOfficePage(page, {
    appId: 'school',
    profile: 'school-admin',
    path: '/audit',
  });

  await expect(
    page.getByRole('heading', { name: 'Audit review' }),
  ).toBeVisible();
  await expect(page.getByLabel('Tenant id')).toHaveCount(0);

  await page.getByLabel('Actor id').fill('usr-school-admin-01');
  await page.getByLabel('Action').fill('ADMISSION_APPROVED');
  await page.getByRole('button', { name: 'Search audit logs' }).click();

  await expect(page.getByText('Admission Approved')).toBeVisible();
  await page.getByRole('button', { name: 'Open details' }).click();

  const detailDrawer = page.getByRole('dialog');
  await expect(detailDrawer).toBeVisible();
  await expect(detailDrawer.getByText('Audit detail')).toBeVisible();
  await expect(detailDrawer.getByText(/"status": "APPROVED"/)).toBeVisible();
  await detailDrawer
    .getByRole('button', { name: 'Open correlation timeline' })
    .click();
  await detailDrawer.getByRole('button', { name: 'Close audit detail' }).click();

  await expect(
    page.getByRole('heading', { name: 'Correlation timeline' }),
  ).toBeVisible();
  await page.getByRole('button', { name: /Step 1/ }).click();
  const timelineDrawer = page.getByRole('dialog', { name: 'Admission Reviewed' });
  await expect(timelineDrawer).toBeVisible();
  await expect(timelineDrawer.getByText(/"status": "SUBMITTED"/)).toBeVisible();
  await expect(timelineDrawer.getByText(/"status": "UNDER_REVIEW"/)).toBeVisible();
});
