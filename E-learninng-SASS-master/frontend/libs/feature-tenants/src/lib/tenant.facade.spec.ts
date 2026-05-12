import { TestBed } from '@angular/core/testing';
import { PLATFORM_ID, signal } from '@angular/core';
import { of } from 'rxjs';
import { AuthSessionFacade } from '@frontend/auth';
import { AuthSessionSnapshot } from '@frontend/shared-models';
import { TenantApiService } from './tenant.api.service';
import { TenantFacade } from './tenant.facade';
import { TenantRecord } from './tenant.models';

function createReadySession(
  roles: readonly AuthSessionSnapshot['roles'] = ['SUPER_ADMIN'],
): AuthSessionSnapshot {
  return {
    appId: 'operator',
    status: 'ready',
    isAuthenticated: true,
    actorId: 'super-admin-1',
    accessToken: 'token',
    roles,
    tenantId: null,
    activeTenant: {
      scope: 'global',
      tenantId: null,
      source: 'none',
    },
  };
}

describe('TenantFacade', () => {
  const session = signal<AuthSessionSnapshot>(createReadySession());
  const api = {
    createTenant: jest.fn(),
    getTenant: jest.fn(),
    updateTenantStatus: jest.fn(),
  };

  let currentTenant: TenantRecord = {
    id: 'tenant-1',
    name: 'Alpha School',
    slug: 'alpha-school',
    status: 'ACTIVE',
    plan: 'PRO',
    contactEmail: 'admin@alpha.com',
    createdAt: '2026-03-29T09:00:00Z',
    updatedAt: '2026-03-29T09:00:00Z',
  };

  beforeEach(() => {
    session.set(createReadySession());
    currentTenant = {
      id: 'tenant-1',
      name: 'Alpha School',
      slug: 'alpha-school',
      status: 'ACTIVE',
      plan: 'PRO',
      contactEmail: 'admin@alpha.com',
      createdAt: '2026-03-29T09:00:00Z',
      updatedAt: '2026-03-29T09:00:00Z',
    };

    api.createTenant.mockReset();
    api.getTenant.mockReset();
    api.updateTenantStatus.mockReset();

    api.createTenant.mockImplementation((payload) => {
      currentTenant = {
        ...currentTenant,
        id: 'tenant-2',
        name: payload.name,
        slug: payload.slug,
        plan: payload.plan,
        contactEmail: payload.contactEmail,
        updatedAt: '2026-03-29T10:00:00Z',
      };

      return of(currentTenant);
    });
    api.getTenant.mockImplementation(() => of(currentTenant));
    api.updateTenantStatus.mockImplementation(
      (_tenantId: string, payload: { status: TenantRecord['status'] }) => {
        currentTenant = {
          ...currentTenant,
          status: payload.status,
          updatedAt: '2026-03-29T11:00:00Z',
        };

        return of(currentTenant);
      },
    );

    TestBed.configureTestingModule({
      providers: [
        TenantFacade,
        {
          provide: PLATFORM_ID,
          useValue: 'browser',
        },
        {
          provide: TenantApiService,
          useValue: api,
        },
        {
          provide: AuthSessionFacade,
          useValue: {
            session,
          },
        },
      ],
    });
  });

  it('loads tenant detail when a tenant id is selected', () => {
    const facade = TestBed.inject(TenantFacade);

    facade.setTenantId('tenant-1');
    TestBed.flushEffects();

    expect(api.getTenant).toHaveBeenCalledWith('tenant-1');
    expect(facade.vm().selectedTenant?.id).toBe('tenant-1');
    expect(facade.vm().recentTenants[0]?.id).toBe('tenant-1');
  });

  it('supports tenant creation followed by lifecycle status update', async () => {
    const facade = TestBed.inject(TenantFacade);
    TestBed.flushEffects();

    const createdTenant = await facade.createTenant({
      name: 'Beta School',
      slug: 'beta-school',
      plan: 'STANDARD',
      contactEmail: 'ops@beta.com',
    });

    facade.setTenantId('tenant-2');
    TestBed.flushEffects();

    const updatedTenant = await facade.updateTenantStatus({
      status: 'SUSPENDED',
    });
    TestBed.flushEffects();

    expect(createdTenant?.id).toBe('tenant-2');
    expect(api.updateTenantStatus).toHaveBeenCalledWith('tenant-2', {
      status: 'SUSPENDED',
    });
    expect(updatedTenant?.status).toBe('SUSPENDED');
    expect(facade.vm().selectedTenant?.status).toBe('SUSPENDED');
    expect(facade.vm().actionNotice).toContain('Tenant lifecycle updated');
  });

  it('blocks tenant management when the operator session is not SUPER_ADMIN', async () => {
    session.set(createReadySession(['SCHOOL_ADMIN']));
    const facade = TestBed.inject(TenantFacade);
    TestBed.flushEffects();

    const createdTenant = await facade.createTenant({
      name: 'Gamma School',
      slug: 'gamma-school',
      plan: null,
      contactEmail: null,
    });

    expect(createdTenant).toBeNull();
    expect(api.createTenant).not.toHaveBeenCalled();
    expect(facade.vm().canManageTenants).toBe(false);
    expect(facade.vm().createState.status).toBe('error');
  });
});
