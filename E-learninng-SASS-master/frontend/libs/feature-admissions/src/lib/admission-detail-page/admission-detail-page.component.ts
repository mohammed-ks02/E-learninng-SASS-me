import { Component, computed, inject, output, signal } from '@angular/core';
import {
  DrawerPanelComponent,
  PaginationControlsComponent,
  PanelStateNoticeComponent,
  StatusBadgeComponent,
  SurfacePanelComponent,
} from '@frontend/ui';
import { AdmissionApproveFormComponent } from '../admission-approve-form/admission-approve-form.component';
import { AdmissionRejectFormComponent } from '../admission-reject-form/admission-reject-form.component';
import { AdmissionStatusBadgeComponent } from '../admission-status-badge/admission-status-badge.component';
import { AdmissionsFacade } from '../admissions.facade';
import {
  AdmissionDocumentRecord,
  ApproveAdmissionPayload,
  RejectAdmissionPayload,
} from '../admissions.models';
import {
  candidateFullName,
  compactId,
  formatDate,
  formatDateTime,
} from '../admissions.utils';

type AdmissionDrawer = 'review' | 'approve' | 'reject';

interface AdmissionFact {
  label: string;
  value: string;
}

@Component({
  selector: 'lib-admission-detail-page',
  imports: [
    AdmissionApproveFormComponent,
    AdmissionRejectFormComponent,
    AdmissionStatusBadgeComponent,
    DrawerPanelComponent,
    PaginationControlsComponent,
    PanelStateNoticeComponent,
    StatusBadgeComponent,
    SurfacePanelComponent,
  ],
  templateUrl: './admission-detail-page.component.html',
  styleUrl: './admission-detail-page.component.css',
})
export class AdmissionDetailPageComponent {
  private readonly facade = inject(AdmissionsFacade);

  readonly backRequested = output<void>();
  readonly vm = this.facade.vm;
  readonly admission = computed(() => this.vm().detailState.data);
  readonly documents = computed(() => this.vm().documentsState.page?.content ?? []);
  protected readonly activeDrawer = signal<AdmissionDrawer | null>(null);
  protected readonly candidateFullName = candidateFullName;
  protected readonly compactId = compactId;

  readonly candidateName = computed(() => {
    const admission = this.admission();

    return admission
      ? candidateFullName(admission.studentFirstName, admission.studentLastName)
      : 'Admission record';
  });
  readonly detailNoticeTitle = computed(() => {
    switch (this.vm().detailState.status) {
      case 'loading':
        return this.admission() ? 'Refreshing admission' : 'Loading admission';
      case 'idle':
        return 'Admission not selected';
      case 'error':
        return 'Admission unavailable';
      default:
        return '';
    }
  });
  readonly detailNoticeTone = computed<'neutral' | 'accent' | 'danger'>(() => {
    switch (this.vm().detailState.status) {
      case 'loading':
      case 'idle':
        return 'accent';
      case 'error':
        return 'danger';
      default:
        return 'neutral';
    }
  });
  readonly documentsNoticeTitle = computed(() => {
    switch (this.vm().documentsState.status) {
      case 'loading':
        return this.documents().length > 0 ? 'Refreshing documents' : 'Loading documents';
      case 'idle':
        return 'Document context required';
      case 'empty':
        return 'No documents uploaded';
      case 'error':
        return 'Documents unavailable';
      default:
        return '';
    }
  });
  readonly documentsNoticeTone = computed<'neutral' | 'accent' | 'danger'>(() => {
    switch (this.vm().documentsState.status) {
      case 'loading':
      case 'idle':
        return 'accent';
      case 'error':
        return 'danger';
      default:
        return 'neutral';
    }
  });
  readonly drawerTitle = computed(() => {
    switch (this.activeDrawer()) {
      case 'review':
        return 'Move admission to review';
      case 'approve':
        return 'Approve admission';
      case 'reject':
        return 'Reject admission';
      default:
        return '';
    }
  });
  readonly drawerSummary = computed(() => {
    switch (this.activeDrawer()) {
      case 'review':
        return 'Review is a queue transition only. The student record is created only after approval.';
      case 'approve':
        return 'Approval creates the downstream student record through the existing SIS workflow.';
      case 'reject':
        return 'Rejections require a reason so the queue and audit trail stay explicit.';
      default:
        return '';
    }
  });
  readonly overviewFacts = computed<readonly AdmissionFact[]>(() => {
    const admission = this.admission();

    if (!admission) {
      return [];
    }

    return [
      {
        label: 'Birth date',
        value: formatDate(admission.studentBirthDate),
      },
      {
        label: 'Parent',
        value: compactId(admission.parentId),
      },
      {
        label: 'Academic year',
        value: compactId(admission.academicYearId),
      },
      {
        label: 'Level',
        value: compactId(admission.levelId),
      },
    ];
  });
  readonly workflowFacts = computed<readonly AdmissionFact[]>(() => {
    const admission = this.admission();

    if (!admission) {
      return [];
    }

    return [
      {
        label: 'Admission ID',
        value: compactId(admission.id),
      },
      {
        label: 'Tenant',
        value: compactId(admission.tenantId),
      },
      {
        label: 'Submitted',
        value: formatDateTime(admission.submittedAt),
      },
      {
        label: 'Updated',
        value: formatDateTime(admission.updatedAt),
      },
    ];
  });
  readonly timelineFacts = computed<readonly AdmissionFact[]>(() => {
    const admission = this.admission();

    if (!admission) {
      return [];
    }

    return [
      {
        label: 'Reviewed at',
        value: formatDateTime(admission.reviewedAt),
      },
      {
        label: 'Reviewed by',
        value: admission.reviewedBy ? compactId(admission.reviewedBy) : 'Pending',
      },
      {
        label: 'Rejection reason',
        value: admission.rejectionReason?.trim() || 'None captured',
      },
      {
        label: 'Created',
        value: formatDateTime(admission.createdAt),
      },
    ];
  });
  readonly studentFacts = computed<readonly AdmissionFact[]>(() => {
    const student = this.vm().latestApprovedStudent;

    if (!student) {
      return [];
    }

    return [
      {
        label: 'Student ID',
        value: compactId(student.id),
      },
      {
        label: 'Class group',
        value: student.classGroupId ? compactId(student.classGroupId) : 'Pending',
      },
      {
        label: 'Enrolled',
        value: formatDateTime(student.enrolledAt),
      },
      {
        label: 'Keycloak user',
        value: student.keycloakUserId ? compactId(student.keycloakUserId) : 'Pending',
      },
    ];
  });

  protected back(): void {
    this.backRequested.emit();
  }

  protected refresh(): void {
    this.facade.refreshCurrentAdmission();
  }

  protected openDrawer(drawer: AdmissionDrawer): void {
    this.closeDrawer();
    this.facade.resetActionState(drawer);
    this.activeDrawer.set(drawer);
  }

  protected closeDrawer(): void {
    const drawer = this.activeDrawer();

    if (drawer) {
      this.facade.resetActionState(drawer);
    }

    this.activeDrawer.set(null);
  }

  protected setDocumentsPage(page: number): void {
    this.facade.setDocumentsPage(page);
  }

  protected hasAvailableActions(): boolean {
    return this.vm().canReview || this.vm().canApprove || this.vm().canReject;
  }

  protected actionBusy(): boolean {
    return (
      this.vm().reviewState.status === 'submitting' ||
      this.vm().approveState.status === 'submitting' ||
      this.vm().rejectState.status === 'submitting'
    );
  }

  protected async confirmReview(): Promise<void> {
    if (await this.facade.reviewAdmission()) {
      this.closeDrawer();
    }
  }

  protected async submitApproval(payload: ApproveAdmissionPayload): Promise<void> {
    if (await this.facade.approveAdmission(payload)) {
      this.closeDrawer();
    }
  }

  protected async submitRejection(payload: RejectAdmissionPayload): Promise<void> {
    if (await this.facade.rejectAdmission(payload)) {
      this.closeDrawer();
    }
  }

  protected documentSubtitle(document: AdmissionDocumentRecord): string {
    return `Media ${compactId(document.mediaId)} • Uploaded ${formatDateTime(document.uploadedAt)}`;
  }
}
