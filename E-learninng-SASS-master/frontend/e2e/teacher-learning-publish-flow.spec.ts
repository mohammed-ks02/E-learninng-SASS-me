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

test('teacher can create an assessment, save grades, and publish it', async ({
  page,
  apiMock,
}) => {
  const teacherId = actorIdFor('teacher');
  let assessment: {
    id: string;
    tenantId: string;
    academicYearId: string;
    classGroupId: string;
    subjectId: string;
    teacherId: string;
    title: string;
    assessmentDate: string;
    maxScore: number;
    coefficient: number;
    published: boolean;
    publishedAt: string | null;
    createdAt: string;
  } | null = null;
  let grades: Array<{
    id: string;
    tenantId: string;
    assessmentId: string;
    studentId: string;
    score: number;
    comment: string | null;
    enteredBy: string;
    enteredAt: string;
    updatedAt: string;
  }> = [];

  apiMock.get('/api/learning/v1/assessments', ({ request }) => {
    assertApiHeaders(request, { tenantId: TEST_TENANT_ID });
    return {
      body: createPaginatedEnvelope(assessment ? [assessment] : [], {
        size: 20,
      }),
    };
  });

  apiMock.post('/api/learning/v1/assessments', ({ request, json }) => {
    assertApiHeaders(request, { tenantId: TEST_TENANT_ID });
    const payload = json<{
      classGroupId: string;
      academicYearId: string;
      subjectId: string;
      title: string;
      assessmentDate: string;
      maxScore: number;
      coefficient: number;
    }>()!;

    assessment = {
      id: 'ass-0000000000000000000001',
      tenantId: TEST_TENANT_ID,
      academicYearId: payload.academicYearId,
      classGroupId: payload.classGroupId,
      subjectId: payload.subjectId,
      teacherId,
      title: payload.title,
      assessmentDate: payload.assessmentDate,
      maxScore: payload.maxScore,
      coefficient: payload.coefficient,
      published: false,
      publishedAt: null,
      createdAt: '2026-03-20T09:00:00Z',
    };

    return { body: assessment };
  });

  apiMock.get(/\/api\/learning\/v1\/assessments\/[^/]+\/grades$/, ({ request }) => {
    assertApiHeaders(request, { tenantId: TEST_TENANT_ID });
    return {
      body: createPaginatedEnvelope(grades, {
        size: 20,
      }),
    };
  });

  apiMock.post(/\/api\/learning\/v1\/assessments\/[^/]+\/grades\/bulk$/, ({ request, json }) => {
    assertApiHeaders(request, { tenantId: TEST_TENANT_ID });
    const payload = json<{
      grades: Array<{
        studentId: string;
        score: number;
        comment: string | null;
      }>;
    }>()!;

    grades = payload.grades.map((grade, index) => ({
      id: `grade-${index + 1}`,
      tenantId: TEST_TENANT_ID,
      assessmentId: assessment!.id,
      studentId: grade.studentId,
      score: grade.score,
      comment: grade.comment,
      enteredBy: teacherId,
      enteredAt: '2026-03-20T09:30:00Z',
      updatedAt: '2026-03-20T09:30:00Z',
    }));

    return { body: grades };
  });

  apiMock.post(/\/api\/learning\/v1\/assessments\/[^/]+\/publish$/, ({ request }) => {
    assertApiHeaders(request, { tenantId: TEST_TENANT_ID });
    assessment = {
      ...assessment!,
      published: true,
      publishedAt: '2026-03-20T10:00:00Z',
    };
    return { body: assessment };
  });

  apiMock.get('/api/learning/v1/report-cards', ({ request }) => {
    assertApiHeaders(request, { tenantId: TEST_TENANT_ID });
    return {
      body: createPaginatedEnvelope([], {
        size: 20,
      }),
    };
  });

  await openBackOfficePage(page, {
    appId: 'school',
    profile: 'teacher',
    path: '/learning',
  });

  await expect(
    page.getByRole('heading', { name: 'Learning operations' }),
  ).toBeVisible();

  await page.getByRole('button', { name: 'Create assessment' }).click();
  const assessmentDialog = page.getByRole('dialog', { name: 'Create assessment' });
  await assessmentDialog
    .getByPlaceholder('Required class group reference')
    .fill('cls-2026-a');
  await assessmentDialog.getByLabel('Academic year ID').fill('yr-2026');
  await assessmentDialog.getByLabel('Subject ID').fill('sub-math-01');
  await assessmentDialog.getByLabel('Assessment title').fill('Midterm Algebra');
  await assessmentDialog.getByLabel('Assessment date').fill('2026-03-20');
  await assessmentDialog.getByLabel('Max score').fill('20');
  await assessmentDialog.getByLabel('Coefficient').fill('1');
  await assessmentDialog.getByRole('button', { name: 'Create assessment' }).click();

  await expect(
    page.getByText('Assessment created. Grade entry is ready for the selected assessment.'),
  ).toBeVisible();

  await expect(page.getByRole('heading', { name: 'Grade entry' })).toBeVisible();
  await expect(
    page.getByRole('heading', { name: 'Midterm Algebra' }),
  ).toBeVisible();
  await page.getByLabel('Student ID').first().fill('stu-0000000000000000000001');
  await page.getByLabel('Score').first().fill('18');
  await page.getByLabel('Comment').first().fill('Strong written work');
  await page.getByRole('button', { name: 'Save grades' }).click();
  await expect(page.getByText('Saved 1 grade row.')).toBeVisible();

  await page.getByRole('button', { name: 'Publish assessment' }).click();
  await page.getByRole('button', { name: 'Confirm publish' }).click();
  await expect(page.getByText('Assessment published.')).toBeVisible();
  await expect(page.getByText('Published', { exact: true })).toBeVisible();
});
