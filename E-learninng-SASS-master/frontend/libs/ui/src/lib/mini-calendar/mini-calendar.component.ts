import { NgClass } from '@angular/common';
import { Component, computed, input, output } from '@angular/core';
import { StatusBadgeTone } from '../status-badge/status-badge.component';

export interface MiniCalendarEntry {
  date: string;
  label?: string;
  tone?: StatusBadgeTone;
}

interface CalendarDayCell {
  isoDate: string;
  dayOfMonth: number;
  inVisibleMonth: boolean;
  isToday: boolean;
  isSelected: boolean;
  entry: MiniCalendarEntry | null;
}

@Component({
  selector: 'lib-mini-calendar',
  imports: [NgClass],
  templateUrl: './mini-calendar.component.html',
  styleUrl: './mini-calendar.component.css',
})
export class MiniCalendarComponent {
  readonly title = input('Calendar');
  readonly visibleMonth = input<string | Date | null>(null);
  readonly entries = input<readonly MiniCalendarEntry[]>([]);
  readonly selectedDate = input<string | null>(null);
  readonly weekStartsOnMonday = input(true);

  readonly dateSelected = output<string>();

  protected readonly weekdayLabels = computed(() =>
    this.weekStartsOnMonday()
      ? ['Mon', 'Tue', 'Wed', 'Thu', 'Fri', 'Sat', 'Sun']
      : ['Sun', 'Mon', 'Tue', 'Wed', 'Thu', 'Fri', 'Sat'],
  );
  protected readonly monthLabel = computed(() => {
    const visibleMonth = normalizeVisibleMonth(this.visibleMonth());

    return new Intl.DateTimeFormat('en-US', {
      month: 'long',
      year: 'numeric',
    }).format(visibleMonth);
  });
  protected readonly dayCells = computed(() =>
    buildDayCells(
      normalizeVisibleMonth(this.visibleMonth()),
      this.entries(),
      this.selectedDate(),
      this.weekStartsOnMonday(),
    ),
  );

  protected selectDate(isoDate: string): void {
    this.dateSelected.emit(isoDate);
  }
}

function normalizeVisibleMonth(value: string | Date | null): Date {
  if (value instanceof Date && !Number.isNaN(value.getTime())) {
    return new Date(Date.UTC(value.getFullYear(), value.getMonth(), 1));
  }

  if (typeof value === 'string' && value.trim()) {
    const parsedDate = new Date(value);

    if (!Number.isNaN(parsedDate.getTime())) {
      return new Date(Date.UTC(parsedDate.getFullYear(), parsedDate.getMonth(), 1));
    }
  }

  const now = new Date();
  return new Date(Date.UTC(now.getFullYear(), now.getMonth(), 1));
}

function buildDayCells(
  visibleMonth: Date,
  entries: readonly MiniCalendarEntry[],
  selectedDate: string | null,
  weekStartsOnMonday: boolean,
): readonly CalendarDayCell[] {
  const firstDayOfMonth = new Date(
    Date.UTC(visibleMonth.getUTCFullYear(), visibleMonth.getUTCMonth(), 1),
  );
  const weekdayIndex = firstDayOfMonth.getUTCDay();
  const offset = weekStartsOnMonday ? (weekdayIndex + 6) % 7 : weekdayIndex;
  const firstVisibleDate = new Date(firstDayOfMonth);
  firstVisibleDate.setUTCDate(firstVisibleDate.getUTCDate() - offset);
  const todayIso = toIsoDate(new Date());
  const entryMap = new Map(entries.map((entry) => [entry.date, entry]));

  return Array.from({ length: 42 }, (_, index) => {
    const currentDate = new Date(firstVisibleDate);
    currentDate.setUTCDate(firstVisibleDate.getUTCDate() + index);

    const isoDate = toIsoDate(currentDate);

    return {
      isoDate,
      dayOfMonth: currentDate.getUTCDate(),
      inVisibleMonth: currentDate.getUTCMonth() === visibleMonth.getUTCMonth(),
      isToday: isoDate === todayIso,
      isSelected: isoDate === selectedDate,
      entry: entryMap.get(isoDate) ?? null,
    };
  });
}

function toIsoDate(value: Date): string {
  const year = value.getUTCFullYear();
  const month = `${value.getUTCMonth() + 1}`.padStart(2, '0');
  const day = `${value.getUTCDate()}`.padStart(2, '0');

  return `${year}-${month}-${day}`;
}
