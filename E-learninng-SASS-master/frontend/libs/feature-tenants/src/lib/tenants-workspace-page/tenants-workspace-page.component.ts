import { Component, computed, effect, inject } from '@angular/core';
import { toSignal } from '@angular/core/rxjs-interop';
import { ActivatedRoute, ParamMap, Router } from '@angular/router';
import {
  SegmentedTabItem,
  SegmentedTabsComponent,
  StatCardComponent,
  StatusBadgeComponent,
} from '@frontend/ui';
import { map } from 'rxjs';
import { TenantFacade } from '../tenant.facade';
import { CreateTenantPayload, TenantWorkspaceView, UpdateTenantStatusPayload } from '../tenant.models';
import { TENANT_WORKSPACE_OPTIONS } from '../tenant.tokens';
import {
  buildTenantAuditQueryParams,
  compactId,
  DEFAULT_TENANT_WORKSPACE_VIEW,
  humanizeTenantStatus,
  normalizeTenantId,
  normalizeTenantView,
} from '../tenant.utils';
import { TenantCreateFormComponent } from '../tenant-create-form/tenant-create-form.component';
import { TenantDetailPageComponent } from '../tenant-detail-page/tenant-detail-page.component';

interface TenantRouteState {
  requestedView: TenantWorkspaceView | null;
  tenantId: string | null;
}

@Component({
  selector: 'lib-tenants-workspace-page',
  imports: [
    SegmentedTabsComponent,
    StatCardComponent,
    StatusBadgeComponent,
    TenantCreateFormComponent,
    TenantDetailPageComponent,
  ],
  providers: [TenantFacade],
  templateUrl: './tenants-workspace-page.component.html',
  styleUrl: './tenants-workspace-page.component.css',
})
export class TenantsWorkspacePageComponent {
  private readonly route = inject(ActivatedRoute);
  private readonly router = inject(Router);
  private readonly facade = inject(TenantFacade);
  private readonly options = inject(TENANT_WORKSPACE_OPTIONS);
  private readonly routeState = toSignal(
    this.route.queryParamMap.pipe(map((queryParamMap) => readRouteState(queryParamMap))),
    {
      initialValue: readRouteState(this.route.snapshot.queryParamMap),
    },
  );

  readonly vm = this.facade.vm;
  readonly defaultView = computed<TenantWorkspaceView>(
    () => DEFAULT_TENANT_WORKSPACE_VIEW[this.options.entryPoint],
  );
  readonly activeView = computed<TenantWorkspaceView>(
    () => this.routeState().requestedView ?? this.defaultView(),
  );
  readonly tabs = computed<readonly SegmentedTabItem[]>(() => {
    const vm = this.vm();
    const selectedTenant = vm.selectedTenant;

    return [
      {
        id: 'create',
        label: 'Create',
        badge: vm.createState.status === 'submitting' ? 'Working' : 'Ready',
        description: 'Tenant provisioning through the canonical create endpoint.',
        disabled: !vm.canManageTenants,
      },
      {
        id: 'detail',
        label: 'Detail',
        badge: selectedTenant ? compactId(selectedTenant.id) : 'Awaiting',
        description: 'Direct record lookup, status changes, and audit pivots.',
        disabled: !vm.canManageTenants,
      },
    ];
  });
  readonly pageEyebrow = computed(() =>
    this.options.entryPoint === 'lifecycle'
      ? 'operator-web / lifecycle'
      : 'operator-web / tenants',
  );
  readonly pageTitle = computed(() =>
    this.options.entryPoint === 'lifecycle'
      ? 'Tenant lifecycle command'
      : 'Tenant provisioning',
  );
  readonly pageBadge = computed(() =>
    this.options.entryPoint === 'lifecycle' ? 'Lifecycle' : 'Provisioning',
  );
  readonly viewSummary = computed(() => {
    if (this.activeView() === 'create') {
      return 'Create one tenant through the backend tenant-service, then move directly into operator detail without mixing the operator route with school-facing modules.';
    }

    return 'Open a tenant by id, review canonical tenant metadata, update ACTIVE or SUSPENDED or ARCHIVED state, and jump into the cross-tenant audit workspace when needed.';
  });
  readonly metrics = computed(() => {
    const vm = this.vm();
    const selectedTenant = vm.selectedTenant;

    return [
      {
        label: 'Recent',
        value: `${vm.recentTenants.length}`,
        note: 'Tenants touched during the current operator session.',
      },
      {
        label: 'Selected',
        value: selectedTenant ? compactId(selectedTenant.id) : 'Awaiting',
        note: selectedTenant
          ? 'Direct detail lookup stays explicit because no list endpoint exists.'
          : 'Load one tenant id or create a new tenant to open detail.',
      },
      {
        label: 'Status',
        value: selectedTenant
          ? humanizeTenantStatus(selectedTenant.status)
          : 'Pending',
        note: 'Lifecycle state stays aligned to the tenant-service status contract.',
      },
    ] as const;
  });

  constructor() {
    effect(() => {
      this.facade.setTenantId(this.routeState().tenantId);
    });
  }

  protected refresh(): void {
    if (this.routeState().tenantId) {
      this.facade.refreshSelectedTenant();
    }
  }

  protected async changeView(view: string): Promise<void> {
    const nextView = normalizeTenantView(view) ?? this.defaultView();

    await this.navigate(nextView, this.routeState().tenantId);
  }

  protected async createTenant(payload: CreateTenantPayload): Promise<void> {
    const tenant = await this.facade.createTenant(payload);

    if (!tenant) {
      return;
    }

    await this.navigate('detail', tenant.id);
  }

  protected async openTenant(tenantId: string): Promise<void> {
    await this.navigate('detail', tenantId);
  }

  protected async openAudit(tenantId: string): Promise<void> {
    await this.router.navigate(['/audit'], {
      queryParams: buildTenantAuditQueryParams(tenantId),
    });
  }

  protected async updateTenantStatus(
    payload: UpdateTenantStatusPayload,
  ): Promise<void> {
    await this.facade.updateTenantStatus(payload);
  }

  private navigate(
    view: TenantWorkspaceView,
    tenantId: string | null,
  ): Promise<boolean> {
    return this.router.navigate([], {
      relativeTo: this.route,
      queryParams: {
        view: view === this.defaultView() ? null : view,
        tenantId,
      },
    });
  }
}

function readRouteState(queryParamMap: ParamMap): TenantRouteState {
  return {
    requestedView: normalizeTenantView(queryParamMap.get('view')),
    tenantId: normalizeTenantId(queryParamMap.get('tenantId')),
  };
}
