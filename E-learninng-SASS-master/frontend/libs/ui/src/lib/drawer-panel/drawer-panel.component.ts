import { Component, output, input } from '@angular/core';

export type DrawerPanelSize = 'narrow' | 'medium' | 'wide';

@Component({
  selector: 'lib-drawer-panel',
  imports: [],
  templateUrl: './drawer-panel.component.html',
  styleUrl: './drawer-panel.component.css',
})
export class DrawerPanelComponent {
  readonly open = input(false);
  readonly eyebrow = input('Detail panel');
  readonly title = input.required<string>();
  readonly summary = input('');
  readonly size = input<DrawerPanelSize>('medium');
  readonly closeLabel = input('Close panel');
  readonly closed = output<void>();

  protected requestClose(): void {
    this.closed.emit();
  }
}
