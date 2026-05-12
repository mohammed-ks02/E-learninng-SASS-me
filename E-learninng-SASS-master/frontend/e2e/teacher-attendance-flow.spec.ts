import { expect, test } from '../test/fixtures/app.fixture';
import {
  assertApiHeaders,
  createPaginatedEnvelope,
} from '../test/utilities/api-mock';
import {
  TEST_TENANT_ID,
  actorIdFor,
  openBackOfficePage,
} from '../test/utilities/session';

test('teacher can create, mark, summarize, and close an attendance session', async ({
  page,
  apiMock,
}) => {
  const teacherId = actorIdFor('teacher');
  let session: {
    id: string;
    tenantId: string;
    classGroupId: string;
    subjectId: string | null;
    teacherId: string;
    sessionDate: string;
    startTime: string | null;
    endTime: string | null;
    status: 'OPEN' | 'CLOSED';
    createdAt: string;
  } | null = null;
  let records: Array<{
    id: string;
    tenantId: string;
    sessionId: string;
    studentId: string;
    status: 'PRESENT' | 'ABSENT' | 'LATE' | 'EXCUSED';
    reason: string | null;
    mediaId: string | null;
    markedBy: string;
    markedAt: string;
    sessionDate: string | null;
  }> = [];

  apiMock.get('/api/sis/v1/attendance/sessions', ({ request }) => {
    assertApiHeaders(request, { tenantId: TEST_TENANT_ID });
    return {
      body: createPaginatedEnvelope(session ? [session] : [], {
        size: 10,
      }),
    };
  });

  apiMock.post('/api/sis/v1/attendance/sessions', ({ request, json }) => {
    assertApiHeaders(request, { tenantId: TEST_TENANT_ID });
    const payload = json<{
      classGroupId: string;
      subjectId: string | null;
      sessionDate: string;
      startTime: string | null;
      endTime: string | null;
    }>()!;

    session = {
      id: 'ses-0000000000000000000001',
      tenantId: TEST_TENANT_ID,
      classGroupId: payload.classGroupId,
      subjectId: payload.subjectId,
      teacherId,
      sessionDate: payload.sessionDate,
      startTime: payload.startTime,
      endTime: payload.endTime,
      status: 'OPEN',
      createdAt: '2026-03-18T08:00:00Z',
    };

    return { body: session };
  });

  apiMock.get(/\/api\/sis\/v1\/attendance\/sessions\/[^/]+\/records$/, ({ request }) => {
    assertApiHeaders(request, { tenantId: TEST_TENANT_ID });
    return {
      body: createPaginatedEnvelope(records, {
        size: 20,
      }),
    };
  });

  apiMock.post(/\/api\/sis\/v1\/attendance\/sessions\/[^/]+\/records$/, ({ request, json }) => {
    assertApiHeaders(request, { tenantId: TEST_TENANT_ID });
    const payload = json<{
      records: Array<{
        studentId: string;
        status: 'PRESENT' | 'ABSENT' | 'LATE' | 'EXCUSED';
        reason: string | null;
        mediaId: string | null;
      }>;
    }>()!;

    records = payload.records.map((record, index) => ({
      id: `rec-${index + 1}`,
      tenantId: TEST_TENANT_ID,
      sessionId: session!.id,
      studentId: record.studentId,
      status: record.status,
      reason: record.reason,
      mediaId: null,
      markedBy: teacherId,
      markedAt: '2026-03-18T08:10:00Z',
      sessionDate: session!.sessionDate,
    }));

    return { body: records };
  });

  apiMock.patch(/\/api\/sis\/v1\/attendance\/sessions\/[^/]+\/close$/, ({ request }) => {
    assertApiHeaders(request, { tenantId: TEST_TENANT_ID });
    session = {
      ...session!,
      status: 'CLOSED',
    };
    return { body: session };
  });

  apiMock.get(/\/api\/sis\/v1\/attendance\/students\/[^/]+\/summary$/, ({ request }) => {
    assertApiHeaders(request, { tenantId: TEST_TENANT_ID });
    return {
      body: {
        studentId: 'stu-0000000000000000000001',
        tenantId: TEST_TENANT_ID,
        totalRecords: 1,
        presentCount: 1,
        absentCount: 0,
        lateCount: 0,
        excusedCount: 0,
        absentLast30Days: 0,
        recentRecords: records,
      },
    };
  });

  await openBackOfficePage(page, {
    appId: 'school',
    profile: 'teacher',
    path: '/attendance',
  });

  await expect(
    page.getByRole('heading', { name: 'Attendance operations' }),
  ).toBeVisible();

  await page.getByRole('button', { name: 'Create session' }).click();
  await page.getByLabel('Class group ID').fill('cls-2026-a');
  await page.getByLabel('Subject ID').fill('sub-math-01');
  await page.getByLabel('Session date').fill('2026-03-18');
  await page.getByLabel('Start time').fill('08:00');
  await page.getByLabel('End time').fill('09:00');
  await page.getByRole('button', { name: 'Create session' }).click();

  await expect(page.getByText('Attendance session created and ready for marking.')).toBeVisible();
  await expect(
    page.getByRole('heading', { name: 'Session detail' }),
  ).toBeVisible();

  await page.getByLabel('Student ID').first().fill('stu-0000000000000000000001');
  await page.getByRole('button', { name: 'Save records' }).click();
  await expect(page.getByText('Saved 1 attendance record.')).toBeVisible();

  await page.getByRole('button', { name: 'Summary' }).click();
  await expect(
    page.getByRole('heading', { name: 'Student attendance summary' }),
  ).toBeVisible();
  await expect(page.getByText('Total records 1')).toBeVisible();

  await page.getByRole('button', { name: 'Close session' }).click();
  await expect(page.getByText('Attendance session closed.')).toBeVisible();

  await page.getByRole('button', { name: 'Back to sessions' }).click();
  await expect(page.locator('tbody tr', { hasText: 'Closed' })).toBeVisible();
});
