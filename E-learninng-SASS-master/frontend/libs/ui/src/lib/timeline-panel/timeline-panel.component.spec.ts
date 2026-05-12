import { Component } from '@angular/core';
import { TestBed } from '@angular/core/testing';
import {
  TimelinePanelComponent,
  TimelinePanelItem,
  TimelinePanelItemActionsDirective,
} from './timeline-panel.component';

@Component({
  imports: [
    TimelinePanelComponent,
    TimelinePanelItemActionsDirective,
  ],
  template: `
    <lib-timeline-panel
      title="Correlation timeline"
      summary="Ordered events for the selected request."
      [items]="items"
      [state]="state"
      emptyActionLabel="Reload"
      (itemSelected)="recordSelection($event)"
      (emptyActionRequested)="recordEmptyAction()"
    >
      <ng-template libTimelinePanelItemActions let-item>
        <button type="button" class="item-action" (click)="recordAction(item.id)">
          Inspect {{ item.id }}
        </button>
      </ng-template>
    </lib-timeline-panel>
  `,
})
class TimelinePanelHostComponent {
  readonly items: readonly TimelinePanelItem[] = [
    {
      id: 'audit-1',
      title: 'Request accepted',
      badges: [{ label: 'Created', tone: 'accent' }],
      clickable: true,
    },
  ];

  state: 'ready' | 'loading' | 'empty' | 'error' = 'ready';
  readonly selectedIds: string[] = [];
  readonly actionIds: string[] = [];
  emptyActions = 0;

  recordSelection(itemId: string): void {
    this.selectedIds.push(itemId);
  }

  recordAction(itemId: string): void {
    this.actionIds.push(itemId);
  }

  recordEmptyAction(): void {
    this.emptyActions += 1;
  }
}

describe('TimelinePanelComponent', () => {
  it('renders timeline items and projected row actions', async () => {
    await TestBed.configureTestingModule({
      imports: [TimelinePanelHostComponent],
    }).compileComponents();

    const fixture = TestBed.createComponent(TimelinePanelHostComponent);
    fixture.detectChanges();

    const root = fixture.nativeElement as HTMLElement;

    expect(root.textContent).toContain('Request accepted');
    expect(root.textContent).toContain('Inspect audit-1');

    (root.querySelector('.timeline-main') as HTMLButtonElement | null)?.click();
    clickButton(root, 'Inspect audit-1');

    expect(fixture.componentInstance.selectedIds).toEqual(['audit-1']);
    expect(fixture.componentInstance.actionIds).toEqual(['audit-1']);
  });

  it('emits the configured empty-state action', async () => {
    await TestBed.configureTestingModule({
      imports: [TimelinePanelHostComponent],
    }).compileComponents();

    const fixture = TestBed.createComponent(TimelinePanelHostComponent);
    fixture.componentInstance.state = 'empty';
    fixture.detectChanges();

    clickButton(fixture.nativeElement as HTMLElement, 'Reload');

    expect(fixture.componentInstance.emptyActions).toBe(1);
  });
});

function clickButton(root: HTMLElement, label: string): void {
  const button = Array.from(root.querySelectorAll('button')).find(
    (candidate) => candidate.textContent?.replace(/\s+/g, ' ').trim() === label,
  ) as HTMLButtonElement | undefined;

  expect(button).toBeDefined();
  button?.click();
}
