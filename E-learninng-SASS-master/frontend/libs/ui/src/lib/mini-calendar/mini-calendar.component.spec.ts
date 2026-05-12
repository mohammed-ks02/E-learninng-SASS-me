import { TestBed } from '@angular/core/testing';
import { MiniCalendarComponent } from './mini-calendar.component';

describe('MiniCalendarComponent', () => {
  it('renders the selected month and emits the clicked date', async () => {
    await TestBed.configureTestingModule({
      imports: [MiniCalendarComponent],
    }).compileComponents();

    const fixture = TestBed.createComponent(MiniCalendarComponent);
    let selectedDate = '';

    fixture.componentRef.setInput('title', 'Academic calendar');
    fixture.componentRef.setInput('visibleMonth', '2026-03-01');
    fixture.componentRef.setInput('selectedDate', '2026-03-05');
    fixture.componentRef.setInput('entries', [
      {
        date: '2026-03-05',
        label: 'Exam week',
        tone: 'warning',
      },
    ]);
    fixture.componentInstance.dateSelected.subscribe((value) => {
      selectedDate = value;
    });
    fixture.detectChanges();

    const root = fixture.nativeElement as HTMLElement;

    expect(root.textContent).toContain('March 2026');
    expect(root.querySelector('[aria-label="2026-03-05 Exam week"]')).not.toBeNull();
    expect(root.querySelector('.is-selected')).not.toBeNull();

    clickButton(root, '2026-03-05 Exam week');

    expect(selectedDate).toBe('2026-03-05');
  });
});

function clickButton(root: HTMLElement, ariaLabel: string): void {
  const button = Array.from(root.querySelectorAll('button')).find(
    (candidate) => candidate.getAttribute('aria-label') === ariaLabel,
  ) as HTMLButtonElement | undefined;

  expect(button).toBeDefined();
  button?.click();
}
