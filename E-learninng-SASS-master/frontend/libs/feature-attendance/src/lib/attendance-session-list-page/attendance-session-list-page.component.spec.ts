import { signal } from '@angular/core';
import { TestBed } from '@angular/core/testing';
import { createTestApiPageResult } from '@frontend/shared-utils';
import { AttendanceFacade } from '../attendance.facade';
import { AttendanceSessionRecord, AttendanceVm } from '../attendance.models';
import { DEFAULT_ATTENDANCE_QUERY } from '../attendance.utils';
import { AttendanceSessionListPageComponent } from './attendance-session-list-page.component';

describe('AttendanceSessionListPageComponent', () => {
  const setQuery = jest.fn();
  const vm = signal<AttendanceVm>(createVm());

  beforeEach(async () => {
    setQuery.mockReset();
    vm.set(createVm());

    await TestBed.configureTestingModule({
      imports: [AttendanceSessionListPageComponent],
      providers: [
        {
          provide: AttendanceFacade,
          useValue: {
            vm,
            setQuery,
          },
        },
      ],
    }).compileComponents();
  });

  it('normalizes filters and resets pagination when the teacher applies a new attendance query', () => {
    const fixture = TestBed.createComponent(AttendanceSessionListPageComponent);
    fixture.detectChanges();

    setInputValue(fixture.nativeElement as HTMLElement, 'Class group ID', ' class-2 ');
    setInputValue(fixture.nativeElement as HTMLElement, 'Session date', '2026-03-30');
    clickButton(fixture.nativeElement as HTMLElement, 'Apply filters');

    expect(setQuery).toHaveBeenCalledWith({
      classGroupId: 'class-2',
      sessionDate: '2026-03-30',
      page: 0,
      size: 10,
    });
  });

  it('shows teacher-only mark actions and emits create, mark, and records events', () => {
    const fixture = TestBed.createComponent(AttendanceSessionListPageComponent);
    const createEvents: number[] = [];
    const markEvents: string[] = [];
    const recordsEvents: string[] = [];

    fixture.componentInstance.createRequested.subscribe(() => createEvents.push(1));
    fixture.componentInstance.markRequested.subscribe((session: AttendanceSessionRecord) =>
      markEvents.push(session.id),
    );
    fixture.componentInstance.recordsRequested.subscribe((session: AttendanceSessionRecord) =>
      recordsEvents.push(session.id),
    );
    fixture.detectChanges();

    clickButton(fixture.nativeElement as HTMLElement, 'Create session');
    clickButton(fixture.nativeElement as HTMLElement, 'Mark');
    clickButton(fixture.nativeElement as HTMLElement, 'Records');

    expect(createEvents).toHaveLength(1);
    expect(markEvents).toEqual(['session-1']);
    expect(recordsEvents).toEqual(['session-1']);

    vm.update((currentVm) => {
      const existingSession = currentVm.sessionsState.page?.content[0];

      if (!existingSession) {
        return currentVm;
      }

      return {
        ...currentVm,
        actorId: 'teacher-2',
        selectedSession: null,
        canManageSelectedSession: false,
        canMarkSession: false,
        sessionsState: {
          ...currentVm.sessionsState,
          page: createTestApiPageResult([
            {
              ...existingSession,
              teacherId: 'teacher-1',
            },
          ]),
        },
      };
    });
    fixture.detectChanges();

    expect(findButton(fixture.nativeElement as HTMLElement, 'Mark')).toBeUndefined();
  });
});

function createVm(): AttendanceVm {
  return {
    tenantLabel: 'Tenant 01ARZ3...5FAV',
    readinessLabel: 'Live SIS attendance',
    lastUpdatedLabel: 'Updated Mar 29, 08:00 AM',
    roleLabel: 'TEACHER',
    actorLabel: 'teacher-1',
    actorId: 'teacher-1',
    query: DEFAULT_ATTENDANCE_QUERY,
    selectedSessionId: null,
    selectedSession: null,
    selectedStudentId: null,
    sessionsState: {
      status: 'ready',
      page: createTestApiPageResult([
        {
          id: 'session-1',
          tenantId: 'tenant-1',
          classGroupId: 'class-1',
          subjectId: 'subject-1',
          teacherId: 'teacher-1',
          sessionDate: '2026-03-29',
          startTime: '08:00',
          endTime: '09:00',
          status: 'OPEN',
          createdAt: '2026-03-29T08:00:00Z',
        },
      ]),
      message: '',
    },
    sessionRecordsState: {
      status: 'idle',
      page: null,
      message: '',
    },
    studentSummaryState: {
      status: 'idle',
      data: null,
      message: '',
    },
    createState: {
      status: 'idle',
      message: '',
    },
    markState: {
      status: 'idle',
      message: '',
    },
    closeState: {
      status: 'idle',
      message: '',
    },
    actionNotice: '',
    hasTeacherRole: true,
    canCreateSession: true,
    canManageSelectedSession: false,
    canMarkSession: false,
    canCloseSession: false,
    canReadSummary: true,
  };
}

function clickButton(root: HTMLElement, label: string): void {
  const button = findButton(root, label);

  expect(button).toBeDefined();
  button?.click();
}

function findButton(
  root: HTMLElement,
  label: string,
): HTMLButtonElement | undefined {
  return Array.from(root.querySelectorAll('button')).find(
    (candidate) => candidate.textContent?.trim() === label,
  ) as HTMLButtonElement | undefined;
}

function setInputValue(root: HTMLElement, label: string, value: string): void {
  const input = findInputByLabel(root, label);

  expect(input).not.toBeNull();
  if (!input) {
    throw new Error(`Expected input ${label} to exist.`);
  }

  input.value = value;
  input.dispatchEvent(new Event('input'));
}

function findInputByLabel(root: HTMLElement, label: string): HTMLInputElement | null {
  const field = Array.from(root.querySelectorAll('label')).find((candidate) =>
    candidate.textContent?.includes(label),
  );

  return (field?.querySelector('input') as HTMLInputElement | null) ?? null;
}
