import { Component, input } from '@angular/core';

@Component({
  selector: 'lib-filter-toolbar',
  imports: [],
  templateUrl: './filter-toolbar.component.html',
  styleUrl: './filter-toolbar.component.css',
})
export class FilterToolbarComponent {
  readonly eyebrow = input('');
  readonly title = input.required<string>();
  readonly summary = input('');
  readonly badge = input('');
  readonly ariaLabel = input('');
}
