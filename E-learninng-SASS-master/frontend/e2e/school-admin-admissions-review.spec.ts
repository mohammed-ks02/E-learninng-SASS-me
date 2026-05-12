import { expect, test } from '../test/fixtures/app.fixture';
import {
  assertApiHeaders,
  createPaginatedEnvelope,
} from '../test/utilities/api-mock';
import {
  TEST_TENANT_ID,
  openBackOfficePage,
} from '../test/utilities/session';

test('school admin can review and approve an admission', async ({
  page,
  apiMock,
}) => {
  const admission = {
    id: 'adm-0000000000000000000001',
    tenantId: TEST_TENANT_ID,
    academicYearId: 'yr-2026',
    levelId: 'lvl-6',
    studentFirstName: 'Amina',
    studentLastName: 'Haddad',
    studentBirthDate: '2015-04-21',
    parentId: 'par-000000000000000000001',
    status: 'SUBMITTED',
    rejectionReason: null,
    submittedAt: '2026-03-10T08:15:00Z',
    reviewedAt: null,
    reviewedBy: null,
    createdAt: '2026-03-10T08:15:00Z',
    updatedAt: '2026-03-10T08:15:00Z',
  };
  const documents = [
    {
      id: 'doc-0000000000000000000001',
      tenantId: TEST_TENANT_ID,
      admissionId: admission.id,
      documentType: 'Birth certificate',
      mediaId: 'med-0001',
      uploadedAt: '2026-03-10T08:20:00Z',
    },
  ];
  let approvedStudent = {
    id: 'stu-0000000000000000000001',
    tenantId: TEST_TENANT_ID,
    keycloakUserId: null,
    admissionId: admission.id,
    firstName: admission.studentFirstName,
    lastName: admission.studentLastName,
    birthDate: admission.studentBirthDate,
    classGroupId: 'cls-2026-a',
    levelId: admission.levelId,
    status: 'ACTIVE',
    enrolledAt: '2026-03-12T09:00:00Z',
    createdAt: '2026-03-12T09:00:00Z',
    updatedAt: '2026-03-12T09:00:00Z',
  };

  apiMock.get('/api/sis/v1/admissions', ({ request, url }) => {
    assertApiHeaders(request, { tenantId: TEST_TENANT_ID });
    expect(url.searchParams.get('status')).toBeNull();
    expect(url.searchParams.get('sort')).toBe('submittedAt,desc');
    return {
      body: createPaginatedEnvelope([admission], {
        size: 20,
      }),
    };
  });

  apiMock.get(/\/api\/sis\/v1\/admissions\/[^/]+$/, ({ request }) => {
    assertApiHeaders(request, { tenantId: TEST_TENANT_ID });
    return { body: admission };
  });

  apiMock.get(/\/api\/sis\/v1\/admissions\/[^/]+\/documents$/, ({ request }) => {
    assertApiHeaders(request, { tenantId: TEST_TENANT_ID });
    return {
      body: createPaginatedEnvelope(documents, {
        size: 20,
      }),
    };
  });

  apiMock.patch(/\/api\/sis\/v1\/admissions\/[^/]+\/review$/, ({ request }) => {
    assertApiHeaders(request, { tenantId: TEST_TENANT_ID });
    admission.status = 'UNDER_REVIEW';
    admission.reviewedAt = '2026-03-12T09:00:00Z';
    admission.reviewedBy = 'usr-school-admin-01';
    admission.updatedAt = '2026-03-12T09:00:00Z';

    return { body: admission };
  });

  apiMock.post(/\/api\/sis\/v1\/admissions\/[^/]+\/approve$/, ({ request, json }) => {
    assertApiHeaders(request, { tenantId: TEST_TENANT_ID });
    expect(json<{ classGroupId: string | null }>()?.classGroupId).toBe('cls-2026-a');

    admission.status = 'APPROVED';
    admission.updatedAt = '2026-03-12T09:15:00Z';
    approvedStudent = {
      ...approvedStudent,
      classGroupId: 'cls-2026-a',
      updatedAt: '2026-03-12T09:15:00Z',
    };

    return { body: approvedStudent };
  });

  await openBackOfficePage(page, {
    appId: 'school',
    profile: 'school-admin',
    path: '/admissions',
  });

  await expect(
    page.getByRole('heading', { name: 'Admissions workflow' }),
  ).toBeVisible();

  const queueRow = page.locator('tbody tr', {
    hasText: 'Amina Haddad',
  });
  await expect(queueRow).toBeVisible();
  await queueRow.getByRole('button', { name: 'Open record' }).click();

  await expect(
    page.getByRole('heading', { name: 'Review actions' }),
  ).toBeVisible();
  await expect(page.getByText('Birth certificate')).toBeVisible();

  await page.getByRole('button', { name: 'Move to review' }).click();
  await page.getByRole('button', { name: 'Confirm review' }).click();
  await expect(page.getByText('Admission moved to under review.')).toBeVisible();

  await page.getByRole('button', { name: 'Approve' }).click();
  await page.getByLabel('Class group ID').fill('cls-2026-a');
  await page.getByRole('button', { name: 'Approve admission' }).click();

  await expect(
    page.getByText('Admission approved and student record created.'),
  ).toBeVisible();
  const studentCard = page.locator('article.approved-student');
  await expect(studentCard).toBeVisible();
  await expect(
    studentCard.getByRole('heading', { name: 'Amina Haddad' }),
  ).toBeVisible();
  await expect(studentCard.getByText('ACTIVE')).toBeVisible();
});
