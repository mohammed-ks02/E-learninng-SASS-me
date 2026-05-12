import { TestBed } from '@angular/core/testing';
import { PLATFORM_ID, signal } from '@angular/core';
import { of } from 'rxjs';
import { AuthSessionFacade, TenantContextService } from '@frontend/auth';
import { AuthSessionSnapshot } from '@frontend/shared-models';
import { AuditApiService } from './audit.api.service';
import { AuditFacade } from './audit.facade';
import { provideAuditWorkspace } from './audit.tokens';

function createReadySession(
  appId: AuthSessionSnapshot['appId'],
  roles: AuthSessionSnapshot['roles'],
): AuthSessionSnapshot {
  return {
    appId,
    status: 'ready',
    isAuthenticated: true,
    actorId: 'actor-1',
    accessToken: 'token',
    roles,
    tenantId: 'tenant-session',
    activeTenant: {
      scope: appId === 'school' ? 'tenant' : 'global',
      tenantId: appId === 'school' ? 'tenant-session' : null,
      source: appId === 'school' ? 'session' : 'none',
    },
  };
}

function createPageResult<T>(content: readonly T[]) {
  return {
    content,
    page: 0,
    size: 20,
    totalElements: content.length,
    totalPages: content.length ? 1 : 0,
    hasPrevious: false,
    hasNext: false,
    isEmpty: content.length === 0,
  };
}

describe('AuditFacade', () => {
  const session = signal<AuthSessionSnapshot>(
    createReadySession('school', ['SCHOOL_ADMIN']),
  );
  const tenantId = signal<string | null>('tenant-session');
  const api = {
    search: jest.fn(),
    timeline: jest.fn(),
  };

  beforeEach(() => {
    session.set(createReadySession('school', ['SCHOOL_ADMIN']));
    tenantId.set('tenant-session');

    api.search.mockReset();
    api.timeline.mockReset();
    api.search.mockReturnValue(
      of(
        createPageResult([
          {
            id: 'audit-1',
            tenantId: 'tenant-session',
            actorId: 'actor-1',
            actorRole: 'SCHOOL_ADMIN',
            action: 'PROFILE_UPDATED',
            entityType: 'Profile',
            entityId: 'entity-1',
            beforeState: { status: 'DRAFT' },
            afterState: { status: 'ACTIVE' },
            correlationId: 'corr-1',
            ipAddress: '127.0.0.1',
            occurredAt: '2026-03-29T10:00:00Z',
            serviceName: 'people-service',
          },
        ]),
      ),
    );
    api.timeline.mockReturnValue(
      of(
        createPageResult([
          {
            id: 'audit-1',
            tenantId: 'tenant-session',
            actorId: 'actor-1',
            actorRole: 'SCHOOL_ADMIN',
            action: 'PROFILE_UPDATED',
            entityType: 'Profile',
            entityId: 'entity-1',
            beforeState: { status: 'DRAFT' },
            afterState: { status: 'ACTIVE' },
            correlationId: 'corr-1',
            ipAddress: '127.0.0.1',
            occurredAt: '2026-03-29T10:00:00Z',
            serviceName: 'people-service',
          },
        ]),
      ),
    );
  });

  it('defaults school audit search to the active tenant context and loads the correlation timeline', () => {
    TestBed.configureTestingModule({
      providers: [
        AuditFacade,
        {
          provide: PLATFORM_ID,
          useValue: 'browser',
        },
        {
          provide: AuditApiService,
          useValue: api,
        },
        {
          provide: AuthSessionFacade,
          useValue: {
            session,
          },
        },
        {
          provide: TenantContextService,
          useValue: {
            tenantId,
          },
        },
        ...provideAuditWorkspace({
          appId: 'school',
        }),
      ],
    });

    const facade = TestBed.inject(AuditFacade);
    TestBed.flushEffects();

    facade.setTimelineQuery({
      correlationId: 'corr-1',
      page: 0,
      size: 20,
    });
    TestBed.flushEffects();

    expect(api.search).toHaveBeenCalledWith(
      expect.objectContaining({
        tenantId: 'tenant-session',
      }),
    );
    expect(api.timeline).toHaveBeenCalledWith('corr-1', 0, 20);
    expect(facade.vm().tenantScopedByDefault).toBe(true);
    expect(facade.vm().currentTenantFilter).toBe('tenant-session');
  });

  it('keeps the operator tenant filter explicit instead of forcing the session tenant', () => {
    session.set(createReadySession('operator', ['SUPER_ADMIN']));
    tenantId.set(null);

    TestBed.configureTestingModule({
      providers: [
        AuditFacade,
        {
          provide: PLATFORM_ID,
          useValue: 'browser',
        },
        {
          provide: AuditApiService,
          useValue: api,
        },
        {
          provide: AuthSessionFacade,
          useValue: {
            session,
          },
        },
        {
          provide: TenantContextService,
          useValue: {
            tenantId,
          },
        },
        ...provideAuditWorkspace({
          appId: 'operator',
        }),
      ],
    });

    const facade = TestBed.inject(AuditFacade);
    facade.setSearchQuery({
      tenantId: 'tenant-explicit',
      actorId: null,
      action: null,
      entityType: null,
      entityId: null,
      correlationId: null,
      from: null,
      to: null,
      page: 0,
      size: 20,
    });
    TestBed.flushEffects();

    expect(api.search).toHaveBeenLastCalledWith(
      expect.objectContaining({
        tenantId: 'tenant-explicit',
      }),
    );
    expect(facade.vm().canFilterTenant).toBe(true);
    expect(facade.vm().tenantScopedByDefault).toBe(false);
  });
});
