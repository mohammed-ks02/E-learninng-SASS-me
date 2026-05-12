import { TestBed } from '@angular/core/testing';
import { provideRouter } from '@angular/router';
import { provideAuthSession } from '@frontend/auth';
import { createTestJwt } from '@frontend/shared-utils';
import { App } from './app';
import { appRoutes } from './app.routes';

describe('App', () => {
  beforeEach(async () => {
    await TestBed.configureTestingModule({
      imports: [App],
      providers: [
        provideAuthSession({
          appId: 'school',
          accessTokenResolver: () =>
            createTestJwt({
              sub: 'school-admin',
              tenant_id: '01ARZ3NDEKTSV4RRFFQ69G5FAV',
              realm_access: {
                roles: ['SCHOOL_ADMIN'],
              },
            }),
          tenantIdResolver: () => '01ARZ3NDEKTSV4RRFFQ69G5FAV',
        }),
        provideRouter(appRoutes),
      ],
    }).compileComponents();
  });

  it('renders the school shell and route navigation', async () => {
    const fixture = TestBed.createComponent(App);
    await fixture.whenStable();
    const compiled = fixture.nativeElement as HTMLElement;

    expect(compiled.textContent).toContain('School Backoffice');
    expect(compiled.textContent).toContain('Academic structure');
  });
});
