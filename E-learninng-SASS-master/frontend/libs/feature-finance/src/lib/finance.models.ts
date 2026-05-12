import { ApiPageResult } from '@frontend/shared-models';

export const FINANCE_CURRENCIES = ['MAD', 'EUR', 'USD', 'XOF', 'XAF'] as const;

export type FinanceCurrencyCode = (typeof FINANCE_CURRENCIES)[number];

export const FINANCE_PAYMENT_METHODS = [
  'CASH',
  'BANK_TRANSFER',
  'CHECK',
  'ONLINE',
] as const;

export type FinancePaymentMethod = (typeof FINANCE_PAYMENT_METHODS)[number];

export type FinanceWorkspaceView = 'generate' | 'invoices';

export type FinanceMoneyValue = number | string;

export interface FinanceInvoiceRecord {
  id: string;
  tenantId: string;
  studentId: string;
  parentId: string;
  feePlanId: string;
  amount: FinanceMoneyValue;
  currency: FinanceCurrencyCode;
  status: string;
  dueDate: string | null;
  issuedAt: string | null;
  totalPaid: FinanceMoneyValue;
  outstandingAmount: FinanceMoneyValue;
  createdAt: string;
  updatedAt: string;
}

export interface FinancePaymentRecord {
  id: string;
  tenantId: string;
  invoiceId: string;
  amount: FinanceMoneyValue;
  currency: FinanceCurrencyCode;
  method: FinancePaymentMethod | string;
  reference: string | null;
  paidAt: string;
  recordedBy: string;
  createdAt: string;
  receiptMediaId: string | null;
  receiptGeneratedAt: string | null;
}

export interface GenerateFinanceInvoicePayload {
  studentId: string;
  feePlanId: string;
  parentId: string;
  idempotencyKey: string | null;
}

export interface RecordFinancePaymentPayload {
  amount: number;
  currency: FinanceCurrencyCode;
  method: FinancePaymentMethod;
  reference: string | null;
  paidAt: string;
}

export interface FinanceInvoicesQuery {
  studentId: string | null;
  page: number;
  size: number;
}

export type ResourceStateStatus =
  | 'idle'
  | 'loading'
  | 'ready'
  | 'empty'
  | 'error';

export interface ResourceState<T> {
  status: ResourceStateStatus;
  data: T | null;
  message: string;
}

export interface PaginatedResourceState<T> {
  status: ResourceStateStatus;
  page: ApiPageResult<T> | null;
  message: string;
}

export interface ResourceActionState {
  status: 'idle' | 'submitting' | 'error';
  message: string;
}

export interface FinanceVm {
  tenantLabel: string;
  roleLabel: string;
  actorLabel: string;
  lastUpdatedLabel: string;
  invoicesQuery: FinanceInvoicesQuery;
  selectedInvoiceId: string | null;
  selectedInvoice: FinanceInvoiceRecord | null;
  paymentsPage: number;
  invoicesState: PaginatedResourceState<FinanceInvoiceRecord>;
  invoiceState: ResourceState<FinanceInvoiceRecord>;
  paymentsState: PaginatedResourceState<FinancePaymentRecord>;
  generateInvoiceState: ResourceActionState;
  recordPaymentState: ResourceActionState;
  actionNotice: string;
  hasAccountingRole: boolean;
  hasSchoolAdminRole: boolean;
  canGenerateInvoices: boolean;
  canReadInvoices: boolean;
  canRecordPayments: boolean;
  selectedInvoicePayable: boolean;
}
