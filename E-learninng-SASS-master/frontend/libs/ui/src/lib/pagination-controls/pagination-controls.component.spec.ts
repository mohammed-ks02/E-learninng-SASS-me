import { TestBed } from '@angular/core/testing';
import { PaginationControlsComponent } from './pagination-controls.component';

describe('PaginationControlsComponent', () => {
  it('emits page changes for next and previous navigation', async () => {
    await TestBed.configureTestingModule({
      imports: [PaginationControlsComponent],
    }).compileComponents();

    const fixture = TestBed.createComponent(PaginationControlsComponent);
    const emittedPages: number[] = [];

    fixture.componentRef.setInput('page', 1);
    fixture.componentRef.setInput('size', 20);
    fixture.componentRef.setInput('totalElements', 80);
    fixture.componentRef.setInput('totalPages', 4);
    fixture.componentInstance.pageChange.subscribe((page) => emittedPages.push(page));
    fixture.detectChanges();

    clickButton(fixture.nativeElement as HTMLElement, 'Previous');
    clickButton(fixture.nativeElement as HTMLElement, 'Next');

    expect(emittedPages).toEqual([0, 2]);
    expect((fixture.nativeElement as HTMLElement).textContent).toContain(
      'Showing 21-40 of 80',
    );
  });

  it('prevents page changes when disabled or at the edge of the result set', async () => {
    await TestBed.configureTestingModule({
      imports: [PaginationControlsComponent],
    }).compileComponents();

    const fixture = TestBed.createComponent(PaginationControlsComponent);
    const emittedPages: number[] = [];

    fixture.componentRef.setInput('page', 0);
    fixture.componentRef.setInput('size', 20);
    fixture.componentRef.setInput('totalElements', 20);
    fixture.componentRef.setInput('totalPages', 1);
    fixture.componentRef.setInput('disabled', true);
    fixture.componentInstance.pageChange.subscribe((page) => emittedPages.push(page));
    fixture.detectChanges();

    clickButton(fixture.nativeElement as HTMLElement, 'Previous');
    clickButton(fixture.nativeElement as HTMLElement, 'Next');

    expect(emittedPages).toEqual([]);
  });
});

function clickButton(root: HTMLElement, label: string): void {
  const button = Array.from(root.querySelectorAll('button')).find(
    (candidate) => candidate.textContent?.trim() === label,
  ) as HTMLButtonElement | undefined;

  expect(button).toBeDefined();
  button?.click();
}
