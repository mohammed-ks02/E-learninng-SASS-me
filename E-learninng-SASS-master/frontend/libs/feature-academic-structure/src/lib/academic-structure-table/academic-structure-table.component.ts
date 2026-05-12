import { Component, input, output } from '@angular/core';
import { PanelStateNoticeComponent, PaginationControlsComponent, SurfacePanelComponent } from '@frontend/ui';
import {
  AcademicStructureTableColumn,
  AcademicStructureTableRow,
  PaginatedResourceState,
} from '../academic-structure.models';

@Component({
  selector: 'lib-academic-structure-table',
  imports: [
    PanelStateNoticeComponent,
    PaginationControlsComponent,
    SurfacePanelComponent,
  ],
  templateUrl: './academic-structure-table.component.html',
  styleUrl: './academic-structure-table.component.css',
})
export class AcademicStructureTableComponent {
  readonly eyebrow = input('');
  readonly title = input.required<string>();
  readonly summary = input('');
  readonly badge = input('');
  readonly columns = input.required<readonly AcademicStructureTableColumn[]>();
  readonly rows = input.required<readonly AcademicStructureTableRow[]>();
  readonly state = input.required<PaginatedResourceState<unknown>>();
  readonly emptyTitle = input('Nothing to show yet');
  readonly selectButtonLabel = input('Select');
  readonly selectedRowId = input<string | null>(null);
  readonly selectable = input(false);
  readonly rowSelected = output<string>();
  readonly pageChange = output<number>();

  protected selectRow(rowId: string): void {
    if (!this.selectable()) {
      return;
    }

    this.rowSelected.emit(rowId);
  }

  protected requestPage(page: number): void {
    this.pageChange.emit(page);
  }

  protected noticeTitle(): string {
    switch (this.state().status) {
      case 'loading':
        return this.rows().length > 0 ? 'Refreshing records' : 'Loading records';
      case 'idle':
        return 'Context required';
      case 'empty':
        return this.emptyTitle();
      case 'error':
        return 'Data unavailable';
      default:
        return '';
    }
  }

  protected noticeTone(): 'neutral' | 'accent' | 'danger' {
    switch (this.state().status) {
      case 'loading':
      case 'empty':
        return 'accent';
      case 'error':
        return 'danger';
      default:
        return 'neutral';
    }
  }
}
