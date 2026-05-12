import { Component } from '@angular/core';
import { TestBed } from '@angular/core/testing';
import { ChartCardComponent } from './chart-card.component';

@Component({
  imports: [ChartCardComponent],
  template: `
    <lib-chart-card
      title="Attendance distribution"
      summary="Current attendance shape across sessions."
      badge="Live"
      [state]="state"
      stateMessage="No data for this slice."
      emptyActionLabel="Refresh filters"
      errorActionLabel="Retry"
      (emptyActionRequested)="recordEmptyAction()"
      (errorActionRequested)="recordErrorAction()"
    >
      <div libChartCardMeta>Today</div>
      <div libChartCardVisual>Chart visual</div>
      <div libChartCardLegend>Present, absent</div>
      <div libChartCardFooter>Last synced now</div>
    </lib-chart-card>
  `,
})
class ChartCardHostComponent {
  state: 'ready' | 'loading' | 'empty' | 'error' = 'ready';
  emptyActions = 0;
  errorActions = 0;

  recordEmptyAction(): void {
    this.emptyActions += 1;
  }

  recordErrorAction(): void {
    this.errorActions += 1;
  }
}

describe('ChartCardComponent', () => {
  it('renders projected chart regions in the ready state', async () => {
    await TestBed.configureTestingModule({
      imports: [ChartCardHostComponent],
    }).compileComponents();

    const fixture = TestBed.createComponent(ChartCardHostComponent);
    fixture.detectChanges();

    expect(fixture.nativeElement.textContent).toContain('Chart visual');
    expect(fixture.nativeElement.textContent).toContain('Present, absent');
    expect(fixture.nativeElement.textContent).toContain('Last synced now');
  });

  it('emits retry events from the error state', async () => {
    await TestBed.configureTestingModule({
      imports: [ChartCardHostComponent],
    }).compileComponents();

    const fixture = TestBed.createComponent(ChartCardHostComponent);
    fixture.componentInstance.state = 'error';
    fixture.detectChanges();

    clickButton(fixture.nativeElement as HTMLElement, 'Retry');

    expect(fixture.componentInstance.errorActions).toBe(1);
  });
});

function clickButton(root: HTMLElement, label: string): void {
  const button = Array.from(root.querySelectorAll('button')).find(
    (candidate) => candidate.textContent?.trim() === label,
  ) as HTMLButtonElement | undefined;

  expect(button).toBeDefined();
  button?.click();
}
