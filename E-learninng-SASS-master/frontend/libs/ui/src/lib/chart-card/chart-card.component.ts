import { Component, input, output } from '@angular/core';
import { DataEmptyStateComponent } from '../data-empty-state/data-empty-state.component';
import { DataErrorStateComponent } from '../data-error-state/data-error-state.component';
import { DataLoadingStateComponent } from '../data-loading-state/data-loading-state.component';
import { SurfacePanelComponent } from '../surface-panel/surface-panel.component';

export type ChartCardState = 'ready' | 'loading' | 'empty' | 'error';

@Component({
  selector: 'lib-chart-card',
  imports: [
    DataEmptyStateComponent,
    DataErrorStateComponent,
    DataLoadingStateComponent,
    SurfacePanelComponent,
  ],
  templateUrl: './chart-card.component.html',
  styleUrl: './chart-card.component.css',
})
export class ChartCardComponent {
  readonly eyebrow = input('');
  readonly title = input.required<string>();
  readonly summary = input('');
  readonly badge = input('');
  readonly state = input<ChartCardState>('ready');
  readonly stateMessage = input('');
  readonly emptyActionLabel = input('');
  readonly errorActionLabel = input('Retry');

  readonly emptyActionRequested = output<void>();
  readonly errorActionRequested = output<void>();

  protected requestEmptyAction(): void {
    this.emptyActionRequested.emit();
  }

  protected requestErrorAction(): void {
    this.errorActionRequested.emit();
  }
}
