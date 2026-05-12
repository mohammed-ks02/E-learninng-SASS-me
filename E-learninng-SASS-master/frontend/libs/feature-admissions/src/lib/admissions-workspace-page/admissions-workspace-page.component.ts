import { Component, computed, effect, inject } from '@angular/core';
import { toSignal } from '@angular/core/rxjs-interop';
import { ActivatedRoute, ParamMap, Router } from '@angular/router';
import { StatCardComponent, StatusBadgeComponent } from '@frontend/ui';
import { map } from 'rxjs';
import { AdmissionDetailPageComponent } from '../admission-detail-page/admission-detail-page.component';
import { AdmissionsFacade } from '../admissions.facade';
import { AdmissionsListPageComponent } from '../admissions-list-page/admissions-list-page.component';
import { AdmissionsListQuery } from '../admissions.models';
import {
  ADMISSION_STATUS_OPTIONS,
  DEFAULT_ADMISSIONS_QUERY,
  compactId,
  normalizeAdmissionSortOption,
  normalizeAdmissionStatusFilter,
  normalizePageNumber,
} from '../admissions.utils';

interface AdmissionsRouteState {
  query: AdmissionsListQuery;
  admissionId: string | null;
}

@Component({
  selector: 'lib-admissions-workspace-page',
  imports: [
    AdmissionDetailPageComponent,
    AdmissionsListPageComponent,
    StatCardComponent,
    StatusBadgeComponent,
  ],
  providers: [AdmissionsFacade],
  templateUrl: './admissions-workspace-page.component.html',
  styleUrl: './admissions-workspace-page.component.css',
})
export class AdmissionsWorkspacePageComponent {
  private readonly route = inject(ActivatedRoute);
  private readonly router = inject(Router);
  private readonly facade = inject(AdmissionsFacade);
  private readonly routeState = toSignal(
    this.route.queryParamMap.pipe(map((queryParamMap) => readRouteState(queryParamMap))),
    {
      initialValue: readRouteState(this.route.snapshot.queryParamMap),
    },
  );

  readonly vm = this.facade.vm;
  readonly selectedAdmissionId = computed(() => this.routeState().admissionId);
  readonly detailOpen = computed(() => this.selectedAdmissionId() !== null);
  readonly queueFilterLabel = computed(() => {
    const activeStatus = this.routeState().query.status;

    return (
      ADMISSION_STATUS_OPTIONS.find((option) => option.value === activeStatus)?.label ??
      ADMISSION_STATUS_OPTIONS[0].label
    );
  });
  readonly focusLabel = computed(() =>
    this.selectedAdmissionId() ? compactId(this.selectedAdmissionId()) : 'Queue',
  );
  readonly documentsLabel = computed(() => {
    if (!this.selectedAdmissionId()) {
      return '--';
    }

    const totalDocuments = this.vm().documentsState.page?.totalElements;

    return typeof totalDocuments === 'number' ? `${totalDocuments}` : 'Pending';
  });
  readonly metrics = computed(() => {
    const totalAdmissions = this.vm().listState.page?.totalElements;

    return [
      {
        label: 'Queue',
        value: typeof totalAdmissions === 'number' ? `${totalAdmissions}` : 'Pending',
        note: 'Admissions returned by the current tenant-scoped SIS filter.',
      },
      {
        label: this.detailOpen() ? 'Focus' : 'Filter',
        value: this.detailOpen() ? this.focusLabel() : this.queueFilterLabel(),
        note: this.detailOpen()
          ? 'The active admission remains inside the same queue state.'
          : 'List filters are preserved while opening and closing records.',
      },
      {
        label: 'Documents',
        value: this.documentsLabel(),
        note: this.detailOpen()
          ? 'Supporting documents linked to the selected admission.'
          : 'Open one admission to inspect uploaded documents.',
      },
    ] as const;
  });
  readonly viewSummary = computed(() =>
    this.detailOpen()
      ? 'Review one tenant-scoped admission, inspect documents, and complete workflow actions without losing the queue filters.'
      : 'Filter, sort, and paginate admissions from the SIS queue before opening one record for detail review.',
  );

  constructor() {
    effect(() => {
      const nextRouteState = this.routeState();

      this.facade.setQuery(nextRouteState.query);
      this.facade.setAdmissionId(nextRouteState.admissionId);
    });
  }

  protected refresh(): void {
    this.facade.refreshList();

    if (this.detailOpen()) {
      this.facade.refreshCurrentAdmission();
    }
  }

  protected async updateQuery(query: AdmissionsListQuery): Promise<void> {
    await this.navigate(query, this.selectedAdmissionId());
  }

  protected async openAdmission(admissionId: string): Promise<void> {
    await this.navigate(this.routeState().query, admissionId);
  }

  protected async closeAdmission(): Promise<void> {
    await this.navigate(this.routeState().query, null);
  }

  private navigate(
    query: AdmissionsListQuery,
    admissionId: string | null,
  ): Promise<boolean> {
    return this.router.navigate([], {
      relativeTo: this.route,
      queryParams: buildQueryParams(query, admissionId),
    });
  }
}

function readRouteState(queryParamMap: ParamMap): AdmissionsRouteState {
  return {
    query: {
      status: normalizeAdmissionStatusFilter(queryParamMap.get('status')),
      sort: normalizeAdmissionSortOption(queryParamMap.get('sort')),
      page: normalizePageNumber(queryParamMap.get('page')),
      size: DEFAULT_ADMISSIONS_QUERY.size,
    },
    admissionId: normalizeAdmissionId(queryParamMap.get('admissionId')),
  };
}

function buildQueryParams(
  query: AdmissionsListQuery,
  admissionId: string | null,
): Record<string, string | number | null> {
  return {
    status: query.status === DEFAULT_ADMISSIONS_QUERY.status ? null : query.status,
    sort: query.sort === DEFAULT_ADMISSIONS_QUERY.sort ? null : query.sort,
    page: query.page === DEFAULT_ADMISSIONS_QUERY.page ? null : query.page,
    admissionId,
  };
}

function normalizeAdmissionId(value: string | null | undefined): string | null {
  return typeof value === 'string' && value.trim() ? value.trim() : null;
}
