import { Component, input } from '@angular/core';

@Component({
  selector: 'lib-data-loading-state',
  imports: [],
  templateUrl: './data-loading-state.component.html',
  styleUrl: './data-loading-state.component.css',
})
export class DataLoadingStateComponent {
  readonly title = input('Loading data');
  readonly body = input(
    'The current view is syncing with the service and will render rows as soon as the response arrives.',
  );
}
