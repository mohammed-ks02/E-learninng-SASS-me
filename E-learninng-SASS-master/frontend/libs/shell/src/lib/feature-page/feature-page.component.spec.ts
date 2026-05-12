import { TestBed } from '@angular/core/testing';
import { ActivatedRoute } from '@angular/router';
import { of } from 'rxjs';
import { FeaturePageComponent } from './feature-page.component';

describe('FeaturePageComponent', () => {
  it('renders the placeholder page data from the route', async () => {
    await TestBed.configureTestingModule({
      imports: [FeaturePageComponent],
      providers: [
        {
          provide: ActivatedRoute,
          useValue: {
            data: of({
              page: {
                eyebrow: 'school-web / workspace',
                title: 'Overview',
                summary: 'Shared landing route.',
                service: 'gateway',
                rolesLabel: 'SCHOOL_ADMIN',
                metrics: [
                  {
                    label: 'Routes',
                    value: '1',
                    note: 'Single route in this test',
                  },
                ],
                panels: [
                  {
                    title: 'Frontend placeholder',
                    body: 'Reserved for future features.',
                    bullets: ['No mock payloads'],
                    badge: 'route ready',
                  },
                ],
              },
            }),
          },
        },
      ],
    }).compileComponents();

    const fixture = TestBed.createComponent(FeaturePageComponent);
    fixture.detectChanges();

    expect(fixture.nativeElement.textContent).toContain('Overview');
    expect(fixture.nativeElement.textContent).toContain('Frontend placeholder');
  });
});
