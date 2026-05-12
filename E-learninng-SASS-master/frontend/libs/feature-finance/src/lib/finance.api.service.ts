import { Injectable, inject } from '@angular/core';
import { ApiClientService } from '@frontend/api-client';
import {
  FinanceInvoiceRecord,
  FinanceInvoicesQuery,
  FinancePaymentRecord,
  GenerateFinanceInvoicePayload,
  RecordFinancePaymentPayload,
} from './finance.models';

@Injectable({
  providedIn: 'root',
})
export class FinanceApiService {
  private readonly apiClient = inject(ApiClientService);

  generateInvoice(payload: GenerateFinanceInvoicePayload) {
    return this.apiClient.post<FinanceInvoiceRecord, GenerateFinanceInvoicePayload>(
      'finance',
      'invoices/generate',
      payload,
    );
  }

  listInvoices(query: FinanceInvoicesQuery) {
    return this.apiClient.getPage<FinanceInvoiceRecord>(
      'finance',
      'invoices',
      {
        page: query.page,
        size: query.size,
      },
      {
        params: {
          studentId: query.studentId,
        },
      },
    );
  }

  getInvoice(invoiceId: string) {
    return this.apiClient.get<FinanceInvoiceRecord>('finance', `invoices/${invoiceId}`);
  }

  listPayments(invoiceId: string, page: number, size: number) {
    return this.apiClient.getPage<FinancePaymentRecord>(
      'finance',
      `invoices/${invoiceId}/payments`,
      {
        page,
        size,
      },
    );
  }

  recordPayment(invoiceId: string, payload: RecordFinancePaymentPayload) {
    return this.apiClient.post<FinancePaymentRecord, RecordFinancePaymentPayload>(
      'finance',
      `invoices/${invoiceId}/payments`,
      payload,
    );
  }
}
