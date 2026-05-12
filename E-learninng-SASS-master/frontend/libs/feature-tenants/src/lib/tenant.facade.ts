import { isPlatformBrowser } from '@angular/common';
import {
  PLATFORM_ID,
  computed,
  effect,
  inject,
  Injectable,
  signal,
  untracked,
} from '@angular/core';
import { ApiRequestError, mapUnknownError } from '@frontend/api-client';
import { AuthSessionFacade } from '@frontend/auth';
import { firstValueFrom } from 'rxjs';
import { TenantApiService } from './tenant.api.service';
import {
  CreateTenantPayload,
  TenantActionState,
  TenantRecentRecord,
  TenantRecord,
  TenantResourceState,
  TenantStatus,
  TenantWorkspaceVm,
  UpdateTenantStatusPayload,
} from './tenant.models';
import {
  compactId,
  humanizeTenantStatus,
  mergeRecentTenants,
  normalizeTenantId,
} from './tenant.utils';

const DATETIME_FORMATTER = new Intl.DateTimeFormat('en-US', {
  month: 'short',
  day: 'numeric',
  hour: '2-digit',
  minute: '2-digit',
});

@Injectable()
export class TenantFacade {
  private readonly api = inject(TenantApiService);
  private readonly authSession = inject(AuthSessionFacade);
  private readonly platformId = inject(PLATFORM_ID);
  private readonly browser = isPlatformBrowser(this.platformId);

  private readonly selectedTenantId = signal<string | null>(null);
  private readonly detailReload = signal(0);
  private readonly lastUpdatedAt = signal<Date | null>(null);
  private readonly recentTenants = signal<readonly TenantRecentRecord[]>([]);
  private readonly actionNotice = signal('');

  private readonly detailState = signal<TenantResourceState<TenantRecord>>(
    createIdleResourceState(
      'Load one tenant by id or start from a newly created tenant record.',
    ),
  );
  private readonly createState = signal<TenantActionState>(createIdleActionState());
  private readonly statusState = signal<TenantActionState>(createIdleActionState());

  readonly vm = computed<TenantWorkspaceVm>(() => {
    const session = this.authSession.session();
    const hasSuperAdminRole = session.roles.includes('SUPER_ADMIN');

    return {
      roleLabel:
        session.roles.length > 0 ? session.roles.join(', ') : 'No active role',
      actorLabel: session.actorId ? compactId(session.actorId) : 'Actor pending',
      lastUpdatedLabel: this.lastUpdatedAt()
        ? `Updated ${DATETIME_FORMATTER.format(this.lastUpdatedAt() as Date)}`
        : this.browser
          ? 'Waiting for first tenant sync'
          : 'Loads after browser hydration',
      selectedTenantId: this.selectedTenantId(),
      selectedTenant: this.detailState().data,
      recentTenants: this.recentTenants(),
      detailState: this.detailState(),
      createState: this.createState(),
      statusState: this.statusState(),
      actionNotice: this.actionNotice(),
      canManageTenants: hasSuperAdminRole,
    };
  });

  constructor() {
    this.initializeDetailEffect();
  }

  setTenantId(tenantId: string | null): void {
    const normalizedTenantId = normalizeTenantId(tenantId);

    if (normalizedTenantId === this.selectedTenantId()) {
      return;
    }

    this.selectedTenantId.set(normalizedTenantId);
    this.actionNotice.set('');
    this.resetActionState('status');
  }

  refreshSelectedTenant(): void {
    this.detailReload.update((value) => value + 1);
  }

  resetActionState(action: 'create' | 'status'): void {
    switch (action) {
      case 'create':
        this.createState.set(createIdleActionState());
        return;
      case 'status':
        this.statusState.set(createIdleActionState());
        return;
    }
  }

  async createTenant(payload: CreateTenantPayload): Promise<TenantRecord | null> {
    if (!this.vm().canManageTenants) {
      this.createState.set(
        createErrorActionState(
          'Only SUPER_ADMIN can create tenants from operator-web.',
        ),
      );
      return null;
    }

    this.actionNotice.set('');
    this.createState.set(createSubmittingActionState());

    try {
      const tenant = await firstValueFrom(this.api.createTenant(payload));

      this.createState.set(createIdleActionState());
      this.lastUpdatedAt.set(new Date());
      this.actionNotice.set(
        'Tenant created. Open the detail view to inspect lifecycle state and jump into audit search.',
      );
      this.rememberTenant(tenant, 'created');
      return tenant;
    } catch (error) {
      this.createState.set(
        createErrorActionState(formatTenantError(error, 'Tenant creation failed.')),
      );
      return null;
    }
  }

  async updateTenantStatus(
    payload: UpdateTenantStatusPayload,
  ): Promise<TenantRecord | null> {
    const selectedTenant = this.vm().selectedTenant;

    if (!selectedTenant) {
      this.statusState.set(
        createErrorActionState('Load one tenant before updating lifecycle status.'),
      );
      return null;
    }

    if (!this.vm().canManageTenants) {
      this.statusState.set(
        createErrorActionState(
          'Only SUPER_ADMIN can update tenant lifecycle state.',
        ),
      );
      return null;
    }

    if (selectedTenant.status === payload.status) {
      this.statusState.set(createIdleActionState());
      this.actionNotice.set(
        `Tenant already uses the ${humanizeTenantStatus(payload.status).toLowerCase()} status.`,
      );
      return selectedTenant;
    }

    this.actionNotice.set('');
    this.statusState.set(createSubmittingActionState());

    try {
      const tenant = await firstValueFrom(
        this.api.updateTenantStatus(selectedTenant.id, payload),
      );

      this.statusState.set(createIdleActionState());
      this.detailState.set(createReadyResourceState(tenant));
      this.lastUpdatedAt.set(new Date());
      this.actionNotice.set(
        `Tenant lifecycle updated to ${humanizeTenantStatus(tenant.status)}.`,
      );
      this.rememberTenant(tenant, 'updated');
      return tenant;
    } catch (error) {
      this.statusState.set(
        createErrorActionState(
          formatTenantError(error, 'Tenant status update failed.'),
        ),
      );
      return null;
    }
  }

  private initializeDetailEffect(): void {
    effect((onCleanup) => {
      const tenantId = this.selectedTenantId();
      this.detailReload();
      const session = this.authSession.session();

      if (!this.browser) {
        this.detailState.set(
          createIdleResourceState('Tenant detail loads after browser hydration.'),
        );
        return;
      }

      if (session.status !== 'ready' || !session.isAuthenticated) {
        this.detailState.set(
          createIdleResourceState(
            'Tenant detail requires an authenticated operator session.',
          ),
        );
        return;
      }

      if (!session.roles.includes('SUPER_ADMIN')) {
        this.detailState.set(
          createIdleResourceState(
            'Tenant provisioning and lifecycle actions remain SUPER_ADMIN-only.',
          ),
        );
        return;
      }

      if (!tenantId) {
        this.detailState.set(
          createIdleResourceState(
            'Provide a tenant id or open a recently touched tenant to inspect detail.',
          ),
        );
        return;
      }

      const currentData = untracked(() => this.detailState().data);
      this.detailState.set(
        createLoadingResourceState(currentData, 'Tenant detail is loading.'),
      );

      const subscription = this.api.getTenant(tenantId).subscribe({
        next: (tenant) => {
          this.lastUpdatedAt.set(new Date());
          this.detailState.set(createReadyResourceState(tenant));
          this.rememberTenant(tenant, 'opened');
        },
        error: (error) => {
          this.detailState.set(
            createErrorResourceState(
              currentData,
              'Tenant detail could not be loaded from the tenant service.',
              error,
            ),
          );
        },
      });

      onCleanup(() => subscription.unsubscribe());
    });
  }

  private rememberTenant(tenant: TenantRecord, source: TenantRecentRecord['source']) {
    this.recentTenants.update((current) =>
      mergeRecentTenants(current, {
        id: tenant.id,
        name: tenant.name,
        slug: tenant.slug,
        status: normalizeStatus(tenant.status),
        touchedAt: new Date().toISOString(),
        source,
      }),
    );
  }
}

function normalizeStatus(status: TenantStatus | string): TenantStatus {
  switch (status) {
    case 'SUSPENDED':
    case 'ARCHIVED':
      return status;
    case 'ACTIVE':
    default:
      return 'ACTIVE';
  }
}

function createIdleResourceState<T>(message = ''): TenantResourceState<T> {
  return {
    status: 'idle',
    data: null,
    message,
  };
}

function createLoadingResourceState<T>(
  data: T | null,
  message: string,
): TenantResourceState<T> {
  return {
    status: 'loading',
    data,
    message,
  };
}

function createReadyResourceState<T>(data: T): TenantResourceState<T> {
  return {
    status: 'ready',
    data,
    message: '',
  };
}

function createErrorResourceState<T>(
  data: T | null,
  fallbackMessage: string,
  error: unknown,
): TenantResourceState<T> {
  return {
    status: 'error',
    data,
    message: formatTenantError(error, fallbackMessage),
  };
}

function createIdleActionState(): TenantActionState {
  return {
    status: 'idle',
    message: '',
  };
}

function createSubmittingActionState(): TenantActionState {
  return {
    status: 'submitting',
    message: '',
  };
}

function createErrorActionState(message: string): TenantActionState {
  return {
    status: 'error',
    message,
  };
}

function formatTenantError(error: unknown, fallbackMessage: string): string {
  const normalizedError = mapUnknownError(error);

  if (normalizedError instanceof ApiRequestError) {
    if (normalizedError.status === 0) {
      return 'The tenant-service gateway is currently unreachable.';
    }

    if (normalizedError.status === 403) {
      return 'The current operator session is not allowed to manage tenants.';
    }

    if (normalizedError.status === 404) {
      return 'This tenant record could not be found.';
    }

    if (normalizedError.status === 409) {
      return `${normalizedError.message} Correlation ${normalizedError.correlationId}.`;
    }

    if (normalizedError.validationErrors.length > 0) {
      return normalizedError.validationErrors
        .map((validationError) => validationError.message)
        .join(' ');
    }

    return normalizedError.correlationId === 'UNKNOWN'
      ? normalizedError.message
      : `${normalizedError.message} Correlation ${normalizedError.correlationId}.`;
  }

  return fallbackMessage;
}
