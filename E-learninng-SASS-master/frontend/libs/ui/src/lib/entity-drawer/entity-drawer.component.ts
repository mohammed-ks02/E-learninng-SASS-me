import { Component, input, output } from '@angular/core';
import {
  DrawerPanelComponent,
  DrawerPanelSize,
} from '../drawer-panel/drawer-panel.component';
import {
  StatusBadgeComponent,
  StatusBadgeTone,
} from '../status-badge/status-badge.component';

export interface EntityDrawerFact {
  label: string;
  value: string;
  mono?: boolean;
}

@Component({
  selector: 'lib-entity-drawer',
  imports: [DrawerPanelComponent, StatusBadgeComponent],
  templateUrl: './entity-drawer.component.html',
  styleUrl: './entity-drawer.component.css',
})
export class EntityDrawerComponent {
  readonly open = input(false);
  readonly eyebrow = input('Entity detail');
  readonly title = input.required<string>();
  readonly summary = input('');
  readonly size = input<DrawerPanelSize>('wide');
  readonly closeLabel = input('Close detail panel');
  readonly facts = input<readonly EntityDrawerFact[]>([]);
  readonly statusLabel = input('');
  readonly statusTone = input<StatusBadgeTone>('neutral');

  readonly closed = output<void>();

  protected requestClose(): void {
    this.closed.emit();
  }
}
