import { Component, computed, inject, output } from '@angular/core';
import {
  PaginationControlsComponent,
  PanelStateNoticeComponent,
  SurfacePanelComponent,
} from '@frontend/ui';
import { AdmissionStatusBadgeComponent } from '../admission-status-badge/admission-status-badge.component';
import { AdmissionsFacade } from '../admissions.facade';
import { AdmissionRecord, AdmissionsListQuery } from '../admissions.models';
import {
  ADMISSION_SORT_OPTIONS,
  ADMISSION_STATUS_OPTIONS,
  DEFAULT_ADMISSIONS_QUERY,
  candidateFullName,
  compactId,
  formatDate,
  formatDateTime,
  sameAdmissionsQuery,
} from '../admissions.utils';

@Component({
  selector: 'lib-admissions-list-page',
  imports: [
    AdmissionStatusBadgeComponent,
    PaginationControlsComponent,
    PanelStateNoticeComponent,
    SurfacePanelComponent,
  ],
  templateUrl: './admissions-list-page.component.html',
  styleUrl: './admissions-list-page.component.css',
})
export class AdmissionsListPageComponent {
  private readonly facade = inject(AdmissionsFacade);

  readonly queryChange = output<AdmissionsListQuery>();
  readonly admissionSelected = output<string>();
  readonly vm = this.facade.vm;
  readonly rows = computed(() => this.vm().listState.page?.content ?? []);

  protected readonly statusOptions = ADMISSION_STATUS_OPTIONS;
  protected readonly sortOptions = ADMISSION_SORT_OPTIONS;
  protected readonly formatDateTime = formatDateTime;

  protected filteredCountLabel(): string {
    const totalAdmissions = this.vm().listState.page?.totalElements;

    return typeof totalAdmissions === 'number'
      ? `${totalAdmissions} admissions`
      : 'Admissions pending';
  }

  protected resetDisabled(): boolean {
    return sameAdmissionsQuery(this.vm().query, DEFAULT_ADMISSIONS_QUERY);
  }

  protected changeStatus(event: Event): void {
    const target = event.target as HTMLSelectElement;

    this.emitQuery({
      ...this.vm().query,
      status:
        ADMISSION_STATUS_OPTIONS.find((option) => option.value === target.value)?.value ??
        DEFAULT_ADMISSIONS_QUERY.status,
      page: 0,
    });
  }

  protected changeSort(event: Event): void {
    const target = event.target as HTMLSelectElement;

    this.emitQuery({
      ...this.vm().query,
      sort:
        ADMISSION_SORT_OPTIONS.find((option) => option.value === target.value)?.value ??
        DEFAULT_ADMISSIONS_QUERY.sort,
      page: 0,
    });
  }

  protected resetFilters(): void {
    this.emitQuery(DEFAULT_ADMISSIONS_QUERY);
  }

  protected requestPage(page: number): void {
    this.emitQuery({
      ...this.vm().query,
      page,
    });
  }

  protected openAdmission(admissionId: string): void {
    this.admissionSelected.emit(admissionId);
  }

  protected noticeTitle(): string {
    switch (this.vm().listState.status) {
      case 'loading':
        return this.rows().length > 0 ? 'Refreshing queue' : 'Loading admissions';
      case 'idle':
        return 'Session required';
      case 'empty':
        return 'No admissions in this queue';
      case 'error':
        return 'Admissions unavailable';
      default:
        return '';
    }
  }

  protected noticeTone(): 'neutral' | 'accent' | 'danger' {
    switch (this.vm().listState.status) {
      case 'loading':
      case 'idle':
        return 'accent';
      case 'error':
        return 'danger';
      default:
        return 'neutral';
    }
  }

  protected candidateName(admission: AdmissionRecord): string {
    return candidateFullName(admission.studentFirstName, admission.studentLastName);
  }

  protected candidateMeta(admission: AdmissionRecord): string {
    return `Born ${formatDate(admission.studentBirthDate)} • Parent ${compactId(admission.parentId)}`;
  }

  protected submittedLabel(admission: AdmissionRecord): string {
    return formatDateTime(admission.submittedAt);
  }

  protected reviewLabel(admission: AdmissionRecord): string {
    if (admission.reviewedAt) {
      return formatDateTime(admission.reviewedAt);
    }

    return 'Awaiting review';
  }

  protected reviewMeta(admission: AdmissionRecord): string {
    if (admission.reviewedBy) {
      return `Reviewed by ${compactId(admission.reviewedBy)}`;
    }

    if (admission.rejectionReason) {
      return 'Reason captured for rejection.';
    }

    return `Academic year ${compactId(admission.academicYearId)} • Level ${compactId(admission.levelId)}`;
  }

  private emitQuery(query: AdmissionsListQuery): void {
    if (sameAdmissionsQuery(this.vm().query, query)) {
      return;
    }

    this.queryChange.emit(query);
  }
}
