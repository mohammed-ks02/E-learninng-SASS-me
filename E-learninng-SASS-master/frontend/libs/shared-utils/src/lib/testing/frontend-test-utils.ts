import {
  ApiPageResult,
  AuthSessionSnapshot,
  FRONTEND_APP_ACCESS_POLICIES,
  FrontendAppId,
  PlatformRole,
} from '@frontend/shared-models';

interface TestPageResultOptions {
  page?: number;
  size?: number;
  totalElements?: number;
  totalPages?: number;
}

export function createTestJwt(payload: Record<string, unknown>): string {
  return [
    encodeSegment({ alg: 'none', typ: 'JWT' }),
    encodeSegment(payload),
    '',
  ].join('.');
}

export function createTestSessionSnapshot(
  overrides: Partial<AuthSessionSnapshot> = {},
): AuthSessionSnapshot {
  const appId = overrides.appId ?? 'school';
  const policy = FRONTEND_APP_ACCESS_POLICIES[appId];
  const roles =
    overrides.roles ?? defaultRolesForApp(appId);
  const tenantId =
    overrides.tenantId !== undefined
      ? overrides.tenantId
      : policy.requiresTenantContext
        ? '01ARZ3NDEKTSV4RRFFQ69G5FAV'
        : null;

  return {
    appId,
    status: overrides.status ?? 'ready',
    isAuthenticated: overrides.isAuthenticated ?? true,
    actorId: overrides.actorId ?? 'actor-1',
    accessToken:
      overrides.accessToken ??
      (overrides.isAuthenticated === false ? null : 'token'),
    roles,
    tenantId,
    activeTenant: overrides.activeTenant ?? {
      scope: policy.scope,
      tenantId,
      source: tenantId ? 'session' : 'none',
    },
  };
}

export function createTestApiPageResult<T>(
  content: readonly T[],
  options: TestPageResultOptions = {},
): ApiPageResult<T> {
  const page = Math.max(0, Math.trunc(options.page ?? 0));
  const size = Math.max(1, Math.trunc(options.size ?? (content.length || 10)));
  const totalElements = Math.max(
    0,
    Math.trunc(options.totalElements ?? content.length),
  );
  const totalPages = Math.max(
    0,
    Math.trunc(
      options.totalPages ??
        (totalElements === 0 ? 0 : Math.ceil(totalElements / size)),
    ),
  );

  return {
    content,
    page,
    size,
    totalElements,
    totalPages,
    hasPrevious: page > 0,
    hasNext: page + 1 < totalPages,
    isEmpty: content.length === 0,
  };
}

function defaultRolesForApp(appId: FrontendAppId): readonly PlatformRole[] {
  return appId === 'operator' ? ['SUPER_ADMIN'] : ['SCHOOL_ADMIN'];
}

function encodeSegment(value: unknown): string {
  const serializedValue = JSON.stringify(value);
  const globalBuffer = globalThis as {
    Buffer?: {
      from: (
        input: string,
        encoding?: string,
      ) => { toString: (encoding: string) => string };
    };
    btoa?: (input: string) => string;
  };

  if (globalBuffer.Buffer) {
    return globalBuffer.Buffer.from(serializedValue).toString('base64url');
  }

  if (typeof globalBuffer.btoa === 'function') {
    return globalBuffer
      .btoa(serializedValue)
      .replace(/\+/g, '-')
      .replace(/\//g, '_')
      .replace(/=+$/g, '');
  }

  throw new Error('No base64url encoder is available for test JWT generation.');
}
