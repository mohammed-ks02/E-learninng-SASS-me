import { TestBed } from '@angular/core/testing';
import { CreateAttendanceSessionPayload } from '../attendance.models';
import { AttendanceSessionFormComponent } from './attendance-session-form.component';

describe('AttendanceSessionFormComponent', () => {
  beforeEach(async () => {
    await TestBed.configureTestingModule({
      imports: [AttendanceSessionFormComponent],
    }).compileComponents();
  });

  it('blocks invalid submissions and surfaces the time-range validation state', () => {
    const fixture = TestBed.createComponent(AttendanceSessionFormComponent);
    const submittedPayloads: CreateAttendanceSessionPayload[] = [];

    fixture.componentInstance.submitted.subscribe((payload: CreateAttendanceSessionPayload) =>
      submittedPayloads.push(payload),
    );
    fixture.detectChanges();

    setInputValue(fixture.nativeElement as HTMLElement, 'Class group ID', 'class-1');
    setInputValue(fixture.nativeElement as HTMLElement, 'Session date', '2026-03-29');
    setInputValue(fixture.nativeElement as HTMLElement, 'Start time', '10:00');
    setInputValue(fixture.nativeElement as HTMLElement, 'End time', '09:00');
    clickButton(fixture.nativeElement as HTMLElement, 'Create session');
    fixture.detectChanges();

    expect(submittedPayloads).toEqual([]);
    expect((fixture.nativeElement as HTMLElement).textContent).toContain(
      'End time must be on or after the start time.',
    );
  });

  it('emits a normalized payload and cancel events for valid teacher input', () => {
    const fixture = TestBed.createComponent(AttendanceSessionFormComponent);
    const submittedPayloads: CreateAttendanceSessionPayload[] = [];
    let cancelCount = 0;

    fixture.componentInstance.submitted.subscribe((payload: CreateAttendanceSessionPayload) =>
      submittedPayloads.push(payload),
    );
    fixture.componentInstance.cancelRequested.subscribe(() => {
      cancelCount += 1;
    });
    fixture.detectChanges();

    setInputValue(
      fixture.nativeElement as HTMLElement,
      'Class group ID',
      ' class-1 ',
    );
    setInputValue(
      fixture.nativeElement as HTMLElement,
      'Subject ID',
      ' subject-1 ',
    );
    setInputValue(fixture.nativeElement as HTMLElement, 'Session date', '2026-03-29');
    setInputValue(fixture.nativeElement as HTMLElement, 'Start time', '08:00');
    setInputValue(fixture.nativeElement as HTMLElement, 'End time', '09:00');
    clickButton(fixture.nativeElement as HTMLElement, 'Create session');
    clickButton(fixture.nativeElement as HTMLElement, 'Cancel');

    expect(submittedPayloads).toEqual([
      {
        classGroupId: 'class-1',
        subjectId: 'subject-1',
        sessionDate: '2026-03-29',
        startTime: '08:00',
        endTime: '09:00',
      },
    ]);
    expect(cancelCount).toBe(1);
  });
});

function clickButton(root: HTMLElement, label: string): void {
  const button = Array.from(root.querySelectorAll('button')).find(
    (candidate) => candidate.textContent?.trim() === label,
  ) as HTMLButtonElement | undefined;

  expect(button).toBeDefined();
  button?.click();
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
