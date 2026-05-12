import { Component, input } from '@angular/core';

@Component({
  selector: 'lib-surface-panel',
  imports: [],
  templateUrl: './surface-panel.component.html',
  styleUrl: './surface-panel.component.css',
})
export class SurfacePanelComponent {
  readonly eyebrow = input('');
  readonly title = input.required<string>();
  readonly summary = input('');
  readonly badge = input('');
}
