import { TestBed } from '@angular/core/testing';
import { signal } from '@angular/core';
import {
  ActivatedRoute,
  Router,
  convertToParamMap,
} from '@angular/router';
import { BehaviorSubject } from 'rxjs';
import { FinanceFacade } from '../finance.facade';
import { FinanceWorkspacePageComponent } from './finance-workspace-page.component';

describe('FinanceWorkspacePageComponent', () => {
  const queryParamMap$ = new BehaviorSubject(
    convertToParamMap({
      view: 'generate',
    }),
  );
  let currentParamMap = convertToParamMap({
    view: 'generate',
  });

  const router = {
    navigate: jest.fn().mockResolvedValue(true),
  };

  const facade = {
    vm: signal({
      tenantLabel: 'Tenant 01ARZ3',
      roleLabel: 'ACCOUNTING',
      actorLabel: 'accounting-1',
      lastUpdatedLabel: 'Updated Mar 29, 10:00 AM',
      invoicesQuery: {
        studentId: null,
        page: 0,
        size: 10,
      },
      selectedInvoiceId: null,
      selectedInvoice: {
        id: 'invoice-1',
        tenantId: 'tenant-1',
        studentId: 'student-1',
        parentId: 'parent-1',
        feePlanId: 'fee-plan-1',
        amount: 1200,
        currency: 'MAD' as const,
        status: 'ISSUED',
        dueDate: '2026-04-01',
        issuedAt: '2026-03-29T08:00:00Z',
        totalPaid: 0,
        outstandingAmount: 1200,
        createdAt: '2026-03-29T08:00:00Z',
        updatedAt: '2026-03-29T08:00:00Z',
      },
      paymentsPage: 0,
      invoicesState: {
        status: 'ready' as const,
        page: {
          content: [
            {
              id: 'invoice-1',
              tenantId: 'tenant-1',
              studentId: 'student-1',
              parentId: 'parent-1',
              feePlanId: 'fee-plan-1',
              amount: 1200,
              currency: 'MAD' as const,
              status: 'ISSUED',
              dueDate: '2026-04-01',
              issuedAt: '2026-03-29T08:00:00Z',
              totalPaid: 0,
              outstandingAmount: 1200,
              createdAt: '2026-03-29T08:00:00Z',
              updatedAt: '2026-03-29T08:00:00Z',
            },
          ],
          page: 0,
          size: 10,
          totalElements: 1,
          totalPages: 1,
          hasPrevious: false,
          hasNext: false,
          isEmpty: false,
        },
        message: '',
      },
      invoiceState: {
        status: 'ready' as const,
        data: {
          id: 'invoice-1',
          tenantId: 'tenant-1',
          studentId: 'student-1',
          parentId: 'parent-1',
          feePlanId: 'fee-plan-1',
          amount: 1200,
          currency: 'MAD' as const,
          status: 'ISSUED',
          dueDate: '2026-04-01',
          issuedAt: '2026-03-29T08:00:00Z',
          totalPaid: 0,
          outstandingAmount: 1200,
          createdAt: '2026-03-29T08:00:00Z',
          updatedAt: '2026-03-29T08:00:00Z',
        },
        message: '',
      },
      paymentsState: {
        status: 'ready' as const,
        page: {
          content: [],
          page: 0,
          size: 10,
          totalElements: 0,
          totalPages: 0,
          hasPrevious: false,
          hasNext: false,
          isEmpty: true,
        },
        message: '',
      },
      generateInvoiceState: {
        status: 'idle' as const,
        message: '',
      },
      recordPaymentState: {
        status: 'idle' as const,
        message: '',
      },
      actionNotice: '',
      hasAccountingRole: true,
      hasSchoolAdminRole: false,
      canGenerateInvoices: true,
      canReadInvoices: true,
      canRecordPayments: true,
      selectedInvoicePayable: true,
    }),
    setInvoicesQuery: jest.fn(),
    setInvoiceId: jest.fn(),
    refreshInvoices: jest.fn(),
    refreshSelectedInvoiceContext: jest.fn(),
    resetActionState: jest.fn(),
  };

  beforeEach(async () => {
    currentParamMap = convertToParamMap({
      view: 'generate',
    });
    queryParamMap$.next(currentParamMap);

    router.navigate.mockClear();
    facade.setInvoicesQuery.mockReset();
    facade.setInvoiceId.mockReset();
    facade.refreshInvoices.mockReset();
    facade.refreshSelectedInvoiceContext.mockReset();

    await TestBed.configureTestingModule({
      imports: [FinanceWorkspacePageComponent],
      providers: [
        {
          provide: Router,
          useValue: router,
        },
        {
          provide: ActivatedRoute,
          useValue: {
            queryParamMap: queryParamMap$.asObservable(),
            snapshot: {
              get queryParamMap() {
                return currentParamMap;
              },
            },
          },
        },
      ],
    })
      .overrideComponent(FinanceWorkspacePageComponent, {
        set: {
          providers: [
            {
              provide: FinanceFacade,
              useValue: facade,
            },
          ],
        },
      })
      .compileComponents();
  });

  it('keeps the finance route inside the shell while moving from invoice generation to detail and back', async () => {
    const fixture = TestBed.createComponent(FinanceWorkspacePageComponent);
    fixture.detectChanges();
    await fixture.whenStable();
    fixture.detectChanges();

    expect((fixture.nativeElement as HTMLElement).textContent).toContain(
      'Generate invoice',
    );
    expect(facade.setInvoiceId).toHaveBeenCalledWith(null);

    clickButton(fixture.nativeElement as HTMLElement, 'Invoices');

    expect(router.navigate).toHaveBeenCalledWith([], {
      relativeTo: expect.any(Object),
      queryParams: {
        view: null,
        studentId: null,
        page: null,
        invoiceId: null,
      },
    });

    currentParamMap = convertToParamMap({
      invoiceId: 'invoice-1',
    });
    queryParamMap$.next(currentParamMap);
    fixture.detectChanges();
    await fixture.whenStable();
    fixture.detectChanges();

    expect((fixture.nativeElement as HTMLElement).textContent).toContain(
      'Invoice detail',
    );

    clickButton(fixture.nativeElement as HTMLElement, 'Back to invoices');

    expect(router.navigate).toHaveBeenLastCalledWith([], {
      relativeTo: expect.any(Object),
      queryParams: {
        view: null,
        studentId: null,
        page: null,
        invoiceId: null,
      },
    });
  });
});

function clickButton(root: HTMLElement, label: string): void {
  const button = Array.from(root.querySelectorAll('button')).find(
    (candidate) => candidate.textContent?.includes(label),
  ) as HTMLButtonElement | undefined;

  expect(button).toBeDefined();
  button?.click();
}
