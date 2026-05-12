import { Component, effect, inject, output, signal } from '@angular/core';
import {
  NonNullableFormBuilder,
  ReactiveFormsModule,
} from '@angular/forms';
import {
  DrawerPanelComponent,
  PaginationControlsComponent,
  PanelStateNoticeComponent,
  SurfacePanelComponent,
} from '@frontend/ui';
import { LearningFacade } from '../learning.facade';
import {
  CreateLearningAssessmentPayload,
  LearningAssessmentRecord,
} from '../learning.models';
import { LearningAssessmentFormComponent } from '../learning-assessment-form/learning-assessment-form.component';
import { LearningAssessmentStatusBadgeComponent } from '../learning-assessment-status-badge/learning-assessment-status-badge.component';
import {
  DEFAULT_LEARNING_ASSESSMENTS_QUERY,
  compactId,
  formatDate,
  formatDateTime,
  formatScore,
  normalizeLearningQueryText,
} from '../learning.utils';

@Component({
  selector: 'lib-learning-assessments-page',
  imports: [
    DrawerPanelComponent,
    LearningAssessmentFormComponent,
    LearningAssessmentStatusBadgeComponent,
    PaginationControlsComponent,
    PanelStateNoticeComponent,
    ReactiveFormsModule,
    SurfacePanelComponent,
  ],
  templateUrl: './learning-assessments-page.component.html',
  styleUrl: './learning-assessments-page.component.css',
})
export class LearningAssessmentsPageComponent {
  private readonly facade = inject(LearningFacade);
  private readonly formBuilder = inject(NonNullableFormBuilder);

  readonly assessmentSelected = output<LearningAssessmentRecord>();
  protected readonly createDrawerOpen = signal(false);
  readonly vm = this.facade.vm;

  protected readonly filterForm = this.formBuilder.group({
    classGroupId: this.formBuilder.control(''),
  });
  protected readonly compactId = compactId;

  constructor() {
    effect(() => {
      this.filterForm.patchValue(
        {
          classGroupId: this.vm().assessmentsQuery.classGroupId ?? '',
        },
        {
          emitEvent: false,
        },
      );
    });
  }

  protected openCreateDrawer(): void {
    if (!this.vm().canCreateAssessment) {
      return;
    }

    this.facade.resetActionState('createAssessment');
    this.createDrawerOpen.set(true);
  }

  protected closeCreateDrawer(): void {
    this.facade.resetActionState('createAssessment');
    this.createDrawerOpen.set(false);
  }

  protected applyFilters(): void {
    this.facade.setAssessmentsQuery({
      ...this.vm().assessmentsQuery,
      classGroupId: normalizeLearningQueryText(
        this.filterForm.controls.classGroupId.getRawValue(),
      ),
      page: 0,
    });
  }

  protected resetFilters(): void {
    this.filterForm.reset({
      classGroupId: '',
    });
    this.facade.setAssessmentsQuery(DEFAULT_LEARNING_ASSESSMENTS_QUERY);
  }

  protected requestPage(page: number): void {
    this.facade.setAssessmentsQuery({
      ...this.vm().assessmentsQuery,
      page,
    });
  }

  protected openGrades(assessment: LearningAssessmentRecord): void {
    this.assessmentSelected.emit(assessment);
  }

  protected async createAssessment(
    payload: CreateLearningAssessmentPayload,
  ): Promise<void> {
    const assessment = await this.facade.createAssessment(payload);

    if (assessment) {
      this.closeCreateDrawer();
      this.assessmentSelected.emit(assessment);
    }
  }

  protected noticeTitle(): string {
    switch (this.vm().assessmentsState.status) {
      case 'loading':
        return this.vm().assessmentsState.page?.content?.length
          ? 'Refreshing assessments'
          : 'Loading assessments';
      case 'idle':
        return this.vm().canReadAssessments
          ? 'Class group required'
          : 'Role access required';
      case 'empty':
        return 'No assessments found';
      case 'error':
        return 'Assessment history unavailable';
      default:
        return '';
    }
  }

  protected noticeTone(): 'neutral' | 'accent' | 'danger' {
    switch (this.vm().assessmentsState.status) {
      case 'loading':
      case 'idle':
        return 'accent';
      case 'error':
        return 'danger';
      default:
        return 'neutral';
    }
  }

  protected createdAtLabel(assessment: LearningAssessmentRecord): string {
    return formatDateTime(assessment.createdAt);
  }

  protected assessmentDateLabel(assessment: LearningAssessmentRecord): string {
    return formatDate(assessment.assessmentDate);
  }

  protected maxScoreLabel(assessment: LearningAssessmentRecord): string {
    return formatScore(assessment.maxScore);
  }

  protected coefficientLabel(assessment: LearningAssessmentRecord): string {
    return formatScore(assessment.coefficient);
  }

  protected teacherLabel(assessment: LearningAssessmentRecord): string {
    return compactId(assessment.teacherId);
  }

  protected subjectLabel(assessment: LearningAssessmentRecord): string {
    return compactId(assessment.subjectId);
  }
}
