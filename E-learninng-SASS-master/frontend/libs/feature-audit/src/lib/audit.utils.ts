import {
  AuditLogRecord,
  AuditSearchQuery,
  AuditTimelineQuery,
  AuditWorkspaceView,
} from './audit.models';

export const DEFAULT_AUDIT_SEARCH_QUERY: AuditSearchQuery = {
  tenantId: null,
  actorId: null,
  action: null,
  entityType: null,
  entityId: null,
  correlationId: null,
  from: null,
  to: null,
  page: 0,
  size: 20,
};

export const DEFAULT_AUDIT_TIMELINE_QUERY: AuditTimelineQuery = {
  correlationId: null,
  page: 0,
  size: 20,
};

const DATETIME_FORMATTER = new Intl.DateTimeFormat('en-US', {
  month: 'short',
  day: 'numeric',
  year: 'numeric',
  hour: '2-digit',
  minute: '2-digit',
});

export function sameAuditSearchQuery(
  left: AuditSearchQuery,
  right: AuditSearchQuery,
): boolean {
  return (
    left.tenantId === right.tenantId &&
    left.actorId === right.actorId &&
    left.action === right.action &&
    left.entityType === right.entityType &&
    left.entityId === right.entityId &&
    left.correlationId === right.correlationId &&
    left.from === right.from &&
    left.to === right.to &&
    left.page === right.page &&
    left.size === right.size
  );
}

export function sameAuditTimelineQuery(
  left: AuditTimelineQuery,
  right: AuditTimelineQuery,
): boolean {
  return (
    left.correlationId === right.correlationId &&
    left.page === right.page &&
    left.size === right.size
  );
}

export function normalizeAuditView(
  value: string | null | undefined,
): AuditWorkspaceView | null {
  return value === 'search' || value === 'timeline' ? value : null;
}

export function normalizeAuditText(
  value: string | null | undefined,
): string | null {
  return typeof value === 'string' && value.trim() ? value.trim() : null;
}

export function normalizeAuditInstant(
  value: string | null | undefined,
): string | null {
  const normalizedValue = normalizeAuditText(value);

  if (!normalizedValue) {
    return null;
  }

  const parsedDate = new Date(normalizedValue);

  return Number.isNaN(parsedDate.getTime()) ? null : parsedDate.toISOString();
}

export function normalizeAuditPage(
  value: string | null | undefined,
): number {
  const numericValue = Number(value);

  return Number.isInteger(numericValue) && numericValue >= 0 ? numericValue : 0;
}

export function compactId(value: string | null | undefined): string {
  if (!value) {
    return 'Unknown';
  }

  return value.length <= 10 ? value : `${value.slice(0, 6)}...${value.slice(-4)}`;
}

export function humanizeAuditValue(
  value: string | null | undefined,
): string {
  if (!value) {
    return 'Unknown';
  }

  return value
    .toLowerCase()
    .split('_')
    .map((fragment) => fragment.charAt(0).toUpperCase() + fragment.slice(1))
    .join(' ');
}

export function formatDateTime(value: string | null | undefined): string {
  const parsedDate = value ? new Date(value) : null;

  return parsedDate && !Number.isNaN(parsedDate.getTime())
    ? DATETIME_FORMATTER.format(parsedDate)
    : 'Time unavailable';
}

export function toDateTimeLocalValue(
  value: string | null | undefined,
): string {
  const normalizedValue = normalizeAuditInstant(value);

  if (!normalizedValue) {
    return '';
  }

  const date = new Date(normalizedValue);
  const month = `${date.getMonth() + 1}`.padStart(2, '0');
  const day = `${date.getDate()}`.padStart(2, '0');
  const hours = `${date.getHours()}`.padStart(2, '0');
  const minutes = `${date.getMinutes()}`.padStart(2, '0');

  return `${date.getFullYear()}-${month}-${day}T${hours}:${minutes}`;
}

export function fromDateTimeLocalValue(
  value: string | null | undefined,
): string | null {
  const normalizedValue = normalizeAuditText(value);

  if (!normalizedValue) {
    return null;
  }

  const date = new Date(normalizedValue);

  return Number.isNaN(date.getTime()) ? null : date.toISOString();
}

export function auditEntityLabel(auditLog: AuditLogRecord): string {
  const entityType = humanizeAuditValue(auditLog.entityType);

  return auditLog.entityId
    ? `${entityType} ${compactId(auditLog.entityId)}`
    : entityType;
}
