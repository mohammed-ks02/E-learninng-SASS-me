import { TestBed } from '@angular/core/testing';
import { ActivityFeedComponent } from './activity-feed.component';

describe('ActivityFeedComponent', () => {
  it('renders items and emits selection for interactive rows only', async () => {
    await TestBed.configureTestingModule({
      imports: [ActivityFeedComponent],
    }).compileComponents();

    const fixture = TestBed.createComponent(ActivityFeedComponent);
    const selectedIds: string[] = [];

    fixture.componentRef.setInput('title', 'Recent activity');
    fixture.componentRef.setInput('items', [
      {
        id: 'evt-1',
        title: 'Admission reviewed',
        body: 'Candidate moved to approval.',
        clickable: true,
      },
      {
        id: 'evt-2',
        title: 'Payment posted',
        clickable: false,
      },
    ]);
    fixture.componentInstance.itemSelected.subscribe((value) => selectedIds.push(value));
    fixture.detectChanges();

    const root = fixture.nativeElement as HTMLElement;
    const buttons = root.querySelectorAll('.feed-item');

    expect(root.textContent).toContain('Admission reviewed');
    expect(buttons).toHaveLength(2);

    (buttons[0] as HTMLButtonElement).click();
    (buttons[1] as HTMLButtonElement).click();

    expect(selectedIds).toEqual(['evt-1']);
  });
});
