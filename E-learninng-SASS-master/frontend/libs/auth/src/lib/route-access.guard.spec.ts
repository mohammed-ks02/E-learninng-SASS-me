import { TestBed } from '@angular/core/testing';
import { provideRouter, Router, UrlTree } from '@angular/router';
import { AuthSessionFacade } from './auth-session.facade';
import { provideAuthSession } from './auth-session.providers';
import { routeAccessGuard } from './route-access.guard';
import { createTestJwt, createTestSessionSnapshot } from '@frontend/shared-utils';

describe('routeAccessGuard', () => {
  it('allows authorized school routes', () => {
    TestBed.configureTestingModule({
      providers: [
        provideAuthSession({
          appId: 'school',
          accessTokenResolver: () =>
            createTestJwt({
              sub: 'teacher-user',
              tenant_id: '01ARZ3NDEKTSV4RRFFQ69G5FAV',
              realm_access: {
                roles: ['TEACHER'],
              },
            }),
          tenantIdResolver: () => '01ARZ3NDEKTSV4RRFFQ69G5FAV',
        }),
        provideRouter([]),
      ],
    });

    const result = TestBed.runInInjectionContext(() =>
      routeAccessGuard(
        {
          data: {
            access: {
              appId: 'school',
              allowedRoles: ['TEACHER'],
              requiresTenantContext: true,
              fallbackPath: 'overview',
            },
          },
          routeConfig: {
            path: 'attendance',
          },
        } as never,
        {
          url: '/attendance',
        } as never,
      ),
    );

    expect(result).toBe(true);
  });

  it('redirects route-level role failures to the safe fallback route', () => {
    TestBed.configureTestingModule({
      providers: [
        provideAuthSession({
          appId: 'school',
          accessTokenResolver: () =>
            createTestJwt({
              sub: 'teacher-user',
              tenant_id: '01ARZ3NDEKTSV4RRFFQ69G5FAV',
              realm_access: {
                roles: ['TEACHER'],
              },
            }),
          tenantIdResolver: () => '01ARZ3NDEKTSV4RRFFQ69G5FAV',
        }),
        provideRouter([]),
      ],
    });

    const router = TestBed.inject(Router);
    const result = TestBed.runInInjectionContext(() =>
      routeAccessGuard(
        {
          data: {
            access: {
              appId: 'school',
              allowedRoles: ['ACCOUNTING'],
              requiresTenantContext: true,
              fallbackPath: 'overview',
            },
          },
          routeConfig: {
            path: 'finance',
          },
        } as never,
        {
          url: '/finance',
        } as never,
      ),
    ) as UrlTree;

    expect(router.serializeUrl(result)).toBe('/overview');
  });

  it('redirects app-level access failures to access-denied', () => {
    TestBed.configureTestingModule({
      providers: [
        provideAuthSession({
          appId: 'operator',
          accessTokenResolver: () => null,
          tenantIdResolver: () => null,
        }),
        provideRouter([]),
      ],
    });

    const router = TestBed.inject(Router);
    const result = TestBed.runInInjectionContext(() =>
      routeAccessGuard(
        {
          data: {
            access: {
              appId: 'operator',
              allowedRoles: ['SUPER_ADMIN'],
              requiresTenantContext: false,
              fallbackPath: 'overview',
            },
          },
          routeConfig: {
            path: 'tenants',
          },
        } as never,
        {
          url: '/tenants',
        } as never,
      ),
    ) as UrlTree;

    expect(router.serializeUrl(result)).toBe('/access-denied?from=%2Ftenants');
  });

  it('redirects tenant-scoped routes to access denied when the tenant context is unresolved', () => {
    TestBed.configureTestingModule({
      providers: [
        {
          provide: AuthSessionFacade,
          useValue: {
            isResolved: () => true,
            initialize: jest.fn(),
            session: () =>
              createTestSessionSnapshot({
                appId: 'school',
                roles: ['TEACHER'],
                tenantId: null,
                activeTenant: {
                  scope: 'tenant',
                  tenantId: null,
                  source: 'none',
                },
              }),
          },
        },
        provideRouter([]),
      ],
    });

    const router = TestBed.inject(Router);
    const result = TestBed.runInInjectionContext(() =>
      routeAccessGuard(
        {
          data: {
            access: {
              appId: 'school',
              allowedRoles: ['TEACHER'],
              requiresTenantContext: true,
              fallbackPath: 'overview',
            },
          },
          routeConfig: {
            path: 'attendance',
          },
        } as never,
        {
          url: '/attendance',
        } as never,
      ),
    ) as UrlTree;

    expect(router.serializeUrl(result)).toBe('/access-denied?from=%2Fattendance');
  });

  it('initializes the session when the guard runs before auth resolution completes', () => {
    const initialize = jest.fn();

    TestBed.configureTestingModule({
      providers: [
        {
          provide: AuthSessionFacade,
          useValue: {
            isResolved: () => false,
            initialize,
            session: () =>
              createTestSessionSnapshot({
                appId: 'school',
                roles: ['TEACHER'],
              }),
          },
        },
        provideRouter([]),
      ],
    });

    const result = TestBed.runInInjectionContext(() =>
      routeAccessGuard(
        {
          data: {
            access: {
              appId: 'school',
              allowedRoles: ['TEACHER'],
              requiresTenantContext: true,
              fallbackPath: 'overview',
            },
          },
          routeConfig: {
            path: 'attendance',
          },
        } as never,
        {
          url: '/attendance',
        } as never,
      ),
    );

    expect(initialize).toHaveBeenCalled();
    expect(result).toBe(true);
  });
});
