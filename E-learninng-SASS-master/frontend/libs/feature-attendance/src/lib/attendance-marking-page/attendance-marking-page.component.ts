import { Component, effect, inject, output, signal } from '@angular/core';
import {
  FormArray,
  FormControl,
  FormGroup,
  NonNullableFormBuilder,
  ReactiveFormsModule,
  Validators,
} from '@angular/forms';
import {
  PanelStateNoticeComponent,
  PaginationControlsComponent,
  StatusBadgeComponent,
  SurfacePanelComponent,
} from '@frontend/ui';
import { AttendanceFacade } from '../attendance.facade';
import {
  AttendanceMarkPayload,
  AttendanceRecordEntry,
  AttendanceRecordStatus,
} from '../attendance.models';
import { AttendanceRecordStatusBadgeComponent } from '../attendance-record-status-badge/attendance-record-status-badge.component';
import { AttendanceSessionStatusBadgeComponent } from '../attendance-session-status-badge/attendance-session-status-badge.component';
import {
  ATTENDANCE_STATUS_OPTIONS,
  compactId,
  formatDate,
  formatDateTime,
  sessionTimeRange,
} from '../attendance.utils';

type AttendanceRecordFormGroup = FormGroup<{
  studentId: FormControl<string>;
  status: FormControl<AttendanceRecordStatus>;
  reason: FormControl<string>;
}>;

@Component({
  selector: 'lib-attendance-marking-page',
  imports: [
    AttendanceRecordStatusBadgeComponent,
    AttendanceSessionStatusBadgeComponent,
    PanelStateNoticeComponent,
    PaginationControlsComponent,
    ReactiveFormsModule,
    StatusBadgeComponent,
    SurfacePanelComponent,
  ],
  templateUrl: './attendance-marking-page.component.html',
})
export class AttendanceMarkingPageComponent {
  private readonly facade = inject(AttendanceFacade);
  private readonly formBuilder = inject(NonNullableFormBuilder);
  private readonly syncedSignature = signal('');

  readonly backRequested = output<void>();
  readonly summaryRequested = output<string>();
  readonly vm = this.facade.vm;
  protected readonly localErrorMessage = signal('');
  protected readonly compactId = compactId;
  protected readonly statusOptions = ATTENDANCE_STATUS_OPTIONS;
  protected readonly formatDate = formatDate;
  protected readonly formatDateTime = formatDateTime;
  protected readonly form = this.formBuilder.group({
    records: this.formBuilder.array<AttendanceRecordFormGroup>([
      this.createRecordGroup(),
    ]),
  });

  constructor() {
    effect(() => {
      const session = this.vm().selectedSession;
      const records = this.vm().sessionRecordsState.page?.content ?? [];
      const signature = buildRecordsSignature(session?.id ?? null, records);

      if (signature === this.syncedSignature()) {
        return;
      }

      this.syncRecords(records);
      this.syncedSignature.set(signature);
      this.localErrorMessage.set('');
    });
  }

  protected get recordRows(): AttendanceRecordFormGroup[] {
    return this.recordsArray.controls;
  }

  protected actionBusy(): boolean {
    return (
      this.vm().markState.status === 'submitting' ||
      this.vm().closeState.status === 'submitting'
    );
  }

  protected canEditRows(): boolean {
    return this.vm().canMarkSession && !this.actionBusy();
  }

  protected addRow(): void {
    this.recordsArray.push(this.createRecordGroup());
  }

  protected removeRow(index: number): void {
    if (this.recordRows.length <= 1) {
      return;
    }

    this.recordsArray.removeAt(index);
  }

  protected async saveRecords(): Promise<void> {
    this.localErrorMessage.set('');

    if (this.form.invalid) {
      this.form.markAllAsTouched();
      this.localErrorMessage.set('Complete the required student and status fields before saving.');
      return;
    }

    await this.facade.bulkMarkAttendance({
      records: this.recordRows.map((recordGroup) => ({
        studentId: normalizeText(recordGroup.controls.studentId.getRawValue()) ?? '',
        status: recordGroup.controls.status.getRawValue(),
        reason: normalizeText(recordGroup.controls.reason.getRawValue()),
        mediaId: null,
      })),
    });
  }

  protected async closeSession(): Promise<void> {
    await this.facade.closeSession();
  }

  protected back(): void {
    this.backRequested.emit();
  }

  protected selectStudentSummary(index: number): void {
    const studentId = normalizeText(
      this.recordRows[index]?.controls.studentId.getRawValue(),
    );

    if (!studentId) {
      this.localErrorMessage.set('Enter a student ID before opening the summary view.');
      return;
    }

    this.facade.setStudentId(studentId);
    this.summaryRequested.emit(studentId);
  }

  protected requestRecordsPage(page: number): void {
    this.facade.setSessionRecordsPage(page);
  }

  protected sessionDateLabel(): string {
    return formatDate(this.vm().selectedSession?.sessionDate);
  }

  protected createdAtLabel(): string {
    return formatDateTime(this.vm().selectedSession?.createdAt);
  }

  protected timeRangeLabel(): string {
    return this.vm().selectedSession
      ? sessionTimeRange(this.vm().selectedSession!)
      : 'Unavailable';
  }

  protected reasonLabel(record: AttendanceRecordEntry): string {
    return record.reason ?? 'No reason captured';
  }

  protected recordNoticeTitle(): string {
    switch (this.vm().sessionRecordsState.status) {
      case 'loading':
        return 'Loading session records';
      case 'idle':
        return 'Select a session';
      case 'empty':
        return 'No saved records yet';
      case 'error':
        return 'Attendance records unavailable';
      default:
        return '';
    }
  }

  protected recordNoticeTone(): 'neutral' | 'accent' | 'danger' {
    switch (this.vm().sessionRecordsState.status) {
      case 'loading':
      case 'idle':
        return 'accent';
      case 'error':
        return 'danger';
      default:
        return 'neutral';
    }
  }

  protected summaryNoticeTitle(): string {
    switch (this.vm().studentSummaryState.status) {
      case 'loading':
        return 'Loading student summary';
      case 'idle':
        return 'Student summary available';
      case 'error':
        return 'Student summary unavailable';
      default:
        return '';
    }
  }

  protected summaryNoticeTone(): 'neutral' | 'accent' | 'danger' {
    switch (this.vm().studentSummaryState.status) {
      case 'loading':
      case 'idle':
        return 'accent';
      case 'error':
        return 'danger';
      default:
        return 'neutral';
    }
  }

  private get recordsArray(): FormArray<AttendanceRecordFormGroup> {
    return this.form.controls.records;
  }

  private syncRecords(records: readonly AttendanceRecordEntry[]): void {
    this.recordsArray.clear();

    if (records.length === 0) {
      this.recordsArray.push(this.createRecordGroup());
      return;
    }

    for (const record of records) {
      this.recordsArray.push(this.createRecordGroup(record));
    }
  }

  private createRecordGroup(
    record?: Partial<AttendanceMarkPayload>,
  ): AttendanceRecordFormGroup {
    return this.formBuilder.group({
      studentId: this.formBuilder.control(record?.studentId ?? '', [
        Validators.required,
        Validators.maxLength(26),
      ]),
      status: this.formBuilder.control<AttendanceRecordStatus>(
        record?.status ?? 'PRESENT',
        Validators.required,
      ),
      reason: this.formBuilder.control(record?.reason ?? '', [
        Validators.maxLength(500),
      ]),
    });
  }
}

function buildRecordsSignature(
  sessionId: string | null,
  records: readonly AttendanceRecordEntry[],
): string {
  if (!sessionId) {
    return 'no-session';
  }

  if (records.length === 0) {
    return `${sessionId}:empty`;
  }

  return `${sessionId}:${records
    .map((record) => `${record.id}:${record.studentId}:${record.status}:${record.reason ?? ''}`)
    .join('|')}`;
}

function normalizeText(value: string | null | undefined): string | null {
  return typeof value === 'string' && value.trim() ? value.trim() : null;
}
