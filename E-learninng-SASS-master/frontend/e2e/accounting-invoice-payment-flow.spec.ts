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

test('accounting can open an invoice and record a payment', async ({
  page,
  apiMock,
}) => {
  const accountingId = actorIdFor('accounting');
  let invoice = {
    id: 'inv-0000000000000000000001',
    tenantId: TEST_TENANT_ID,
    studentId: 'stu-0000000000000000000001',
    parentId: 'par-0000000000000000000001',
    feePlanId: 'fee-0000000000000000000001',
    amount: 1500,
    currency: 'MAD',
    status: 'ISSUED',
    dueDate: '2026-03-30',
    issuedAt: '2026-03-22T08:00:00Z',
    totalPaid: 0,
    outstandingAmount: 1500,
    createdAt: '2026-03-22T08:00:00Z',
    updatedAt: '2026-03-22T08:00:00Z',
  };
  let payments: Array<{
    id: string;
    tenantId: string;
    invoiceId: string;
    amount: number;
    currency: string;
    method: string;
    reference: string | null;
    paidAt: string;
    recordedBy: string;
    createdAt: string;
    receiptMediaId: string | null;
    receiptGeneratedAt: string | null;
  }> = [];

  apiMock.get('/api/finance/v1/invoices', ({ request }) => {
    assertApiHeaders(request, { tenantId: TEST_TENANT_ID });
    return {
      body: createPaginatedEnvelope([invoice], {
        size: 20,
      }),
    };
  });

  apiMock.get(/\/api\/finance\/v1\/invoices\/[^/]+$/, ({ request }) => {
    assertApiHeaders(request, { tenantId: TEST_TENANT_ID });
    return { body: invoice };
  });

  apiMock.get(/\/api\/finance\/v1\/invoices\/[^/]+\/payments$/, ({ request }) => {
    assertApiHeaders(request, { tenantId: TEST_TENANT_ID });
    return {
      body: createPaginatedEnvelope(payments, {
        size: 20,
      }),
    };
  });

  apiMock.post(/\/api\/finance\/v1\/invoices\/[^/]+\/payments$/, ({ request, json }) => {
    assertApiHeaders(request, { tenantId: TEST_TENANT_ID });
    const payload = json<{
      amount: number;
      currency: string;
      method: string;
      reference: string | null;
      paidAt: string;
    }>()!;

    payments = [
      {
        id: 'pay-0000000000000000000001',
        tenantId: TEST_TENANT_ID,
        invoiceId: invoice.id,
        amount: payload.amount,
        currency: payload.currency,
        method: payload.method,
        reference: payload.reference,
        paidAt: payload.paidAt,
        recordedBy: accountingId,
        createdAt: '2026-03-22T09:30:00Z',
        receiptMediaId: null,
        receiptGeneratedAt: null,
      },
    ];
    invoice = {
      ...invoice,
      totalPaid: payload.amount,
      outstandingAmount: invoice.amount - payload.amount,
      status: 'PARTIALLY_PAID',
      updatedAt: '2026-03-22T09:30:00Z',
    };

    return { body: payments[0] };
  });

  await openBackOfficePage(page, {
    appId: 'school',
    profile: 'accounting',
    path: '/finance',
  });

  await expect(
    page.getByRole('heading', { name: 'Finance operations' }),
  ).toBeVisible();

  await page.getByRole('button', { name: 'Detail' }).click();
  await expect(
    page.getByRole('heading', { name: 'Invoice detail' }),
  ).toBeVisible();

  await page.getByRole('button', { name: 'Record payment' }).click();
  const paymentDialog = page.getByRole('dialog', { name: 'Record payment' });
  await paymentDialog.getByLabel('Amount').fill('500');
  await paymentDialog.getByLabel('Paid at').fill('2026-03-22T09:30');
  await paymentDialog.getByLabel('Reference').fill('wire-2026-0001');
  await paymentDialog.getByRole('button', { name: 'Record payment' }).click();

  await expect(
    page.getByText('Payment recorded. Receipt generation continues in the background.'),
  ).toBeVisible();
  await expect(page.getByText('wire-2026-0001')).toBeVisible();
  await expect(page.getByText('Receipt generation is still queued.')).toBeVisible();
  await expect(page.getByText(/Outstanding/)).toBeVisible();
  await expect(page.getByText(/1,000\.00/)).toBeVisible();
});
