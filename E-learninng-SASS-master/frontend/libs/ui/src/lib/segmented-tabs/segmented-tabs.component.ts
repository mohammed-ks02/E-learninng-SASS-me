import { Component, input, output } from '@angular/core';

export interface SegmentedTabItem {
  id: string;
  label: string;
  badge?: string;
  description?: string;
  disabled?: boolean;
}

@Component({
  selector: 'lib-segmented-tabs',
  imports: [],
  templateUrl: './segmented-tabs.component.html',
  styleUrl: './segmented-tabs.component.css',
})
export class SegmentedTabsComponent {
  readonly tabs = input.required<readonly SegmentedTabItem[]>();
  readonly activeId = input.required<string>();
  readonly tabChange = output<string>();

  protected selectTab(tabId: string, disabled?: boolean): void {
    if (disabled || tabId === this.activeId()) {
      return;
    }

    this.tabChange.emit(tabId);
  }
}
