import { TestBed } from '@angular/core/testing';
import { AuditSidePanelComponent } from './audit-side-panel.component';

describe('AuditSidePanelComponent', () => {
  it('renders payloads with contained JSON and emits panel actions', async () => {
    await TestBed.configureTestingModule({
      imports: [AuditSidePanelComponent],
    }).compileComponents();

    const fixture = TestBed.createComponent(AuditSidePanelComponent);
    let closeCount = 0;
    let primaryCount = 0;
    let secondaryCount = 0;

    fixture.componentRef.setInput('open', true);
    fixture.componentRef.setInput('title', 'Audit record');
    fixture.componentRef.setInput('summary', 'Admission approval correlation');
    fixture.componentRef.setInput('facts', [
      {
        label: 'Correlation',
        value: 'corr-123',
        mono: true,
      },
    ]);
    fixture.componentRef.setInput('payloads', [
      {
        title: 'After',
        value: {
          status: 'APPROVED',
          actor: 'direction',
          note: 'Reviewed and accepted',
          at: '2026-03-29T12:00:00Z',
        },
        collapsedLines: 2,
      },
    ]);
    fixture.componentRef.setInput('primaryActionLabel', 'Open timeline');
    fixture.componentRef.setInput('secondaryActionLabel', 'Close record');
    fixture.componentInstance.closed.subscribe(() => closeCount++);
    fixture.componentInstance.primaryActionRequested.subscribe(() => primaryCount++);
    fixture.componentInstance.secondaryActionRequested.subscribe(() => secondaryCount++);
    fixture.detectChanges();

    const root = fixture.nativeElement as HTMLElement;

    expect(root.textContent).toContain('Audit record');
    expect(root.textContent).toContain('Showing the first 2 lines');

    clickButton(root, 'Open timeline');
    clickButton(root, 'Close record');
    clickButton(root, 'Close');

    expect(primaryCount).toBe(1);
    expect(secondaryCount).toBe(1);
    expect(closeCount).toBe(1);
  });
});

function clickButton(root: HTMLElement, label: string): void {
  const button = Array.from(root.querySelectorAll('button')).find(
    (candidate) => candidate.textContent?.trim() === label,
  ) as HTMLButtonElement | undefined;

  expect(button).toBeDefined();
  button?.click();
}
