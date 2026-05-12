import { ComponentFixture, TestBed } from '@angular/core/testing';
import { provideRouter } from '@angular/router';
import { DashboardAttendanceWidgetComponent } from './dashboard-attendance-widget.component';

describe('DashboardAttendanceWidgetComponent', () => {
  let fixture: ComponentFixture<DashboardAttendanceWidgetComponent>;

  beforeEach(async () => {
    await TestBed.configureTestingModule({
      imports: [DashboardAttendanceWidgetComponent],
      providers: [provideRouter([])],
    }).compileComponents();

    fixture = TestBed.createComponent(DashboardAttendanceWidgetComponent);
  });

  it('renders attendance sessions when ready', () => {
    fixture.componentRef.setInput('title', 'Attendance coverage');
    fixture.componentRef.setInput('state', {
      status: 'ready',
      message: '',
      data: {
        summary: '2 sessions scheduled.',
        sessionsCountLabel: '2 today',
        coverageLabel: '1 still open',
        items: [
          {
            id: 's-1',
            title: 'Class 01ABCD',
            schedule: 'Mar 29 - 08:00 AM to 09:00 AM',
            meta: 'Subject 01SUBJ - Teacher 01TEAC',
            badge: 'Open',
            tone: 'warning',
            routePath: 'attendance',
          },
        ],
      },
    });
    fixture.detectChanges();

    expect(fixture.nativeElement.textContent).toContain('Attendance coverage');
    expect(fixture.nativeElement.textContent).toContain('2 today');
    expect(fixture.nativeElement.textContent).toContain('Class 01ABCD');
  });
});
