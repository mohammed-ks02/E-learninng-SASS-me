import { ComponentFixture, TestBed } from '@angular/core/testing';
import { provideRouter } from '@angular/router';
import { DashboardActivityWidgetComponent } from './dashboard-activity-widget.component';

describe('DashboardActivityWidgetComponent', () => {
  let fixture: ComponentFixture<DashboardActivityWidgetComponent>;

  beforeEach(async () => {
    await TestBed.configureTestingModule({
      imports: [DashboardActivityWidgetComponent],
      providers: [provideRouter([])],
    }).compileComponents();

    fixture = TestBed.createComponent(DashboardActivityWidgetComponent);
  });

  it('renders ready activity items', () => {
    fixture.componentRef.setInput('title', 'Recent admissions');
    fixture.componentRef.setInput('badge', 'SIS');
    fixture.componentRef.setInput('state', {
      status: 'ready',
      message: '',
      data: {
        summary: '2 recent admissions.',
        items: [
          {
            id: 'ad-1',
            title: 'Aya Diallo',
            subtitle: 'Submitted Mar 29',
            meta: 'Status Submitted',
            badge: 'Submitted',
            tone: 'warning',
            routePath: 'admissions',
          },
        ],
      },
    });
    fixture.detectChanges();

    expect(fixture.nativeElement.textContent).toContain('Recent admissions');
    expect(fixture.nativeElement.textContent).toContain('Aya Diallo');
    expect(fixture.nativeElement.textContent).toContain('Submitted');
  });

  it('renders error state copy', () => {
    fixture.componentRef.setInput('title', 'Notifications');
    fixture.componentRef.setInput('state', {
      status: 'error',
      message: 'The gateway is unreachable.',
      data: null,
    });
    fixture.detectChanges();

    expect(fixture.nativeElement.textContent).toContain('Widget unavailable');
    expect(fixture.nativeElement.textContent).toContain(
      'The gateway is unreachable.',
    );
  });
});
