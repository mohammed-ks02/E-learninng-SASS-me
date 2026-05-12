import { Component, input, output } from '@angular/core';
import { PanelStateNoticeComponent } from '../panel-state-notice/panel-state-notice.component';

@Component({
  selector: 'lib-data-error-state',
  imports: [PanelStateNoticeComponent],
  templateUrl: './data-error-state.component.html',
  styleUrl: './data-error-state.component.css',
})
export class DataErrorStateComponent {
  readonly title = input('Data unavailable');
  readonly body = input(
    'The current view could not be loaded from the backend service.',
  );
  readonly actionLabel = input('Retry');
  readonly actionRequested = output<void>();

  protected requestAction(): void {
    this.actionRequested.emit();
  }
}
