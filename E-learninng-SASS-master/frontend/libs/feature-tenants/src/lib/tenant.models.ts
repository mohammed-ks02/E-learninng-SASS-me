export const TENANT_STATUSES = ['ACTIVE', 'SUSPENDED', 'ARCHIVED'] as const;

export type TenantStatus = (typeof TENANT_STATUSES)[number];

export interface TenantRecord {
  id: string;
  name: string;
  slug: string;
  status: TenantStatus;
  plan: string | null;
  contactEmail: string | null;
  createdAt: string;
  updatedAt: string;
}

export interface CreateTenantPayload {
  name: string;
  slug: string;
  plan: string | null;
  contactEmail: string | null;
}

export interface UpdateTenantStatusPayload {
  status: TenantStatus;
}

export type TenantWorkspaceView = 'create' | 'detail';

export type TenantWorkspaceEntryPoint = 'provisioning' | 'lifecycle';

export type TenantTouchSource = 'created' | 'opened' | 'updated';

export interface TenantRecentRecord {
  id: string;
  name: string;
  slug: string;
  status: TenantStatus;
  touchedAt: string;
  source: TenantTouchSource;
}

export type TenantResourceStatus = 'idle' | 'loading' | 'ready' | 'error';

export interface TenantResourceState<T> {
  status: TenantResourceStatus;
  data: T | null;
  message: string;
}

export type TenantActionStatus = 'idle' | 'submitting' | 'error';

export interface TenantActionState {
  status: TenantActionStatus;
  message: string;
}

export interface TenantWorkspaceVm {
  roleLabel: string;
  actorLabel: string;
  lastUpdatedLabel: string;
  selectedTenantId: string | null;
  selectedTenant: TenantRecord | null;
  recentTenants: readonly TenantRecentRecord[];
  detailState: TenantResourceState<TenantRecord>;
  createState: TenantActionState;
  statusState: TenantActionState;
  actionNotice: string;
  canManageTenants: boolean;
}
