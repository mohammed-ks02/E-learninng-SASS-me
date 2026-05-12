import {
  AuthSessionSnapshot,
  FRONTEND_APP_ACCESS_POLICIES,
  NavSection,
  PlatformRole,
  PLATFORM_ROLES,
  RouteAccessRequirement,
  TenantContextSnapshot,
} from '@frontend/shared-models';
import { parseJwtPayload } from '@frontend/shared-utils';

export type AccessDecisionReason =
  | 'allowed'
  | 'app-context'
  | 'route-role'
  | 'tenant-context'
  | 'unauthenticated';

export interface AccessDecision {
  allowed: boolean;
  reason: AccessDecisionReason;
}

const PLATFORM_ROLE_SET = new Set<PlatformRole>(PLATFORM_ROLES);

export function extractPlatformRolesFromJwt(token: string): PlatformRole[] {
  const payload = parseJwtPayload<Record<string, unknown>>(token);

  if (!payload) {
    return [];
  }

  const directRoles = normalizeRoleList(payload['roles']);
  const realmAccess =
    payload['realm_access'] && typeof payload['realm_access'] === 'object'
      ? (payload['realm_access'] as Record<string, unknown>)
      : null;
  const realmRoles = normalizeRoleList(realmAccess?.['roles']);

  return Array.from(new Set([...directRoles, ...realmRoles]));
}

export function extractActorIdFromJwt(token: string): string | null {
  const payload = parseJwtPayload<Record<string, unknown>>(token);
  const actorId = payload?.['sub'];

  return typeof actorId === 'string' && actorId.trim()
    ? actorId.trim()
    : null;
}

export function hasRole(
  roles: readonly PlatformRole[],
  expectedRole: PlatformRole,
): boolean {
  return roles.includes(expectedRole);
}

export function hasAnyRole(
  roles: readonly PlatformRole[],
  expectedRoles: readonly PlatformRole[],
): boolean {
  return expectedRoles.some((role) => roles.includes(role));
}

export function isTenantContextResolved(
  tenantContext: TenantContextSnapshot,
): boolean {
  return typeof tenantContext.tenantId === 'string' && tenantContext.tenantId.length > 0;
}

export function evaluateRouteAccess(
  session: AuthSessionSnapshot,
  access: RouteAccessRequirement,
): AccessDecision {
  const appPolicy = FRONTEND_APP_ACCESS_POLICIES[access.appId];

  if (!session.isAuthenticated) {
    return {
      allowed: false,
      reason: 'unauthenticated',
    };
  }

  if (
    session.appId !== access.appId ||
    !hasAnyRole(session.roles, appPolicy.allowedRoles)
  ) {
    return {
      allowed: false,
      reason: 'app-context',
    };
  }

  if (access.requiresTenantContext && !isTenantContextResolved(session.activeTenant)) {
    return {
      allowed: false,
      reason: 'tenant-context',
    };
  }

  if (!hasAnyRole(session.roles, access.allowedRoles)) {
    return {
      allowed: false,
      reason: 'route-role',
    };
  }

  return {
    allowed: true,
    reason: 'allowed',
  };
}

export function filterNavSectionsByAccess(
  navSections: readonly NavSection[],
  session: AuthSessionSnapshot,
): NavSection[] {
  return navSections
    .map((section) => ({
      ...section,
      items: section.items.filter(
        (item) => evaluateRouteAccess(session, item.access).allowed,
      ),
    }))
    .filter((section) => section.items.length > 0);
}

export function describeRoles(roles: readonly PlatformRole[]): string {
  return roles.length > 0 ? roles.join(', ') : 'No active role';
}

export function describeTenantContext(
  tenantContext: TenantContextSnapshot,
): string {
  if (tenantContext.tenantId) {
    return `Tenant: ${tenantContext.tenantId}`;
  }

  return tenantContext.scope === 'tenant'
    ? 'Tenant context required'
    : 'Global operator context';
}

function normalizeRoleList(value: unknown): PlatformRole[] {
  if (!Array.isArray(value)) {
    return [];
  }

  return value.flatMap((role) => normalizeRole(role));
}

function normalizeRole(value: unknown): PlatformRole[] {
  if (typeof value !== 'string') {
    return [];
  }

  const normalizedRole = value.trim().toUpperCase();

  return PLATFORM_ROLE_SET.has(normalizedRole as PlatformRole)
    ? [normalizedRole as PlatformRole]
    : [];
}
