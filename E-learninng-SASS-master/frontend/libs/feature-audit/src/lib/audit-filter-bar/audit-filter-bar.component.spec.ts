import { TestBed } from '@angular/core/testing';
import { AuditSearchQuery } from '../audit.models';
import { AuditFilterBarComponent } from './audit-filter-bar.component';

describe('AuditFilterBarComponent', () => {
  beforeEach(async () => {
    await TestBed.configureTestingModule({
      imports: [AuditFilterBarComponent],
    }).compileComponents();
  });

  it('emits normalized operator filters including the explicit tenant filter', () => {
    const fixture = TestBed.createComponent(AuditFilterBarComponent);
    const emittedQueries: AuditSearchQuery[] = [];

    fixture.componentRef.setInput('query', {
      tenantId: null,
      actorId: null,
      action: null,
      entityType: null,
      entityId: null,
      correlationId: null,
      from: null,
      to: null,
      page: 0,
      size: 20,
    });
    fixture.componentRef.setInput('canFilterTenant', true);
    fixture.componentInstance.queryChanged.subscribe((query: AuditSearchQuery) =>
      emittedQueries.push(query),
    );
    fixture.detectChanges();

    setInputValue(fixture.nativeElement as HTMLElement, 'Tenant id', ' tenant-1 ');
    setInputValue(fixture.nativeElement as HTMLElement, 'Actor id', ' actor-1 ');
    setInputValue(
      fixture.nativeElement as HTMLElement,
      'Correlation id',
      ' corr-1 ',
    );
    clickButton(fixture.nativeElement as HTMLElement, 'Search audit logs');

    expect(emittedQueries[0]).toEqual({
      tenantId: 'tenant-1',
      actorId: 'actor-1',
      action: null,
      entityType: null,
      entityId: null,
      correlationId: 'corr-1',
      from: null,
      to: null,
      page: 0,
      size: 20,
    });
  });

  it('hides tenant input for school mode and clears back to defaults', () => {
    const fixture = TestBed.createComponent(AuditFilterBarComponent);
    const emittedQueries: AuditSearchQuery[] = [];

    fixture.componentRef.setInput('query', {
      tenantId: null,
      actorId: 'actor-1',
      action: 'PROFILE_UPDATED',
      entityType: null,
      entityId: null,
      correlationId: null,
      from: null,
      to: null,
      page: 2,
      size: 50,
    });
    fixture.componentRef.setInput('canFilterTenant', false);
    fixture.componentRef.setInput('lockedTenantId', 'tenant-session');
    fixture.componentInstance.queryChanged.subscribe((query: AuditSearchQuery) =>
      emittedQueries.push(query),
    );
    fixture.detectChanges();

    expect((fixture.nativeElement as HTMLElement).textContent).toContain(
      'Locked to tenant-session',
    );
    expect(findInputByLabel(fixture.nativeElement as HTMLElement, 'Tenant id')).toBeNull();

    clickButton(fixture.nativeElement as HTMLElement, 'Clear filters');

    expect(emittedQueries[0]).toEqual({
      tenantId: null,
      actorId: null,
      action: null,
      entityType: null,
      entityId: null,
      correlationId: null,
      from: null,
      to: null,
      page: 0,
      size: 50,
    });
  });

  it('maps local datetime filters back to audit instants while preserving the active page size', () => {
    const fixture = TestBed.createComponent(AuditFilterBarComponent);
    const emittedQueries: AuditSearchQuery[] = [];
    const fromValue = '2026-03-29T08:15';
    const toValue = '2026-03-29T10:45';

    fixture.componentRef.setInput('query', {
      tenantId: 'tenant-1',
      actorId: null,
      action: null,
      entityType: null,
      entityId: null,
      correlationId: null,
      from: null,
      to: null,
      page: 3,
      size: 75,
    });
    fixture.componentRef.setInput('canFilterTenant', true);
    fixture.componentInstance.queryChanged.subscribe((query: AuditSearchQuery) =>
      emittedQueries.push(query),
    );
    fixture.detectChanges();

    setInputValue(fixture.nativeElement as HTMLElement, 'From', fromValue);
    setInputValue(fixture.nativeElement as HTMLElement, 'To', toValue);
    clickButton(fixture.nativeElement as HTMLElement, 'Search audit logs');

    expect(emittedQueries[0]).toEqual(
      expect.objectContaining({
        from: new Date(fromValue).toISOString(),
        to: new Date(toValue).toISOString(),
        page: 0,
        size: 75,
      }),
    );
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
  const input = findInputByLabel(root, label) as HTMLInputElement | null;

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
