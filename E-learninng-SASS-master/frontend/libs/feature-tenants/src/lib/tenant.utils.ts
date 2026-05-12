import { StatusBadgeTone } from '@frontend/ui';
import {
  TenantRecentRecord,
  TenantStatus,
  TENANT_STATUSES,
  TenantTouchSource,
  TenantWorkspaceEntryPoint,
  TenantWorkspaceView,
} from './tenant.models';

export const DEFAULT_TENANT_WORKSPACE_VIEW: Record<
  TenantWorkspaceEntryPoint,
  TenantWorkspaceView
> = {
  provisioning: 'create',
  lifecycle: 'detail',
};

export function compactId(value: string | null | undefined): string {
  if (typeof value !== 'string' || !value.trim()) {
    return 'Awaiting';
  }

  return value.length <= 10 ? value : `${value.slice(0, 6)}...${value.slice(-4)}`;
}

export function normalizeTenantText(
  value: string | null | undefined,
): string | null {
  return typeof value === 'string' && value.trim() ? value.trim() : null;
}

export function normalizeTenantId(value: string | null | undefined): string | null {
  return normalizeTenantText(value);
}

export function normalizeTenantView(
  value: string | null | undefined,
): TenantWorkspaceView | null {
  return value === 'create' || value === 'detail' ? value : null;
}

export function normalizeTenantStatus(
  value: string | null | undefined,
): TenantStatus | null {
  const normalized = normalizeTenantText(value)?.toUpperCase();

  return isTenantStatus(normalized) ? normalized : null;
}

export function tenantStatusTone(
  status: TenantStatus | string | null | undefined,
): StatusBadgeTone {
  switch (normalizeTenantStatus(status)) {
    case 'ACTIVE':
      return 'success';
    case 'SUSPENDED':
      return 'warning';
    case 'ARCHIVED':
      return 'danger';
    default:
      return 'neutral';
  }
}

export function humanizeTenantStatus(
  status: TenantStatus | string | null | undefined,
): string {
  switch (normalizeTenantStatus(status)) {
    case 'ACTIVE':
      return 'Active';
    case 'SUSPENDED':
      return 'Suspended';
    case 'ARCHIVED':
      return 'Archived';
    default:
      return 'Unknown';
  }
}

export function describeTouchSource(source: TenantTouchSource): string {
  switch (source) {
    case 'created':
      return 'Created';
    case 'opened':
      return 'Opened';
    case 'updated':
      return 'Status updated';
  }
}

export function buildTenantAuditQueryParams(tenantId: string) {
  return {
    tenantId,
    entityType: 'Tenant',
    entityId: tenantId,
  };
}

export function mergeRecentTenants(
  current: readonly TenantRecentRecord[],
  next: TenantRecentRecord,
  maxEntries = 6,
): readonly TenantRecentRecord[] {
  return [next, ...current.filter((candidate) => candidate.id !== next.id)].slice(
    0,
    maxEntries,
  );
}

function isTenantStatus(value: string | null | undefined): value is TenantStatus {
  return TENANT_STATUSES.some((candidate) => candidate === value);
}
