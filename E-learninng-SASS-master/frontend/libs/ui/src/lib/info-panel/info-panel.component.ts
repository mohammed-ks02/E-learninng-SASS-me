import { Component, input } from '@angular/core';

@Component({
  selector: 'lib-info-panel',
  imports: [],
  templateUrl: './info-panel.component.html',
  styleUrl: './info-panel.component.css',
})
export class InfoPanelComponent {
  readonly title = input.required<string>();
  readonly body = input('');
  readonly bullets = input<readonly string[]>([]);
  readonly badge = input('');
}
