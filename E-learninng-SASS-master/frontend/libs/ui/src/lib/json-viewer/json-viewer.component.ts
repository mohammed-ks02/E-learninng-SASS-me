import { Component, computed, input, signal } from '@angular/core';

@Component({
  selector: 'lib-json-viewer',
  imports: [],
  templateUrl: './json-viewer.component.html',
  styleUrl: './json-viewer.component.css',
})
export class JsonViewerComponent {
  readonly title = input('JSON payload');
  readonly value = input<unknown>(null);
  readonly emptyLabel = input('No JSON payload captured for this audit record.');
  readonly collapsedLines = input(14);

  protected readonly expanded = signal(false);
  protected readonly formattedValue = computed(() =>
    formatJsonPayload(this.value()),
  );
  protected readonly lineCount = computed(
    () => this.formattedValue().split('\n').length,
  );
  protected readonly isCollapsible = computed(
    () => this.lineCount() > Math.max(1, this.collapsedLines()),
  );
  protected readonly displayValue = computed(() => {
    if (!this.isCollapsible() || this.expanded()) {
      return this.formattedValue();
    }

    return this.formattedValue()
      .split('\n')
      .slice(0, Math.max(1, this.collapsedLines()))
      .join('\n');
  });

  protected toggleExpanded(): void {
    this.expanded.update((currentValue) => !currentValue);
  }
}

function formatJsonPayload(value: unknown): string {
  if (value === null || value === undefined) {
    return '';
  }

  if (typeof value === 'string') {
    const trimmedValue = value.trim();

    if (!trimmedValue) {
      return '';
    }

    try {
      return JSON.stringify(JSON.parse(trimmedValue), null, 2);
    } catch {
      return trimmedValue;
    }
  }

  try {
    return JSON.stringify(value, null, 2) ?? '';
  } catch {
    return String(value);
  }
}
