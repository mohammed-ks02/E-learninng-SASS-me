import { signal } from '@angular/core';
import { ComponentFixture, TestBed } from '@angular/core/testing';
import { SchoolDashboardPageComponent } from './school-dashboard-page.component';
import { SchoolDashboardFacade } from '../school-dashboard.facade';

describe('SchoolDashboardPageComponent', () => {
  let fixture: ComponentFixture<SchoolDashboardPageComponent>;

  beforeEach(async () => {
    await TestBed.configureTestingModule({
      imports: [SchoolDashboardPageComponent],
    })
      .overrideComponent(SchoolDashboardPageComponent, {
        remove: {
          providers: [SchoolDashboardFacade],
        },
        add: {
          providers: [
            {
              provide: SchoolDashboardFacade,
              useValue: {
                vm: signal({
                  tenantLabel: 'Tenant 01TEN…7890',
                  periodLabel: 'Mar 1 to Mar 29',
                  lastUpdatedLabel: 'Updated Mar 29, 10:00 AM',
                  metrics: [
                    {
                      label: 'Tenant',
                      value: '01TEN…7890',
                      note: 'Active tenant context.',
                    },
                  ],
                  showAdmissions: true,
                  showAttendance: true,
                  showPayments: true,
                  showNotifications: true,
                  admissions: {
                    status: 'loading',
                    data: null,
                    message: 'Loading',
                  },
                  attendance: {
                    status: 'loading',
                    data: null,
                    message: 'Loading',
                  },
                  payments: {
                    status: 'loading',
                    data: null,
                    message: 'Loading',
                  },
                  notifications: {
                    status: 'loading',
                    data: null,
                    message: 'Loading',
                  },
                  operations: {
                    status: 'loading',
                    data: null,
                    message: 'Loading',
                  },
                }),
                reload: jest.fn(),
              },
            },
          ],
        },
      })
      .compileComponents();

    fixture = TestBed.createComponent(SchoolDashboardPageComponent);
    fixture.detectChanges();
  });

  it('renders the dashboard hero', () => {
    expect(fixture.nativeElement.textContent).toContain(
      'Tenant operations dashboard',
    );
    expect(fixture.nativeElement.textContent).toContain('Refresh dashboard');
  });
});
