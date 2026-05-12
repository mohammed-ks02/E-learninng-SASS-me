import { TestBed } from '@angular/core/testing';
import { signal } from '@angular/core';
import { By } from '@angular/platform-browser';
import {
  ActivatedRoute,
  Router,
  convertToParamMap,
} from '@angular/router';
import { BehaviorSubject } from 'rxjs';
import { TenantFacade } from '../tenant.facade';
import { TenantWorkspaceVm } from '../tenant.models';
import { provideTenantWorkspace } from '../tenant.tokens';
import { TenantCreateFormComponent } from '../tenant-create-form/tenant-create-form.component';
import { TenantStatusUpdateFormComponent } from '../tenant-status-update-form/tenant-status-update-form.component';
import { TenantsWorkspacePageComponent } from './tenants-workspace-page.component';

interface TenantCreateFormHarness {
  form: {
    setValue(value: {
      name: string;
      slug: string;
      plan: string;
      contactEmail: string;
    }): void;
  };
  submit(): void;
}

interface TenantStatusFormHarness {
  form: {
    controls: {
      status: {
        setValue(value: 'ACTIVE' | 'SUSPENDED' | 'ARCHIVED'): void;
      };
    };
  };
  submit(): void;
}

describe('TenantsWorkspacePageComponent', () => {
  const queryParamMap$ = new BehaviorSubject(convertToParamMap({}));
  let currentParamMap = convertToParamMap({});

  const router = {
    navigate: jest.fn().mockResolvedValue(true),
  };

  const facade = {
    vm: signal<TenantWorkspaceVm>({
      roleLabel: 'SUPER_ADMIN',
      actorLabel: 'super-a...in-1',
      lastUpdatedLabel: 'Updated Mar 29, 11:00 AM',
      selectedTenantId: null,
      selectedTenant: null,
      recentTenants: [],
      detailState: {
        status: 'idle' as const,
        data: null,
        message: 'Detail is waiting for a tenant id.',
      },
      createState: {
        status: 'idle' as const,
        message: '',
      },
      statusState: {
        status: 'idle' as const,
        message: '',
      },
      actionNotice: '',
      canManageTenants: true,
    }),
    setTenantId: jest.fn(),
    refreshSelectedTenant: jest.fn(),
    createTenant: jest.fn(),
    updateTenantStatus: jest.fn(),
  };

  beforeEach(async () => {
    currentParamMap = convertToParamMap({});
    queryParamMap$.next(currentParamMap);

    router.navigate.mockClear();
    facade.setTenantId.mockReset();
    facade.refreshSelectedTenant.mockReset();
    facade.createTenant.mockReset();
    facade.updateTenantStatus.mockReset();
    facade.createTenant.mockResolvedValue({
      id: 'tenant-1',
      name: 'Alpha School',
      slug: 'alpha-school',
      status: 'ACTIVE',
      plan: 'PRO',
      contactEmail: 'admin@alpha.com',
      createdAt: '2026-03-29T09:00:00Z',
      updatedAt: '2026-03-29T09:00:00Z',
    });
    facade.updateTenantStatus.mockResolvedValue({
      id: 'tenant-1',
      name: 'Alpha School',
      slug: 'alpha-school',
      status: 'SUSPENDED',
      plan: 'PRO',
      contactEmail: 'admin@alpha.com',
      createdAt: '2026-03-29T09:00:00Z',
      updatedAt: '2026-03-29T10:00:00Z',
    });

    await TestBed.configureTestingModule({
      imports: [TenantsWorkspacePageComponent],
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
        ...provideTenantWorkspace({
          entryPoint: 'provisioning',
        }),
      ],
    })
      .overrideComponent(TenantsWorkspacePageComponent, {
        set: {
          providers: [
            {
              provide: TenantFacade,
              useValue: facade,
            },
          ],
        },
      })
      .compileComponents();
  });

  it('supports create -> detail -> status change and audit navigation', async () => {
    const fixture = TestBed.createComponent(TenantsWorkspacePageComponent);
    fixture.detectChanges();
    await fixture.whenStable();
    fixture.detectChanges();

    const createForm =
      fixture.debugElement.query(By.directive(TenantCreateFormComponent))
        .componentInstance as TenantCreateFormComponent & TenantCreateFormHarness;

    createForm.form.setValue({
      name: 'Alpha School',
      slug: 'alpha-school',
      plan: 'PRO',
      contactEmail: 'admin@alpha.com',
    });
    createForm.submit();
    await fixture.whenStable();

    expect(facade.createTenant).toHaveBeenCalledWith({
      name: 'Alpha School',
      slug: 'alpha-school',
      plan: 'PRO',
      contactEmail: 'admin@alpha.com',
    });
    expect(router.navigate).toHaveBeenCalledWith([], {
      relativeTo: expect.any(Object),
      queryParams: {
        view: 'detail',
        tenantId: 'tenant-1',
      },
    });

    currentParamMap = convertToParamMap({
      view: 'detail',
      tenantId: 'tenant-1',
    });
    queryParamMap$.next(currentParamMap);
    facade.vm.set({
      ...facade.vm(),
      selectedTenantId: 'tenant-1',
      selectedTenant: {
        id: 'tenant-1',
        name: 'Alpha School',
        slug: 'alpha-school',
        status: 'ACTIVE',
        plan: 'PRO',
        contactEmail: 'admin@alpha.com',
        createdAt: '2026-03-29T09:00:00Z',
        updatedAt: '2026-03-29T09:00:00Z',
      },
      recentTenants: [
        {
          id: 'tenant-1',
          name: 'Alpha School',
          slug: 'alpha-school',
          status: 'ACTIVE',
          touchedAt: '2026-03-29T09:00:00Z',
          source: 'created',
        },
      ],
      detailState: {
        status: 'ready',
        data: {
          id: 'tenant-1',
          name: 'Alpha School',
          slug: 'alpha-school',
          status: 'ACTIVE',
          plan: 'PRO',
          contactEmail: 'admin@alpha.com',
          createdAt: '2026-03-29T09:00:00Z',
          updatedAt: '2026-03-29T09:00:00Z',
        },
        message: '',
      },
    });
    fixture.detectChanges();
    await fixture.whenStable();
    fixture.detectChanges();

    expect((fixture.nativeElement as HTMLElement).textContent).toContain(
      'Tenant detail',
    );

    clickButton(fixture.nativeElement as HTMLElement, 'Update status');
    fixture.detectChanges();

    const statusForm =
      fixture.debugElement.query(By.directive(TenantStatusUpdateFormComponent))
        .componentInstance as TenantStatusUpdateFormComponent & TenantStatusFormHarness;

    statusForm.form.controls.status.setValue('SUSPENDED');
    statusForm.submit();
    await fixture.whenStable();

    expect(facade.updateTenantStatus).toHaveBeenCalledWith({
      status: 'SUSPENDED',
    });

    clickButton(fixture.nativeElement as HTMLElement, 'Open audit search');

    expect(router.navigate).toHaveBeenLastCalledWith(['/audit'], {
      queryParams: {
        tenantId: 'tenant-1',
        entityType: 'Tenant',
        entityId: 'tenant-1',
      },
    });
  });
});

function clickButton(root: HTMLElement, label: string): void {
  const button = Array.from(root.querySelectorAll('button')).find(
    (candidate) => candidate.textContent?.trim() === label,
  ) as HTMLButtonElement | undefined;

  expect(button).toBeDefined();
  button?.click();
}
