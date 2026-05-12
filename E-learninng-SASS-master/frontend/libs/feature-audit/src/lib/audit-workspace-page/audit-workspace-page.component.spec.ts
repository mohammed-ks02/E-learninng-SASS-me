import { TestBed } from '@angular/core/testing';
import { signal } from '@angular/core';
import {
  ActivatedRoute,
  Router,
  convertToParamMap,
} from '@angular/router';
import { BehaviorSubject } from 'rxjs';
import { AuditFacade } from '../audit.facade';
import { AuditVm } from '../audit.models';
import { AuditWorkspacePageComponent } from './audit-workspace-page.component';
import { provideAuditWorkspace } from '../audit.tokens';

describe('AuditWorkspacePageComponent', () => {
  const queryParamMap$ = new BehaviorSubject(convertToParamMap({}));
  let currentParamMap = convertToParamMap({});

  const router = {
    navigate: jest.fn().mockResolvedValue(true),
  };

  const facade = {
    vm: signal<AuditVm>({
      appId: 'school' as const,
      tenantLabel: 'Tenant 01ARZ3',
      roleLabel: 'SCHOOL_ADMIN',
      actorLabel: 'actor-1',
      lastUpdatedLabel: 'Updated Mar 29, 11:00 AM',
      searchQuery: {
        tenantId: null,
        actorId: null,
        action: null,
        entityType: null,
        entityId: null,
        correlationId: null,
        from: null,
        to: null,
        page: 0,
        size: 20,
      },
      timelineQuery: {
        correlationId: null,
        page: 0,
        size: 20,
      },
      currentTenantFilter: 'tenant-session',
      currentTimelineCorrelationId: null,
      selectedAuditId: null,
      selectedAudit: {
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
      searchState: {
        status: 'ready' as const,
        page: {
          content: [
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
          ],
          page: 0,
          size: 20,
          totalElements: 1,
          totalPages: 1,
          hasPrevious: false,
          hasNext: false,
          isEmpty: false,
        },
        message: '',
      },
      timelineState: {
        status: 'ready' as const,
        page: {
          content: [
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
          ],
          page: 0,
          size: 20,
          totalElements: 1,
          totalPages: 1,
          hasPrevious: false,
          hasNext: false,
          isEmpty: false,
        },
        message: '',
      },
      canFilterTenant: false,
      tenantScopedByDefault: true,
      canReadAudit: true,
    }),
    setSearchQuery: jest.fn(),
    setTimelineQuery: jest.fn(),
    setSelectedAuditId: jest.fn(),
    refreshSearch: jest.fn(),
    refreshTimeline: jest.fn(),
    selectAudit: jest.fn(),
  };

  beforeEach(async () => {
    currentParamMap = convertToParamMap({});
    queryParamMap$.next(currentParamMap);

    router.navigate.mockClear();
    facade.setSearchQuery.mockReset();
    facade.setTimelineQuery.mockReset();
    facade.setSelectedAuditId.mockReset();
    facade.refreshSearch.mockReset();
    facade.refreshTimeline.mockReset();
    facade.selectAudit.mockReset();

    await TestBed.configureTestingModule({
      imports: [AuditWorkspacePageComponent],
      providers: [
        {
          provide: Router,
          useValue: router,
        },
        {
          provide: ActivatedRoute,
          useValue: {
            queryParamMap: queryParamMap$.asObservable(),
            snapshot: {
              get queryParamMap() {
                return currentParamMap;
              },
            },
          },
        },
        ...provideAuditWorkspace({
          appId: 'school',
        }),
      ],
    })
      .overrideComponent(AuditWorkspacePageComponent, {
        set: {
          providers: [
            {
              provide: AuditFacade,
              useValue: facade,
            },
          ],
        },
      })
      .compileComponents();
  });

  it('moves from audit search to detail and then to the correlation timeline', async () => {
    const fixture = TestBed.createComponent(AuditWorkspacePageComponent);
    fixture.detectChanges();
    await fixture.whenStable();
    fixture.detectChanges();

    expect((fixture.nativeElement as HTMLElement).textContent).toContain(
      'Audit search',
    );

    clickButton(fixture.nativeElement as HTMLElement, 'Open details');

    expect(router.navigate).toHaveBeenCalledWith([], {
      relativeTo: expect.any(Object),
      queryParams: {
        view: null,
        tenantId: null,
        actorId: null,
        action: null,
        entityType: null,
        entityId: null,
        correlationId: null,
        from: null,
        to: null,
        page: null,
        timelineCorrelationId: null,
        timelinePage: null,
        auditId: 'audit-1',
      },
    });

    currentParamMap = convertToParamMap({
      auditId: 'audit-1',
    });
    queryParamMap$.next(currentParamMap);
    facade.vm.update((currentVm) => ({
      ...currentVm,
      selectedAuditId: 'audit-1',
    }));
    fixture.detectChanges();
    await fixture.whenStable();
    fixture.detectChanges();

    expect((fixture.nativeElement as HTMLElement).textContent).toContain(
      'Audit detail',
    );

    clickButton(fixture.nativeElement as HTMLElement, 'Open correlation timeline');

    expect(router.navigate).toHaveBeenLastCalledWith([], {
      relativeTo: expect.any(Object),
      queryParams: {
        view: 'timeline',
        tenantId: null,
        actorId: null,
        action: null,
        entityType: null,
        entityId: null,
        correlationId: null,
        from: null,
        to: null,
        page: null,
        timelineCorrelationId: 'corr-1',
        timelinePage: null,
        auditId: 'audit-1',
      },
    });

    currentParamMap = convertToParamMap({
      view: 'timeline',
      timelineCorrelationId: 'corr-1',
      auditId: 'audit-1',
    });
    queryParamMap$.next(currentParamMap);
    facade.vm.update((currentVm) => ({
      ...currentVm,
      currentTimelineCorrelationId: 'corr-1',
      timelineQuery: {
        correlationId: 'corr-1',
        page: 0,
        size: 20,
      },
      selectedAuditId: 'audit-1',
    }));
    fixture.detectChanges();
    await fixture.whenStable();
    fixture.detectChanges();

    expect((fixture.nativeElement as HTMLElement).textContent).toContain(
      'Correlation timeline',
    );
  });
});

function clickButton(root: HTMLElement, label: string): void {
  const button = Array.from(root.querySelectorAll('button')).find(
    (candidate) => candidate.textContent?.trim() === label,
  ) as HTMLButtonElement | undefined;

  expect(button).toBeDefined();
  button?.click();
}
