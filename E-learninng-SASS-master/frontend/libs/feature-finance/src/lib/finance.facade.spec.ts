import { TestBed } from '@angular/core/testing';
import { PLATFORM_ID, signal } from '@angular/core';
import { of, throwError } from 'rxjs';
import { ApiRequestError } from '@frontend/api-client';
import { AuthSessionFacade, TenantContextService } from '@frontend/auth';
import { AuthSessionSnapshot } from '@frontend/shared-models';
import { FinanceApiService } from './finance.api.service';
import { FinanceFacade } from './finance.facade';
import {
  FinanceInvoiceRecord,
  FinancePaymentRecord,
  GenerateFinanceInvoicePayload,
  RecordFinancePaymentPayload,
} from './finance.models';

function createReadySession(
  roles: readonly AuthSessionSnapshot['roles'] = ['ACCOUNTING'],
): AuthSessionSnapshot {
  return {
    appId: 'school',
    status: 'ready',
    isAuthenticated: true,
    actorId: 'accounting-1',
    accessToken: 'token',
    roles,
    tenantId: '01ARZ3NDEKTSV4RRFFQ69G5FAV',
    activeTenant: {
      scope: 'tenant',
      tenantId: '01ARZ3NDEKTSV4RRFFQ69G5FAV',
      source: 'session',
    },
  };
}

function createPageResult<T>(
  content: readonly T[],
  page = 0,
  size = 10,
) {
  return {
    content,
    page,
    size,
    totalElements: content.length,
    totalPages: content.length ? 1 : 0,
    hasPrevious: false,
    hasNext: false,
    isEmpty: content.length === 0,
  };
}

describe('FinanceFacade', () => {
  const session = signal<AuthSessionSnapshot>(createReadySession());
  const tenantId = signal('01ARZ3NDEKTSV4RRFFQ69G5FAV');
  const api = {
    generateInvoice: jest.fn(),
    listInvoices: jest.fn(),
    getInvoice: jest.fn(),
    listPayments: jest.fn(),
    recordPayment: jest.fn(),
  };

  let currentInvoice: FinanceInvoiceRecord = {
    id: 'invoice-1',
    tenantId: tenantId(),
    studentId: 'student-1',
    parentId: 'parent-1',
    feePlanId: 'fee-plan-1',
    amount: 1200,
    currency: 'MAD',
    status: 'ISSUED',
    dueDate: '2026-04-01',
    issuedAt: '2026-03-29T08:00:00Z',
    totalPaid: 0,
    outstandingAmount: 1200,
    createdAt: '2026-03-29T08:00:00Z',
    updatedAt: '2026-03-29T08:00:00Z',
  };
  let payments: FinancePaymentRecord[] = [];

  beforeEach(() => {
    session.set(createReadySession());
    currentInvoice = {
      id: 'invoice-1',
      tenantId: tenantId(),
      studentId: 'student-1',
      parentId: 'parent-1',
      feePlanId: 'fee-plan-1',
      amount: 1200,
      currency: 'MAD',
      status: 'ISSUED',
      dueDate: '2026-04-01',
      issuedAt: '2026-03-29T08:00:00Z',
      totalPaid: 0,
      outstandingAmount: 1200,
      createdAt: '2026-03-29T08:00:00Z',
      updatedAt: '2026-03-29T08:00:00Z',
    };
    payments = [];

    api.generateInvoice.mockReset();
    api.listInvoices.mockReset();
    api.getInvoice.mockReset();
    api.listPayments.mockReset();
    api.recordPayment.mockReset();

    api.generateInvoice.mockImplementation(
      (payload: GenerateFinanceInvoicePayload) => {
        currentInvoice = {
          ...currentInvoice,
          id: 'invoice-2',
          studentId: payload.studentId,
          parentId: payload.parentId,
          feePlanId: payload.feePlanId,
          amount: 1500,
          totalPaid: 0,
          outstandingAmount: 1500,
          status: 'ISSUED',
          updatedAt: '2026-03-29T09:00:00Z',
        };

        return of(currentInvoice);
      },
    );
    api.listInvoices.mockImplementation(() => of(createPageResult([currentInvoice])));
    api.getInvoice.mockImplementation(() => of(currentInvoice));
    api.listPayments.mockImplementation(() => of(createPageResult(payments)));
    api.recordPayment.mockImplementation(
      (_invoiceId: string, payload: RecordFinancePaymentPayload) => {
        const nextTotalPaid = Number(currentInvoice.totalPaid) + payload.amount;
        const nextOutstanding = Math.max(Number(currentInvoice.amount) - nextTotalPaid, 0);

        currentInvoice = {
          ...currentInvoice,
          status: nextOutstanding === 0 ? 'PAID' : 'PARTIALLY_PAID',
          totalPaid: nextTotalPaid,
          outstandingAmount: nextOutstanding,
          updatedAt: '2026-03-29T09:30:00Z',
        };

        const payment: FinancePaymentRecord = {
          id: `payment-${payments.length + 1}`,
          tenantId: tenantId(),
          invoiceId: currentInvoice.id,
          amount: payload.amount,
          currency: payload.currency,
          method: payload.method,
          reference: payload.reference,
          paidAt: payload.paidAt,
          recordedBy: 'accounting-1',
          createdAt: '2026-03-29T09:30:00Z',
          receiptMediaId: null,
          receiptGeneratedAt: null,
        };
        payments = [payment, ...payments];

        return of(payment);
      },
    );

    TestBed.configureTestingModule({
      providers: [
        FinanceFacade,
        {
          provide: PLATFORM_ID,
          useValue: 'browser',
        },
        {
          provide: FinanceApiService,
          useValue: api,
        },
        {
          provide: AuthSessionFacade,
          useValue: {
            session,
          },
        },
        {
          provide: TenantContextService,
          useValue: {
            tenantId,
          },
        },
      ],
    });
  });

  it('loads invoice queue, detail, and invoice-scoped payments for accounting sessions', () => {
    const facade = TestBed.inject(FinanceFacade);
    TestBed.flushEffects();

    facade.setInvoiceId('invoice-1');
    TestBed.flushEffects();

    expect(api.listInvoices).toHaveBeenCalledWith({
      studentId: null,
      page: 0,
      size: 10,
    });
    expect(api.getInvoice).toHaveBeenCalledWith('invoice-1');
    expect(api.listPayments).toHaveBeenCalledWith('invoice-1', 0, 10);
    expect(facade.vm().selectedInvoice?.id).toBe('invoice-1');
    expect(facade.vm().canRecordPayments).toBe(true);
  });

  it('supports invoice generation and payment recording while keeping receipt generation asynchronous', async () => {
    const facade = TestBed.inject(FinanceFacade);
    TestBed.flushEffects();

    const createdInvoice = await facade.generateInvoice({
      studentId: 'student-2',
      feePlanId: 'fee-plan-2',
      parentId: 'parent-2',
      idempotencyKey: 'idem-1',
    });
    facade.setInvoiceId('invoice-2');
    TestBed.flushEffects();

    const payment = await facade.recordPayment({
      amount: 500,
      currency: 'MAD',
      method: 'BANK_TRANSFER',
      reference: 'TRX-123',
      paidAt: '2026-03-29T10:15:00.000Z',
    });
    TestBed.flushEffects();

    expect(createdInvoice?.id).toBe('invoice-2');
    expect(payment?.invoiceId).toBe('invoice-2');
    expect(api.recordPayment).toHaveBeenCalledWith('invoice-2', {
      amount: 500,
      currency: 'MAD',
      method: 'BANK_TRANSFER',
      reference: 'TRX-123',
      paidAt: '2026-03-29T10:15:00.000Z',
    });
    expect(facade.vm().selectedInvoice?.status).toBe('PARTIALLY_PAID');
    expect(facade.vm().paymentsState.page?.content[0]?.id).toBe('payment-1');
    expect(facade.vm().actionNotice).toContain(
      'Receipt generation continues in the background',
    );
  });

  it('lets school admin generate invoices without exposing accounting-only invoice reads', async () => {
    session.set(createReadySession(['SCHOOL_ADMIN']));
    const facade = TestBed.inject(FinanceFacade);
    TestBed.flushEffects();

    const createdInvoice = await facade.generateInvoice({
      studentId: 'student-3',
      feePlanId: 'fee-plan-3',
      parentId: 'parent-3',
      idempotencyKey: null,
    });
    TestBed.flushEffects();

    expect(createdInvoice?.id).toBe('invoice-2');
    expect(facade.vm().canGenerateInvoices).toBe(true);
    expect(facade.vm().canReadInvoices).toBe(false);
    expect(facade.vm().invoicesState.status).toBe('idle');
    expect(api.listInvoices).not.toHaveBeenCalled();
  });

  it('maps forbidden payment errors into a stable accounting-facing message', async () => {
    api.recordPayment.mockReturnValueOnce(
      throwError(
        () =>
          new ApiRequestError({
            status: 403,
            code: 'FORBIDDEN',
            message: 'Forbidden',
            validationErrors: [],
            correlationId: 'corr-1',
            timestamp: '2026-03-29T09:30:00.000Z',
            isNetworkError: false,
            isRetryable: false,
          }),
      ),
    );

    const facade = TestBed.inject(FinanceFacade);
    TestBed.flushEffects();

    facade.setInvoiceId('invoice-1');
    TestBed.flushEffects();

    const payment = await facade.recordPayment({
      amount: 500,
      currency: 'MAD',
      method: 'CASH',
      reference: 'RCPT-002',
      paidAt: '2026-03-29T10:15:00.000Z',
    });
    TestBed.flushEffects();

    expect(payment).toBeNull();
    expect(facade.vm().recordPaymentState.status).toBe('error');
    expect(facade.vm().recordPaymentState.message).toBe(
      'The current role cannot access this finance operation.',
    );
  });
});
