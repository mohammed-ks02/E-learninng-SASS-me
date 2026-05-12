import { NgClass, NgTemplateOutlet } from '@angular/common';
import {
  Component,
  contentChild,
  Directive,
  inject,
  input,
  output,
  TemplateRef,
} from '@angular/core';
import { DataEmptyStateComponent } from '../data-empty-state/data-empty-state.component';
import { DataErrorStateComponent } from '../data-error-state/data-error-state.component';
import { DataLoadingStateComponent } from '../data-loading-state/data-loading-state.component';
import {
  StatusBadgeComponent,
  StatusBadgeTone,
} from '../status-badge/status-badge.component';
import { SurfacePanelComponent } from '../surface-panel/surface-panel.component';

export type TimelinePanelState = 'ready' | 'loading' | 'empty' | 'error';

export interface TimelinePanelBadge {
  label: string;
  tone?: StatusBadgeTone;
}

export interface TimelinePanelItem<TContext = unknown> {
  id: string;
  title: string;
  body?: string;
  meta?: string;
  timestamp?: string;
  tone?: 'default' | 'accent' | 'success' | 'warning' | 'danger';
  badges?: readonly TimelinePanelBadge[];
  context?: TContext;
  clickable?: boolean;
}

@Directive({
  selector: 'ng-template[libTimelinePanelItemActions]',
})
export class TimelinePanelItemActionsDirective<TContext = unknown> {
  readonly templateRef =
    inject<TemplateRef<{ $implicit: TimelinePanelItem<TContext> }>>(TemplateRef);
}

@Component({
  selector: 'lib-timeline-panel',
  imports: [
    DataEmptyStateComponent,
    DataErrorStateComponent,
    DataLoadingStateComponent,
    NgClass,
    NgTemplateOutlet,
    StatusBadgeComponent,
    SurfacePanelComponent,
  ],
  templateUrl: './timeline-panel.component.html',
  styleUrl: './timeline-panel.component.css',
})
export class TimelinePanelComponent {
  readonly eyebrow = input('');
  readonly title = input.required<string>();
  readonly summary = input('');
  readonly badge = input('');
  readonly items = input<readonly TimelinePanelItem[]>([]);
  readonly state = input<TimelinePanelState>('ready');
  readonly stateMessage = input('');
  readonly emptyActionLabel = input('');
  readonly errorActionLabel = input('Retry');

  readonly itemSelected = output<string>();
  readonly emptyActionRequested = output<void>();
  readonly errorActionRequested = output<void>();

  readonly itemActions = contentChild(TimelinePanelItemActionsDirective);

  protected requestItem(item: TimelinePanelItem): void {
    if (!item.clickable) {
      return;
    }

    this.itemSelected.emit(item.id);
  }

  protected requestEmptyAction(): void {
    this.emptyActionRequested.emit();
  }

  protected requestErrorAction(): void {
    this.errorActionRequested.emit();
  }
}
