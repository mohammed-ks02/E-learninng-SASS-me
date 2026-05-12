import { Component, effect, inject, output } from '@angular/core';
import {
  NonNullableFormBuilder,
  ReactiveFormsModule,
} from '@angular/forms';
import {
  PaginationControlsComponent,
  PanelStateNoticeComponent,
  SurfacePanelComponent,
} from '@frontend/ui';
import { AttendanceFacade } from '../attendance.facade';
import { AttendanceSessionRecord } from '../attendance.models';
import { AttendanceSessionStatusBadgeComponent } from '../attendance-session-status-badge/attendance-session-status-badge.component';
import {
  DEFAULT_ATTENDANCE_QUERY,
  compactId,
  formatDate,
  formatDateTime,
  normalizeAttendanceDate,
  normalizeAttendanceQueryText,
  sessionTimeRange,
} from '../attendance.utils';

@Component({
  selector: 'lib-attendance-session-list-page',
  imports: [
    AttendanceSessionStatusBadgeComponent,
    PaginationControlsComponent,
    PanelStateNoticeComponent,
    ReactiveFormsModule,
    SurfacePanelComponent,
  ],
  templateUrl: './attendance-session-list-page.component.html',
  styleUrl: './attendance-session-list-page.component.css',
})
export class AttendanceSessionListPageComponent {
  private readonly facade = inject(AttendanceFacade);
  private readonly formBuilder = inject(NonNullableFormBuilder);

  readonly createRequested = output<void>();
  readonly markRequested = output<AttendanceSessionRecord>();
  readonly recordsRequested = output<AttendanceSessionRecord>();
  readonly vm = this.facade.vm;

  protected readonly filterForm = this.formBuilder.group({
    classGroupId: this.formBuilder.control(''),
    sessionDate: this.formBuilder.control(''),
  });
  protected readonly compactId = compactId;

  constructor() {
    effect(() => {
      const query = this.vm().query;

      this.filterForm.patchValue(
        {
          classGroupId: query.classGroupId ?? '',
          sessionDate: query.sessionDate ?? '',
        },
        {
          emitEvent: false,
        },
      );
    });
  }

  protected openCreate(): void {
    this.createRequested.emit();
  }

  protected applyFilters(): void {
    this.facade.setQuery({
      ...this.vm().query,
      classGroupId: normalizeAttendanceQueryText(
        this.filterForm.controls.classGroupId.getRawValue(),
      ),
      sessionDate: normalizeAttendanceDate(
        this.filterForm.controls.sessionDate.getRawValue(),
      ),
      page: 0,
    });
  }

  protected resetFilters(): void {
    this.filterForm.reset({
      classGroupId: '',
      sessionDate: '',
    });
    this.facade.setQuery(DEFAULT_ATTENDANCE_QUERY);
  }

  protected requestPage(page: number): void {
    this.facade.setQuery({
      ...this.vm().query,
      page,
    });
  }

  protected openMark(session: AttendanceSessionRecord): void {
    this.markRequested.emit(session);
  }

  protected openRecords(session: AttendanceSessionRecord): void {
    this.recordsRequested.emit(session);
  }

  protected showMarkAction(session: AttendanceSessionRecord): boolean {
    return (
      this.vm().hasTeacherRole &&
      this.vm().actorId === session.teacherId &&
      session.status === 'OPEN'
    );
  }

  protected noticeTitle(): string {
    switch (this.vm().sessionsState.status) {
      case 'loading':
        return this.vm().sessionsState.page?.content?.length
          ? 'Refreshing sessions'
          : 'Loading sessions';
      case 'idle':
        return 'Session required';
      case 'empty':
        return 'No attendance sessions found';
      case 'error':
        return 'Attendance history unavailable';
      default:
        return '';
    }
  }

  protected noticeTone(): 'neutral' | 'accent' | 'danger' {
    switch (this.vm().sessionsState.status) {
      case 'loading':
      case 'idle':
        return 'accent';
      case 'error':
        return 'danger';
      default:
        return 'neutral';
    }
  }

  protected teacherLabel(session: AttendanceSessionRecord): string {
    return compactId(session.teacherId);
  }

  protected classLabel(session: AttendanceSessionRecord): string {
    return compactId(session.classGroupId);
  }

  protected subjectLabel(session: AttendanceSessionRecord): string {
    return session.subjectId ? compactId(session.subjectId) : 'No subject';
  }

  protected sessionDateLabel(session: AttendanceSessionRecord): string {
    return formatDate(session.sessionDate);
  }

  protected createdAtLabel(session: AttendanceSessionRecord): string {
    return formatDateTime(session.createdAt);
  }

  protected timeRange(session: AttendanceSessionRecord): string {
    return sessionTimeRange(session);
  }
}
