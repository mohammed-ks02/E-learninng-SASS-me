import { ApiPageResult, FrontendAppId } from '@frontend/shared-models';

export type AuditWorkspaceView = 'search' | 'timeline';

export interface AuditLogRecord {
  id: string;
  tenantId: string | null;
  actorId: string | null;
  actorRole: string | null;
  action: string;
  entityType: string | null;
  entityId: string | null;
  beforeState: unknown;
  afterState: unknown;
  correlationId: string | null;
  ipAddress: string | null;
  occurredAt: string;
  serviceName: string | null;
}

export interface AuditSearchQuery {
  tenantId: string | null;
  actorId: string | null;
  action: string | null;
  entityType: string | null;
  entityId: string | null;
  correlationId: string | null;
  from: string | null;
  to: string | null;
  page: number;
  size: number;
}

export interface AuditTimelineQuery {
  correlationId: string | null;
  page: number;
  size: number;
}

export type ResourceStateStatus =
  | 'idle'
  | 'loading'
  | 'ready'
  | 'empty'
  | 'error';

export interface PaginatedResourceState<T> {
  status: ResourceStateStatus;
  page: ApiPageResult<T> | null;
  message: string;
}

export interface AuditVm {
  appId: FrontendAppId;
  tenantLabel: string;
  roleLabel: string;
  actorLabel: string;
  lastUpdatedLabel: string;
  searchQuery: AuditSearchQuery;
  timelineQuery: AuditTimelineQuery;
  currentTenantFilter: string | null;
  currentTimelineCorrelationId: string | null;
  selectedAuditId: string | null;
  selectedAudit: AuditLogRecord | null;
  searchState: PaginatedResourceState<AuditLogRecord>;
  timelineState: PaginatedResourceState<AuditLogRecord>;
  canFilterTenant: boolean;
  tenantScopedByDefault: boolean;
  canReadAudit: boolean;
}
