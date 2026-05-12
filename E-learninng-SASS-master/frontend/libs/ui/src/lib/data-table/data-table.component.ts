import { NgClass, NgTemplateOutlet } from '@angular/common';
import {
  Component,
  contentChild,
  Directive,
  inject,
  input,
  TemplateRef,
} from '@angular/core';
import {
  StatusBadgeComponent,
  StatusBadgeSize,
  StatusBadgeTone,
} from '../status-badge/status-badge.component';

export type DataTableColumnAlign = 'start' | 'center' | 'end';
export type DataTableCellTone =
  | 'default'
  | 'muted'
  | 'accent'
  | 'success'
  | 'warning'
  | 'danger';
export type DataTableRowTone =
  | 'default'
  | 'accent'
  | 'success'
  | 'warning'
  | 'danger';

export interface DataTableColumn {
  id: string;
  label: string;
  align?: DataTableColumnAlign;
  width?: string;
}

export interface DataTableCellBadge {
  label: string;
  tone?: StatusBadgeTone;
  size?: StatusBadgeSize;
  dotVisible?: boolean;
}

export interface DataTableCell {
  value: string;
  detail?: string;
  tone?: DataTableCellTone;
  badge?: DataTableCellBadge;
  truncate?: boolean;
  mono?: boolean;
  ariaLabel?: string;
}

export interface DataTableRow<TContext = unknown> {
  id: string;
  cells: readonly DataTableCell[];
  context?: TContext;
  isSelected?: boolean;
  tone?: DataTableRowTone;
}

@Directive({
  selector: 'ng-template[libDataTableRowActions]',
})
export class DataTableRowActionsDirective<TContext = unknown> {
  readonly templateRef =
    inject<TemplateRef<{ $implicit: DataTableRow<TContext> }>>(TemplateRef);
}

@Component({
  selector: 'lib-data-table',
  imports: [NgClass, NgTemplateOutlet, StatusBadgeComponent],
  templateUrl: './data-table.component.html',
  styleUrl: './data-table.component.css',
})
export class DataTableComponent {
  readonly caption = input.required<string>();
  readonly columns = input.required<readonly DataTableColumn[]>();
  readonly rows = input.required<readonly DataTableRow[]>();
  readonly actionColumnLabel = input('Actions');
  readonly actionsAriaLabel = input('Row actions');

  readonly rowActions = contentChild(DataTableRowActionsDirective);

  protected hasActions(): boolean {
    return this.rowActions() !== undefined;
  }

  protected isHeaderColumn(index: number): boolean {
    return index === 0;
  }

  protected columnClass(column: DataTableColumn): string {
    return `align-${column.align ?? 'start'}`;
  }

  protected rowClass(row: DataTableRow): string[] {
    return [
      `row-tone-${row.tone ?? 'default'}`,
      ...(row.isSelected ? ['is-selected'] : []),
    ];
  }

  protected cellValueClasses(cell: DataTableCell): string[] {
    return [
      `tone-${cell.tone ?? 'default'}`,
      ...(cell.truncate ? ['is-truncated'] : []),
      ...(cell.mono ? ['is-mono'] : []),
    ];
  }
}
