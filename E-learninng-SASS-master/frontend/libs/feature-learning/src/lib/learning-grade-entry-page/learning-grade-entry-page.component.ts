import { Component, computed, effect, inject, output, signal } from '@angular/core';
import {
  FormArray,
  FormControl,
  FormGroup,
  NonNullableFormBuilder,
  ReactiveFormsModule,
  Validators,
} from '@angular/forms';
import {
  DrawerPanelComponent,
  PaginationControlsComponent,
  PanelStateNoticeComponent,
  SurfacePanelComponent,
} from '@frontend/ui';
import { LearningFacade } from '../learning.facade';
import { BulkLearningGradesPayload, LearningGradeRecord } from '../learning.models';
import { LearningAssessmentStatusBadgeComponent } from '../learning-assessment-status-badge/learning-assessment-status-badge.component';
import {
  compactId,
  formatDate,
  formatDateTime,
  formatScore,
} from '../learning.utils';

type GradeRowForm = FormGroup<{
  studentId: FormControl<string>;
  score: FormControl<string>;
  comment: FormControl<string>;
}>;

@Component({
  selector: 'lib-learning-grade-entry-page',
  imports: [
    DrawerPanelComponent,
    LearningAssessmentStatusBadgeComponent,
    PaginationControlsComponent,
    PanelStateNoticeComponent,
    ReactiveFormsModule,
    SurfacePanelComponent,
  ],
  templateUrl: './learning-grade-entry-page.component.html',
  styleUrl: './learning-grade-entry-page.component.css',
})
export class LearningGradeEntryPageComponent {
  private readonly facade = inject(LearningFacade);
  private readonly formBuilder = inject(NonNullableFormBuilder);

  readonly backRequested = output<void>();
  protected readonly publishDrawerOpen = signal(false);
  protected readonly localErrorMessage = signal('');
  readonly vm = this.facade.vm;
  readonly selectedAssessment = computed(() => this.vm().selectedAssessment);

  protected readonly form = this.formBuilder.group({
    grades: this.formBuilder.array<GradeRowForm>([]),
  });
  protected readonly compactId = compactId;

  private readonly hydratedSignature = signal('');

  constructor() {
    effect(() => {
      const assessmentId = this.vm().selectedAssessmentId;

      if (!assessmentId) {
        this.replaceRows([createBlankGradeRow()]);
        this.hydratedSignature.set('');
        this.localErrorMessage.set('');
      }
    });

    effect(() => {
      const assessmentId = this.vm().selectedAssessmentId;
      const state = this.vm().gradesState;

      if (!assessmentId || (state.status !== 'ready' && state.status !== 'empty')) {
        return;
      }

      const fingerprint = `${assessmentId}:${state.page?.page ?? 0}:${(state.page?.content ?? [])
        .map((grade) => `${grade.id}:${grade.studentId}:${grade.score}:${grade.comment ?? ''}`)
        .join('|')}`;

      if (fingerprint === this.hydratedSignature()) {
        return;
      }

      const nextRows = (state.page?.content ?? []).map((grade) =>
        mapGradeRecordToRow(grade),
      );

      this.replaceRows(nextRows.length > 0 ? nextRows : [createBlankGradeRow()]);
      this.hydratedSignature.set(fingerprint);
      this.localErrorMessage.set('');
    });
  }

  protected get gradeRows(): FormArray<GradeRowForm> {
    return this.form.controls.grades;
  }

  protected gradeControls(): readonly GradeRowForm[] {
    return this.gradeRows.controls;
  }

  protected addRow(): void {
    this.gradeRows.push(this.createRowGroup(createBlankGradeRow()));
  }

  protected removeRow(index: number): void {
    if (this.gradeRows.length <= 1) {
      return;
    }

    this.gradeRows.removeAt(index);
  }

  protected resetRows(): void {
    const grades = this.vm().gradesState.page?.content ?? [];
    const nextRows = grades.map((grade) => mapGradeRecordToRow(grade));

    this.replaceRows(nextRows.length > 0 ? nextRows : [createBlankGradeRow()]);
    this.localErrorMessage.set('');
  }

  protected requestPage(page: number): void {
    this.facade.setGradesPage(page);
  }

  protected back(): void {
    this.backRequested.emit();
  }

  protected controlInvalid(
    row: GradeRowForm,
    controlName: 'studentId' | 'score' | 'comment',
  ): boolean {
    const control = row.controls[controlName];

    return control.invalid && control.touched;
  }

  protected canEditRows(): boolean {
    return (
      this.vm().canManageSelectedAssessment &&
      this.vm().saveGradesState.status !== 'submitting' &&
      this.vm().publishAssessmentState.status !== 'submitting'
    );
  }

  protected openPublishDrawer(): void {
    if (!this.vm().canPublishSelectedAssessment) {
      return;
    }

    this.facade.resetActionState('publishAssessment');
    this.publishDrawerOpen.set(true);
  }

  protected closePublishDrawer(): void {
    this.facade.resetActionState('publishAssessment');
    this.publishDrawerOpen.set(false);
  }

  protected async saveGrades(): Promise<void> {
    this.localErrorMessage.set('');

    if (this.form.invalid) {
      this.form.markAllAsTouched();
      return;
    }

    const maxScore = this.selectedAssessment()?.maxScore ?? 0;
    const seenStudents = new Set<string>();
    const rows = this.gradeControls().map((row) => ({
      studentId: row.controls.studentId.getRawValue().trim(),
      score: Number.parseFloat(row.controls.score.getRawValue()),
      comment: normalizeOptionalValue(row.controls.comment.getRawValue()),
    }));

    for (const row of rows) {
      if (seenStudents.has(row.studentId)) {
        this.localErrorMessage.set('Student IDs must remain unique in one bulk save.');
        return;
      }

      seenStudents.add(row.studentId);

      if (!Number.isFinite(row.score) || row.score < 0 || row.score > maxScore) {
        this.localErrorMessage.set(
          `Scores must stay between 0 and ${formatScore(maxScore)}.`,
        );
        return;
      }
    }

    await this.facade.bulkUpsertGrades({
      grades: rows,
    } satisfies BulkLearningGradesPayload);
  }

  protected async publishAssessment(): Promise<void> {
    if (await this.facade.publishAssessment()) {
      this.closePublishDrawer();
    }
  }

  protected noticeTitle(): string {
    switch (this.vm().gradesState.status) {
      case 'loading':
        return this.vm().gradesState.page?.content?.length
          ? 'Refreshing grade rows'
          : 'Loading grade rows';
      case 'idle':
        return 'Assessment required';
      case 'empty':
        return 'No grades saved yet';
      case 'error':
        return 'Grade history unavailable';
      default:
        return '';
    }
  }

  protected noticeTone(): 'neutral' | 'accent' | 'danger' {
    switch (this.vm().gradesState.status) {
      case 'loading':
      case 'idle':
        return 'accent';
      case 'error':
        return 'danger';
      default:
        return 'neutral';
    }
  }

  protected assessmentDateLabel(): string {
    return formatDate(this.selectedAssessment()?.assessmentDate ?? null);
  }

  protected createdAtLabel(): string {
    return formatDateTime(this.selectedAssessment()?.createdAt ?? null);
  }

  protected publishedAtLabel(): string {
    return formatDateTime(this.selectedAssessment()?.publishedAt ?? null);
  }

  protected maxScoreLabel(): string {
    return formatScore(this.selectedAssessment()?.maxScore ?? null);
  }

  protected coefficientLabel(): string {
    return formatScore(this.selectedAssessment()?.coefficient ?? null);
  }

  private replaceRows(values: readonly GradeRowValue[]): void {
    const nextArray = this.formBuilder.array(
      values.map((value) => this.createRowGroup(value)),
    );

    this.form.setControl('grades', nextArray);
    this.form.markAsPristine();
  }

  private createRowGroup(value: GradeRowValue): GradeRowForm {
    return this.formBuilder.group({
      studentId: this.formBuilder.control(value.studentId, [
        Validators.required,
        Validators.maxLength(26),
      ]),
      score: this.formBuilder.control(value.score, [Validators.required]),
      comment: this.formBuilder.control(value.comment, [Validators.maxLength(1000)]),
    });
  }
}

interface GradeRowValue {
  studentId: string;
  score: string;
  comment: string;
}

function createBlankGradeRow(): GradeRowValue {
  return {
    studentId: '',
    score: '0.00',
    comment: '',
  };
}

function mapGradeRecordToRow(grade: LearningGradeRecord): GradeRowValue {
  return {
    studentId: grade.studentId,
    score: grade.score.toFixed(2),
    comment: grade.comment ?? '',
  };
}

function normalizeOptionalValue(value: string): string | null {
  const normalized = value.trim();

  return normalized ? normalized : null;
}
