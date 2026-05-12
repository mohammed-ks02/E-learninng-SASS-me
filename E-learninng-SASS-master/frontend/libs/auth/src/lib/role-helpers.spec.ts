import { NavSection } from '@frontend/shared-models';
import {
  describeTenantContext,
  evaluateRouteAccess,
  extractPlatformRolesFromJwt,
  filterNavSectionsByAccess,
} from './role-helpers';

function createJwt(payload: Record<string, unknown>): string {
  return [
    Buffer.from(JSON.stringify({ alg: 'none' })).toString('base64url'),
    Buffer.from(JSON.stringify(payload)).toString('base64url'),
    '',
  ].join('.');
}

describe('role-helpers', () => {
  it('extracts supported platform roles from jwt claims', () => {
    const token = createJwt({
      roles: ['ACCOUNTING'],
      realm_access: {
        roles: ['TEACHER', 'PARENT'],
      },
    });

    expect(extractPlatformRolesFromJwt(token)).toEqual([
      'ACCOUNTING',
      'TEACHER',
    ]);
  });

  it('filters navigation items with the shared access rules', () => {
    const navSections: NavSection[] = [
      {
        title: 'Workspace',
        summary: 'Role-aware menu.',
        items: [
          {
            label: 'Overview',
            path: 'overview',
            service: 'gateway',
            access: {
              appId: 'school',
              allowedRoles: ['SCHOOL_ADMIN', 'TEACHER'],
              requiresTenantContext: true,
              fallbackPath: 'overview',
            },
          },
          {
            label: 'Finance',
            path: 'finance',
            service: 'finance-service',
            access: {
              appId: 'school',
              allowedRoles: ['ACCOUNTING'],
              requiresTenantContext: true,
              fallbackPath: 'overview',
            },
          },
        ],
      },
    ];
    const filteredNav = filterNavSectionsByAccess(navSections, {
      appId: 'school',
      status: 'ready',
      isAuthenticated: true,
      actorId: 'teacher-user',
      accessToken: 'token',
      roles: ['TEACHER'],
      tenantId: '01ARZ3NDEKTSV4RRFFQ69G5FAV',
      activeTenant: {
        scope: 'tenant',
        tenantId: '01ARZ3NDEKTSV4RRFFQ69G5FAV',
        source: 'session',
      },
    });

    expect(filteredNav).toHaveLength(1);
    expect(filteredNav[0]?.items.map((item) => item.label)).toEqual([
      'Overview',
    ]);
    expect(
      describeTenantContext({
        scope: 'tenant',
        tenantId: '01ARZ3NDEKTSV4RRFFQ69G5FAV',
        source: 'session',
      }),
    ).toContain('Tenant');
  });

  it('denies routes when the app context or route roles do not match', () => {
    expect(
      evaluateRouteAccess(
        {
          appId: 'operator',
          status: 'ready',
          isAuthenticated: true,
          actorId: 'super-admin',
          accessToken: 'token',
          roles: ['SUPER_ADMIN'],
          tenantId: null,
          activeTenant: {
            scope: 'global',
            tenantId: null,
            source: 'none',
          },
        },
        {
          appId: 'school',
          allowedRoles: ['TEACHER'],
          requiresTenantContext: true,
          fallbackPath: 'overview',
        },
      ).reason,
    ).toBe('app-context');

    expect(
      evaluateRouteAccess(
        {
          appId: 'school',
          status: 'ready',
          isAuthenticated: true,
          actorId: 'teacher-user',
          accessToken: 'token',
          roles: ['TEACHER'],
          tenantId: '01ARZ3NDEKTSV4RRFFQ69G5FAV',
          activeTenant: {
            scope: 'tenant',
            tenantId: '01ARZ3NDEKTSV4RRFFQ69G5FAV',
            source: 'session',
          },
        },
        {
          appId: 'school',
          allowedRoles: ['ACCOUNTING'],
          requiresTenantContext: true,
          fallbackPath: 'overview',
        },
      ).reason,
    ).toBe('route-role');
  });
});
