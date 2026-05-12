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
          appId: 'operator',
          accessTokenResolver: () =>
            createTestJwt({
              sub: 'super-admin',
              realm_access: {
                roles: ['SUPER_ADMIN'],
              },
            }),
          tenantIdResolver: () => null,
        }),
        provideRouter(appRoutes),
      ],
    }).compileComponents();
  });

  it('renders the operator shell and route navigation', async () => {
    const fixture = TestBed.createComponent(App);
    await fixture.whenStable();
    const compiled = fixture.nativeElement as HTMLElement;

    expect(compiled.textContent).toContain('Operator Backoffice');
    expect(compiled.textContent).toContain('Tenant provisioning');
  });
});
