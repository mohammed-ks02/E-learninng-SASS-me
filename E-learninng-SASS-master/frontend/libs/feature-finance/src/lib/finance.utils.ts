import {
  FinanceCurrencyCode,
  FinanceInvoiceRecord,
  FinanceInvoicesQuery,
  FinanceMoneyValue,
  FinancePaymentRecord,
  FinanceWorkspaceView,
} from './finance.models';

export const DEFAULT_FINANCE_INVOICES_QUERY: FinanceInvoicesQuery = {
  studentId: null,
  page: 0,
  size: 10,
};

export const DEFAULT_FINANCE_PAYMENTS_PAGE_SIZE = 10;

const MONEY_FORMATTERS = new Map<string, Intl.NumberFormat>();
const DATE_FORMATTER = new Intl.DateTimeFormat('en-US', {
  month: 'short',
  day: 'numeric',
  year: 'numeric',
});
const DATETIME_FORMATTER = new Intl.DateTimeFormat('en-US', {
  month: 'short',
  day: 'numeric',
  year: 'numeric',
  hour: '2-digit',
  minute: '2-digit',
});

export function sameFinanceInvoicesQuery(
  left: FinanceInvoicesQuery,
  right: FinanceInvoicesQuery,
): boolean {
  return (
    left.studentId === right.studentId &&
    left.page === right.page &&
    left.size === right.size
  );
}

export function normalizeFinanceQueryText(
  value: string | null | undefined,
): string | null {
  return typeof value === 'string' && value.trim() ? value.trim() : null;
}

export function normalizeFinanceId(
  value: string | null | undefined,
): string | null {
  return normalizeFinanceQueryText(value);
}

export function normalizeFinanceView(
  value: string | null | undefined,
): FinanceWorkspaceView | null {
  return value === 'generate' || value === 'invoices' ? value : null;
}

export function normalizePageNumber(value: string | null | undefined): number {
  const numericValue = Number(value);

  return Number.isInteger(numericValue) && numericValue >= 0 ? numericValue : 0;
}

export function compactId(value: string | null | undefined): string {
  if (!value) {
    return 'Unknown';
  }

  return value.length <= 10 ? value : `${value.slice(0, 6)}...${value.slice(-4)}`;
}

export function humanizeEnum(value: string | null | undefined): string {
  if (!value) {
    return 'Unknown';
  }

  const normalized = value.toLowerCase().replace(/_/g, ' ');

  return normalized.charAt(0).toUpperCase() + normalized.slice(1);
}

export function toMoneyNumber(value: FinanceMoneyValue | null | undefined): number {
  const numericValue = typeof value === 'number' ? value : Number(value);

  return Number.isFinite(numericValue) ? numericValue : 0;
}

export function formatMoney(
  amount: FinanceMoneyValue | null | undefined,
  currency: FinanceCurrencyCode | string | null | undefined,
): string {
  if (!currency) {
    return '--';
  }

  const numericAmount = toMoneyNumber(amount);
  const formatter =
    MONEY_FORMATTERS.get(currency) ??
    new Intl.NumberFormat('en-US', {
      style: 'currency',
      currency,
      maximumFractionDigits: 2,
    });

  MONEY_FORMATTERS.set(currency, formatter);

  return formatter.format(numericAmount);
}

export function formatDate(value: string | null | undefined): string {
  const parsedDate = value ? new Date(value) : null;

  return parsedDate && !Number.isNaN(parsedDate.getTime())
    ? DATE_FORMATTER.format(parsedDate)
    : 'Date unavailable';
}

export function formatDateTime(value: string | null | undefined): string {
  const parsedDate = value ? new Date(value) : null;

  return parsedDate && !Number.isNaN(parsedDate.getTime())
    ? DATETIME_FORMATTER.format(parsedDate)
    : 'Time unavailable';
}

export function formatDateTimeLocalValue(reference = new Date()): string {
  const year = reference.getFullYear();
  const month = `${reference.getMonth() + 1}`.padStart(2, '0');
  const day = `${reference.getDate()}`.padStart(2, '0');
  const hour = `${reference.getHours()}`.padStart(2, '0');
  const minute = `${reference.getMinutes()}`.padStart(2, '0');

  return `${year}-${month}-${day}T${hour}:${minute}`;
}

export function parseDateTimeLocal(value: string): string | null {
  if (!value.trim()) {
    return null;
  }

  const parsedDate = new Date(value);

  return Number.isNaN(parsedDate.getTime()) ? null : parsedDate.toISOString();
}

export function canInvoiceAcceptPayment(
  invoice: FinanceInvoiceRecord | null | undefined,
): boolean {
  if (!invoice) {
    return false;
  }

  return (
    ['ISSUED', 'PARTIALLY_PAID', 'OVERDUE'].includes(invoice.status) &&
    toMoneyNumber(invoice.outstandingAmount) > 0
  );
}

export function paymentReceiptLabel(payment: FinancePaymentRecord): string {
  return payment.receiptMediaId ? 'Receipt ready' : 'Receipt queued';
}

export function paymentReceiptTone(
  payment: FinancePaymentRecord,
): 'success' | 'accent' {
  return payment.receiptMediaId ? 'success' : 'accent';
}
