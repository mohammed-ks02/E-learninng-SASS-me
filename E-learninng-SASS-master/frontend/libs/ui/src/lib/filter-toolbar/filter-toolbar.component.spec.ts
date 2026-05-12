import { Component } from '@angular/core';
import { TestBed } from '@angular/core/testing';
import { FilterToolbarComponent } from './filter-toolbar.component';

@Component({
  imports: [FilterToolbarComponent],
  template: `
    <lib-filter-toolbar
      eyebrow="Admissions"
      title="Filter queue"
      summary="Filter and refine the current result set."
      badge="2 active"
    >
      <div libFilterToolbarMeta>12 rows returned</div>
      <div libFilterToolbarControls>status control</div>
      <div libFilterToolbarActions>reset action</div>
    </lib-filter-toolbar>
  `,
})
class FilterToolbarHostComponent {}

describe('FilterToolbarComponent', () => {
  it('renders the configured copy and projected toolbar areas', async () => {
    await TestBed.configureTestingModule({
      imports: [FilterToolbarHostComponent],
    }).compileComponents();

    const fixture = TestBed.createComponent(FilterToolbarHostComponent);
    fixture.detectChanges();

    expect(fixture.nativeElement.textContent).toContain('Filter queue');
    expect(fixture.nativeElement.textContent).toContain('12 rows returned');
    expect(fixture.nativeElement.textContent).toContain('status control');
    expect(fixture.nativeElement.textContent).toContain('reset action');
  });
});
