import { TestBed } from '@angular/core/testing';
import { of } from 'rxjs';
import { ApiClientService } from '@frontend/api-client';
import { FinanceApiService } from './finance.api.service';

describe('FinanceApiService', () => {
  const apiClient = {
    get: jest.fn(),
    getPage: jest.fn(),
    post: jest.fn(),
  };

  beforeEach(() => {
    apiClient.get.mockReset();
    apiClient.getPage.mockReset();
    apiClient.post.mockReset();
    apiClient.get.mockReturnValue(of(null));
    apiClient.getPage.mockReturnValue(of(null));
    apiClient.post.mockReturnValue(of(null));

    TestBed.configureTestingModule({
      providers: [
        FinanceApiService,
        {
          provide: ApiClientService,
          useValue: apiClient,
        },
      ],
    });
  });

  it('lists invoices through the finance service with the current student filter', () => {
    const service = TestBed.inject(FinanceApiService);

    service.listInvoices({
      studentId: 'student-1',
      page: 1,
      size: 10,
    });

    expect(apiClient.getPage).toHaveBeenCalledWith(
      'finance',
      'invoices',
      expect.objectContaining({
        page: 1,
        size: 10,
      }),
      {
        params: {
          studentId: 'student-1',
        },
      },
    );
  });

  it('loads invoice detail without hardcoding the full URL in the component layer', () => {
    const service = TestBed.inject(FinanceApiService);

    service.getInvoice('invoice-1');

    expect(apiClient.get).toHaveBeenCalledWith('finance', 'invoices/invoice-1');
  });

  it('records a payment under the selected invoice only', () => {
    const service = TestBed.inject(FinanceApiService);

    service.recordPayment('invoice-1', {
      amount: 500,
      currency: 'MAD',
      method: 'CASH',
      reference: 'RCPT-001',
      paidAt: '2026-03-29T10:15:00.000Z',
    });

    expect(apiClient.post).toHaveBeenCalledWith(
      'finance',
      'invoices/invoice-1/payments',
      {
        amount: 500,
        currency: 'MAD',
        method: 'CASH',
        reference: 'RCPT-001',
        paidAt: '2026-03-29T10:15:00.000Z',
      },
    );
  });
});
