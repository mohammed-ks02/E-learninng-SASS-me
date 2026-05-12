import { TestBed } from '@angular/core/testing';
import { provideAuthSession } from './auth-session.providers';
import { AuthSessionFacade } from './auth-session.facade';
import { createTestJwt } from '@frontend/shared-utils';

describe('AuthSessionFacade', () => {
  it('initializes a tenant-scoped school session from jwt claims', () => {
    TestBed.configureTestingModule({
      providers: [
        provideAuthSession({
          appId: 'school',
          accessTokenResolver: () =>
            createTestJwt({
              sub: 'school-admin',
              tenant_id: '01ARZ3NDEKTSV4RRFFQ69G5FAV',
              realm_access: {
                roles: ['SCHOOL_ADMIN'],
              },
            }),
          tenantIdResolver: () => null,
        }),
      ],
    });

    const sessionFacade = TestBed.inject(AuthSessionFacade);
    const session = sessionFacade.session();

    expect(session.status).toBe('ready');
    expect(session.isAuthenticated).toBe(true);
    expect(session.actorId).toBe('school-admin');
    expect(session.roles).toEqual(['SCHOOL_ADMIN']);
    expect(session.activeTenant.tenantId).toBe('01ARZ3NDEKTSV4RRFFQ69G5FAV');
    expect(session.activeTenant.source).toBe('session');
  });

  it('lets super admins manage an operator tenant selection from one source of truth', () => {
    TestBed.configureTestingModule({
      providers: [
        provideAuthSession({
          appId: 'operator',
          accessTokenResolver: () =>
            createTestJwt({
              sub: 'super-admin',
              realm_access: {
                roles: ['SUPER_ADMIN'],
              },
            }),
          tenantIdResolver: () => null,
        }),
      ],
    });

    const sessionFacade = TestBed.inject(AuthSessionFacade);

    sessionFacade.setActiveTenantId('01TENANTTARGET00000000000000');

    expect(sessionFacade.session().activeTenant.tenantId).toBe(
      '01TENANTTARGET00000000000000',
    );
    expect(sessionFacade.session().activeTenant.source).toBe('selection');

    sessionFacade.clearSession();

    expect(sessionFacade.session().isAuthenticated).toBe(false);
    expect(sessionFacade.session().activeTenant.tenantId).toBeNull();
  });
});
