import { Component, input, output } from '@angular/core';
import { PanelStateNoticeComponent } from '../panel-state-notice/panel-state-notice.component';

@Component({
  selector: 'lib-data-empty-state',
  imports: [PanelStateNoticeComponent],
  templateUrl: './data-empty-state.component.html',
  styleUrl: './data-empty-state.component.css',
})
export class DataEmptyStateComponent {
  readonly title = input('Nothing to display');
  readonly body = input(
    'The current filter set did not return any records yet.',
  );
  readonly actionLabel = input('');
  readonly actionRequested = output<void>();

  protected requestAction(): void {
    this.actionRequested.emit();
  }
}
