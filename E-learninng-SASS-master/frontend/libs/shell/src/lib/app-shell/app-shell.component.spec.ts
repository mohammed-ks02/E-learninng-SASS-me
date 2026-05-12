import { Component } from '@angular/core';
import { TestBed } from '@angular/core/testing';
import { provideRouter } from '@angular/router';
import { provideAuthSession } from '@frontend/auth';
import { ShellConfig } from '@frontend/shared-models';
import { AppShellComponent } from './app-shell.component';

@Component({
  standalone: true,
  template: '',
})
class DummyRouteComponent {}

function createJwt(payload: Record<string, unknown>): string {
  return [
    Buffer.from(JSON.stringify({ alg: 'none' })).toString('base64url'),
    Buffer.from(JSON.stringify(payload)).toString('base64url'),
    '',
  ].join('.');
}

const shellConfig: ShellConfig = {
  id: 'school',
  scope: 'tenant',
  logicalName: 'school-web',
  title: 'School Backoffice',
  summary: 'School-facing workspace.',
  audience: 'SCHOOL_ADMIN, DIRECTION',
  authRealm: 'school-saas',
  gateway: 'Gateway on localhost:8090',
  workspaceNote: 'Tenant isolation stays on the backend.',
  theme: {
    accent: '#0f766e',
    accentSoft: '#ccfbf1',
    accentStrong: '#134e4a',
    highlight: '#f59e0b',
    surface: '#f8fafc',
    ink: '#0f172a',
  },
  metrics: [
    {
      label: 'Routes',
      value: '3',
      note: 'Overview plus route placeholders',
    },
  ],
  navSections: [
    {
      title: 'Workspace',
      summary: 'Shared navigation.',
      items: [
        {
          label: 'Overview',
          path: 'overview',
          service: 'gateway',
          access: {
            appId: 'school',
            allowedRoles: ['SCHOOL_ADMIN', 'TEACHER'],
            requiresTenantContext: true,
            fallbackPath: 'overview',
          },
        },
        {
          label: 'Finance',
          path: 'finance',
          service: 'finance-service',
          access: {
            appId: 'school',
            allowedRoles: ['ACCOUNTING'],
            requiresTenantContext: true,
            fallbackPath: 'overview',
          },
        },
      ],
    },
  ],
};

describe('AppShellComponent', () => {
  it('renders the shell title and navigation', async () => {
    await TestBed.configureTestingModule({
      imports: [AppShellComponent],
      providers: [
        provideAuthSession({
          appId: 'school',
          accessTokenResolver: () =>
            createJwt({
              sub: 'teacher-user',
              tenant_id: '01ARZ3NDEKTSV4RRFFQ69G5FAV',
              realm_access: {
                roles: ['TEACHER'],
              },
            }),
          tenantIdResolver: () => '01ARZ3NDEKTSV4RRFFQ69G5FAV',
        }),
        provideRouter([{ path: 'overview', component: DummyRouteComponent }]),
      ],
    }).compileComponents();

    const fixture = TestBed.createComponent(AppShellComponent);
    fixture.componentRef.setInput('config', shellConfig);
    fixture.detectChanges();

    expect(fixture.nativeElement.textContent).toContain('School Backoffice');
    expect(fixture.nativeElement.textContent).toContain('Overview');
    expect(fixture.nativeElement.textContent).toContain('TEACHER');
    expect(fixture.nativeElement.textContent).not.toContain('Finance');
  });
});
