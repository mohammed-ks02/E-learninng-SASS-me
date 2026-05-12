import { Component } from '@angular/core';
import { TestBed } from '@angular/core/testing';
import { DataTableComponent, DataTableRow, DataTableRowActionsDirective } from './data-table.component';

@Component({
  imports: [DataTableComponent, DataTableRowActionsDirective],
  template: `
    <lib-data-table [caption]="'Admissions table'" [columns]="columns" [rows]="rows">
      <ng-template libDataTableRowActions let-row>
        <button type="button" class="row-action" (click)="openRow(row.id)">
          Open {{ row.id }}
        </button>
      </ng-template>
    </lib-data-table>
  `,
})
class DataTableHostComponent {
  readonly columns = [
    {
      id: 'candidate',
      label: 'Candidate',
    },
    {
      id: 'status',
      label: 'Status',
    },
  ];
  readonly rows: readonly DataTableRow[] = [
    {
      id: 'adm-1',
      isSelected: true,
      cells: [
        {
          value: 'Amina Diallo',
          detail: 'Submitted Mar 29',
        },
        {
          value: 'Review pending',
          badge: {
            label: 'Pending',
            tone: 'warning',
          },
        },
      ],
    },
  ];

  readonly openedRows: string[] = [];

  openRow(rowId: string): void {
    this.openedRows.push(rowId);
  }
}

describe('DataTableComponent', () => {
  it('renders row data with projected actions and status badges', async () => {
    await TestBed.configureTestingModule({
      imports: [DataTableHostComponent],
    }).compileComponents();

    const fixture = TestBed.createComponent(DataTableHostComponent);
    fixture.detectChanges();

    const root = fixture.nativeElement as HTMLElement;

    expect(root.textContent).toContain('Amina Diallo');
    expect(root.textContent).toContain('Pending');
    expect(root.querySelector('caption')?.textContent).toContain('Admissions table');

    clickButton(root, 'Open adm-1');

    expect(fixture.componentInstance.openedRows).toEqual(['adm-1']);
  });

  it('applies truncation, mono, aria, and row tone classes for enterprise table cells', async () => {
    await TestBed.configureTestingModule({
      imports: [DataTableComponent],
    }).compileComponents();

    const fixture = TestBed.createComponent(DataTableComponent);
    fixture.componentRef.setInput('caption', 'Audit table');
    fixture.componentRef.setInput('columns', [
      {
        id: 'entity',
        label: 'Entity',
      },
      {
        id: 'correlation',
        label: 'Correlation',
        align: 'end',
      },
    ]);
    fixture.componentRef.setInput('rows', [
      {
        id: 'audit-1',
        tone: 'warning',
        cells: [
          {
            value: 'Admission approval payload',
            truncate: true,
            ariaLabel: 'Admission approval payload full value',
          },
          {
            value: '01CORRELATION00000000000000',
            mono: true,
            tone: 'accent',
          },
        ],
      },
    ]);
    fixture.detectChanges();

    const root = fixture.nativeElement as HTMLElement;
    const cellValues = root.querySelectorAll('.cell-value');
    const dataRow = root.querySelector('tbody tr');

    expect(dataRow?.classList.contains('row-tone-warning')).toBe(true);
    expect(cellValues[0]?.classList.contains('is-truncated')).toBe(true);
    expect(cellValues[0]?.getAttribute('aria-label')).toBe(
      'Admission approval payload full value',
    );
    expect(cellValues[1]?.classList.contains('is-mono')).toBe(true);
    expect(cellValues[1]?.classList.contains('tone-accent')).toBe(true);
  });
});

function clickButton(root: HTMLElement, label: string): void {
  const button = Array.from(root.querySelectorAll('button')).find(
    (candidate) => candidate.textContent?.trim() === label,
  ) as HTMLButtonElement | undefined;

  expect(button).toBeDefined();
  button?.click();
}
