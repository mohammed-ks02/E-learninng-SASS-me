export const FRONTEND_APP_IDS = ['school', 'operator'] as const;

export type FrontendAppId = (typeof FRONTEND_APP_IDS)[number];

export const API_SERVICES = [
  'tenant',
  'people',
  'sis',
  'learning',
  'finance',
  'comm',
  'audit',
] as const;

export type ApiServiceName = (typeof API_SERVICES)[number];

export const DEFAULT_API_PREFIX = '/api';
export const DEFAULT_API_VERSION = 'v1';
export const DEFAULT_PAGE_SIZE = 20;
export const MAX_PAGE_SIZE = 100;

export const DEFAULT_API_STORAGE_KEYS = {
  accessToken: [
    'school-saas.access-token',
    'school_saas.access_token',
    'access_token',
    'token',
  ],
  tenantId: ['school-saas.tenant-id', 'school_saas.tenant_id', 'tenant_id'],
} as const;

export const PLATFORM_ROLES = [
  'SUPER_ADMIN',
  'SCHOOL_ADMIN',
  'DIRECTION',
  'TEACHER',
  'ACCOUNTING',
] as const;

export type PlatformRole = (typeof PLATFORM_ROLES)[number];

export type FrontendAppScope = 'global' | 'tenant';

export type SessionResolutionStatus = 'pending' | 'ready';

export interface AppAccessPolicy {
  scope: FrontendAppScope;
  allowedRoles: readonly PlatformRole[];
  requiresTenantContext: boolean;
}

export const FRONTEND_APP_ACCESS_POLICIES: Record<
  FrontendAppId,
  AppAccessPolicy
> = {
  school: {
    scope: 'tenant',
    allowedRoles: ['SCHOOL_ADMIN', 'DIRECTION', 'TEACHER', 'ACCOUNTING'],
    requiresTenantContext: true,
  },
  operator: {
    scope: 'global',
    allowedRoles: ['SUPER_ADMIN'],
    requiresTenantContext: false,
  },
};

export interface HeroMetric {
  label: string;
  value: string;
  note: string;
}

export type TenantContextSource = 'none' | 'session' | 'selection';

export interface TenantContextSnapshot {
  scope: FrontendAppScope;
  tenantId: string | null;
  source: TenantContextSource;
}

export interface AuthSessionSnapshot {
  appId: FrontendAppId;
  status: SessionResolutionStatus;
  isAuthenticated: boolean;
  actorId: string | null;
  accessToken: string | null;
  roles: readonly PlatformRole[];
  tenantId: string | null;
  activeTenant: TenantContextSnapshot;
}

export interface RouteAccessRequirement {
  appId: FrontendAppId;
  allowedRoles: readonly PlatformRole[];
  requiresTenantContext: boolean;
  fallbackPath?: string;
}

export type ApiQueryPrimitive = string | number | boolean;

export type ApiQueryValue =
  | ApiQueryPrimitive
  | readonly ApiQueryPrimitive[]
  | null
  | undefined;

export type ApiQueryParams = Readonly<Record<string, ApiQueryValue>>;

export type ApiSortDirection = 'asc' | 'desc';

export interface ApiSortDescriptor {
  field: string;
  direction: ApiSortDirection;
}

export interface ApiPageRequest {
  page?: number;
  size?: number;
  sort?: ApiSortDescriptor | readonly ApiSortDescriptor[];
}

export interface ApiPaginatedResponse<T> {
  content: readonly T[];
  page: number;
  size: number;
  totalElements: number;
  totalPages: number;
}

export interface ApiPageResult<T> extends ApiPaginatedResponse<T> {
  hasPrevious: boolean;
  hasNext: boolean;
  isEmpty: boolean;
}

export interface ApiValidationError {
  field: string;
  message: string;
}

export interface ApiErrorEnvelope {
  code: string;
  message: string;
  validationErrors: readonly ApiValidationError[];
  correlationId: string;
  timestamp: string;
}

export interface ApiUiError extends ApiErrorEnvelope {
  status: number;
  isNetworkError: boolean;
  isRetryable: boolean;
}

export interface ApiClientStorageKeys {
  accessToken: readonly string[];
  tenantId: readonly string[];
}

export interface AcademicYear {
  id: string;
  tenantId: string;
  name: string;
  startDate: string;
  endDate: string;
  active: boolean;
  createdAt: string;
}

export interface CreateAcademicYearRequest {
  name: string;
  startDate: string;
  endDate: string;
  active: boolean;
}

export interface AcademicLevel {
  id: string;
  tenantId: string;
  academicYearId: string;
  name: string;
  orderIndex: number;
  createdAt: string;
}

export interface CreateAcademicLevelRequest {
  name: string;
  orderIndex: number;
}

export interface ClassGroup {
  id: string;
  tenantId: string;
  levelId: string;
  name: string;
  capacity: number;
  room: string | null;
  createdAt: string;
}

export interface CreateClassGroupRequest {
  name: string;
  capacity: number;
  room: string | null;
}

export interface AcademicSubject {
  id: string;
  tenantId: string;
  academicYearId: string;
  name: string;
  code: string | null;
  coefficient: number;
  createdAt: string;
}

export interface CreateAcademicSubjectRequest {
  name: string;
  code: string | null;
  coefficient: number;
}

export interface ApiClientConfig {
  appId: FrontendAppId;
  gatewayBaseUrl?: string;
  apiPrefix?: string;
  apiVersion?: string;
  defaultPageSize?: number;
  maxPageSize?: number;
  servicePathOverrides?: Partial<Record<ApiServiceName, string>>;
  allowDirectServiceUrls?: boolean;
  storageKeys?: Partial<ApiClientStorageKeys>;
}

export interface FrontendRuntimeConfig {
  gatewayBaseUrl?: string;
}

export interface FeaturePanel {
  title: string;
  body: string;
  bullets: readonly string[];
  badge?: string;
}

export interface FeatureDescriptor {
  slug: string;
  title: string;
  summary: string;
  service: string;
  roles: readonly PlatformRole[];
  bullets: readonly string[];
  callout: string;
  metrics: readonly HeroMetric[];
}

export interface FeatureSection {
  title: string;
  summary: string;
  features: readonly FeatureDescriptor[];
}

export interface AppTheme {
  accent: string;
  accentSoft: string;
  accentStrong: string;
  highlight: string;
  surface: string;
  ink: string;
}

export interface FrontendDefinition {
  id: FrontendAppId;
  logicalName: string;
  title: string;
  summary: string;
  audience: string;
  authRealm: string;
  gateway: string;
  workspaceNote: string;
  theme: AppTheme;
  sections: readonly FeatureSection[];
  metrics: readonly HeroMetric[];
}

export interface NavItem {
  label: string;
  path: string;
  service: string;
  access: RouteAccessRequirement;
}

export interface NavSection {
  title: string;
  summary: string;
  items: readonly NavItem[];
}

export interface ShellConfig {
  id: FrontendAppId;
  scope: FrontendAppScope;
  logicalName: string;
  title: string;
  summary: string;
  audience: string;
  authRealm: string;
  gateway: string;
  workspaceNote: string;
  theme: AppTheme;
  navSections: readonly NavSection[];
  metrics: readonly HeroMetric[];
}

export interface FeaturePageData {
  eyebrow: string;
  title: string;
  summary: string;
  service: string;
  rolesLabel: string;
  metrics: readonly HeroMetric[];
  panels: readonly FeaturePanel[];
}

export const EMPTY_FEATURE_PAGE_DATA: FeaturePageData = {
  eyebrow: '',
  title: '',
  summary: '',
  service: '',
  rolesLabel: '',
  metrics: [],
  panels: [],
};
