import { Component, input, output } from '@angular/core';

@Component({
  selector: 'lib-pagination-controls',
  imports: [],
  templateUrl: './pagination-controls.component.html',
  styleUrl: './pagination-controls.component.css',
})
export class PaginationControlsComponent {
  readonly page = input(0);
  readonly size = input(0);
  readonly totalElements = input(0);
  readonly totalPages = input(0);
  readonly disabled = input(false);
  readonly ariaLabel = input('Pagination');
  readonly pageChange = output<number>();

  protected previousPage(): void {
    if (this.disabled() || this.page() <= 0) {
      return;
    }

    this.pageChange.emit(this.page() - 1);
  }

  protected nextPage(): void {
    if (this.disabled() || this.page() + 1 >= this.maxPageCount()) {
      return;
    }

    this.pageChange.emit(this.page() + 1);
  }

  protected rangeStart(): number {
    if (this.totalElements() === 0) {
      return 0;
    }

    return this.page() * this.size() + 1;
  }

  protected rangeEnd(): number {
    return Math.min(this.totalElements(), (this.page() + 1) * this.size());
  }

  protected maxPageCount(): number {
    return Math.max(this.totalPages(), 1);
  }
}
