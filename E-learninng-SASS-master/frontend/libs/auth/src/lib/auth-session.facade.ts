import { Injectable, computed, inject, signal } from '@angular/core';
import {
  AuthSessionSnapshot,
  FRONTEND_APP_ACCESS_POLICIES,
  FrontendAppId,
  PlatformRole,
  TenantContextSnapshot,
} from '@frontend/shared-models';
import { extractTenantIdFromJwt } from '@frontend/shared-utils';
import {
  AUTH_ACCESS_TOKEN_RESOLVER,
  AUTH_SESSION_CONFIG,
  AUTH_TENANT_ID_RESOLVER,
} from './auth.tokens';
import {
  extractActorIdFromJwt,
  extractPlatformRolesFromJwt,
  hasRole,
} from './role-helpers';

@Injectable({
  providedIn: 'root',
})
export class AuthSessionFacade {
  private readonly config = inject(AUTH_SESSION_CONFIG);
  private readonly resolveAccessToken = inject(AUTH_ACCESS_TOKEN_RESOLVER);
  private readonly resolveTenantId = inject(AUTH_TENANT_ID_RESOLVER);
  private readonly state = signal<AuthSessionSnapshot>(
    createPendingSession(this.config.appId),
  );

  readonly session = computed(() => this.state());
  readonly isResolved = computed(() => this.state().status === 'ready');
  readonly isAuthenticated = computed(() => this.state().isAuthenticated);
  readonly roles = computed(() => this.state().roles);
  readonly activeTenant = computed(() => this.state().activeTenant);

  initialize(): AuthSessionSnapshot {
    const currentSession = this.state();
    const accessToken = normalizeString(this.resolveAccessToken());
    const tenantId =
      normalizeString(this.resolveTenantId()) ??
      (accessToken ? extractTenantIdFromJwt(accessToken) : null);
    const roles = accessToken ? extractPlatformRolesFromJwt(accessToken) : [];
    const actorId = accessToken ? extractActorIdFromJwt(accessToken) : null;
    const nextSession = createResolvedSession(
      this.config.appId,
      accessToken,
      actorId,
      roles,
      tenantId,
      currentSession.activeTenant,
    );

    this.state.set(nextSession);

    return nextSession;
  }

  refresh(): AuthSessionSnapshot {
    return this.initialize();
  }

  clearSession(): void {
    this.state.set(createReadyAnonymousSession(this.config.appId));
  }

  setActiveTenantId(tenantId: string | null): void {
    this.state.update((currentSession) => ({
      ...currentSession,
      activeTenant: resolveActiveTenant(
        currentSession.appId,
        currentSession.roles,
        currentSession.tenantId,
        tenantId,
      ),
    }));
  }
}

function createPendingSession(appId: FrontendAppId): AuthSessionSnapshot {
  const policy = FRONTEND_APP_ACCESS_POLICIES[appId];

  return {
    appId,
    status: 'pending',
    isAuthenticated: false,
    actorId: null,
    accessToken: null,
    roles: [],
    tenantId: null,
    activeTenant: {
      scope: policy.scope,
      tenantId: null,
      source: 'none',
    },
  };
}

function createReadyAnonymousSession(appId: FrontendAppId): AuthSessionSnapshot {
  return {
    ...createPendingSession(appId),
    status: 'ready',
  };
}

function createResolvedSession(
  appId: FrontendAppId,
  accessToken: string | null,
  actorId: string | null,
  roles: readonly PlatformRole[],
  tenantId: string | null,
  previousTenantContext: TenantContextSnapshot,
): AuthSessionSnapshot {
  const normalizedTenantId = normalizeString(tenantId);
  const previousSelection =
    previousTenantContext.source === 'selection'
      ? previousTenantContext.tenantId
      : null;

  return {
    appId,
    status: 'ready',
    isAuthenticated: accessToken !== null,
    actorId,
    accessToken,
    roles,
    tenantId: normalizedTenantId,
    activeTenant: resolveActiveTenant(
      appId,
      roles,
      normalizedTenantId,
      previousSelection,
    ),
  };
}

function resolveActiveTenant(
  appId: FrontendAppId,
  roles: readonly PlatformRole[],
  sessionTenantId: string | null,
  requestedTenantId: string | null,
): TenantContextSnapshot {
  const policy = FRONTEND_APP_ACCESS_POLICIES[appId];
  const normalizedSessionTenantId = normalizeString(sessionTenantId);
  const normalizedRequestedTenantId = normalizeString(requestedTenantId);

  if (policy.requiresTenantContext || !hasRole(roles, 'SUPER_ADMIN')) {
    return {
      scope: policy.scope,
      tenantId: normalizedSessionTenantId,
      source: normalizedSessionTenantId ? 'session' : 'none',
    };
  }

  return {
    scope: policy.scope,
    tenantId: normalizedRequestedTenantId,
    source: normalizedRequestedTenantId ? 'selection' : 'none',
  };
}

function normalizeString(value: string | null | undefined): string | null {
  return typeof value === 'string' && value.trim() ? value.trim() : null;
}
