import { isPlatformBrowser } from '@angular/common';
import { Component, PLATFORM_ID, effect, inject, signal } from '@angular/core';
import {
  NonNullableFormBuilder,
  ReactiveFormsModule,
} from '@angular/forms';
import {
  DrawerPanelComponent,
  PaginationControlsComponent,
  PanelStateNoticeComponent,
  SurfacePanelComponent,
} from '@frontend/ui';
import { LearningFacade } from '../learning.facade';
import {
  GenerateLearningReportCardPayload,
  LearningReportCardRecord,
} from '../learning.models';
import { LearningReportCardFormComponent } from '../learning-report-card-form/learning-report-card-form.component';
import { LearningReportCardStatusBadgeComponent } from '../learning-report-card-status-badge/learning-report-card-status-badge.component';
import {
  DEFAULT_LEARNING_REPORT_CARDS_QUERY,
  compactId,
  formatDateTime,
  formatScore,
  normalizeLearningQueryText,
} from '../learning.utils';

type ReportCardsDrawer = 'generate' | 'publish' | null;

@Component({
  selector: 'lib-learning-report-cards-page',
  imports: [
    DrawerPanelComponent,
    LearningReportCardFormComponent,
    LearningReportCardStatusBadgeComponent,
    PaginationControlsComponent,
    PanelStateNoticeComponent,
    ReactiveFormsModule,
    SurfacePanelComponent,
  ],
  templateUrl: './learning-report-cards-page.component.html',
  styleUrl: './learning-report-cards-page.component.css',
})
export class LearningReportCardsPageComponent {
  private readonly facade = inject(LearningFacade);
  private readonly formBuilder = inject(NonNullableFormBuilder);
  private readonly platformId = inject(PLATFORM_ID);
  private readonly browser = isPlatformBrowser(this.platformId);

  protected readonly activeDrawer = signal<ReportCardsDrawer>(null);
  protected readonly pendingPublishReportCard =
    signal<LearningReportCardRecord | null>(null);
  readonly vm = this.facade.vm;

  protected readonly filterForm = this.formBuilder.group({
    studentId: this.formBuilder.control(''),
  });
  protected readonly compactId = compactId;

  constructor() {
    effect(() => {
      this.filterForm.patchValue(
        {
          studentId: this.vm().reportCardsQuery.studentId ?? '',
        },
        {
          emitEvent: false,
        },
      );
    });
  }

  protected applyFilters(): void {
    this.facade.setReportCardsQuery({
      ...this.vm().reportCardsQuery,
      studentId: normalizeLearningQueryText(
        this.filterForm.controls.studentId.getRawValue(),
      ),
      page: 0,
    });
  }

  protected resetFilters(): void {
    this.filterForm.reset({
      studentId: '',
    });
    this.facade.setReportCardsQuery(DEFAULT_LEARNING_REPORT_CARDS_QUERY);
  }

  protected requestPage(page: number): void {
    this.facade.setReportCardsQuery({
      ...this.vm().reportCardsQuery,
      page,
    });
  }

  protected openGenerateDrawer(): void {
    if (!this.vm().canGenerateReportCards) {
      return;
    }

    this.facade.resetActionState('generateReportCard');
    this.activeDrawer.set('generate');
  }

  protected openPublishDrawer(reportCard: LearningReportCardRecord): void {
    if (!this.vm().canPublishReportCards || reportCard.published) {
      return;
    }

    this.pendingPublishReportCard.set(reportCard);
    this.facade.resetActionState('publishReportCard');
    this.activeDrawer.set('publish');
  }

  protected closeDrawer(): void {
    const activeDrawer = this.activeDrawer();

    if (activeDrawer === 'generate') {
      this.facade.resetActionState('generateReportCard');
    }

    if (activeDrawer === 'publish') {
      this.facade.resetActionState('publishReportCard');
    }

    this.pendingPublishReportCard.set(null);
    this.activeDrawer.set(null);
  }

  protected async generateReportCard(
    payload: GenerateLearningReportCardPayload,
  ): Promise<void> {
    if (await this.facade.generateReportCard(payload)) {
      this.closeDrawer();
    }
  }

  protected async publishReportCard(): Promise<void> {
    const reportCard = this.pendingPublishReportCard();

    if (!reportCard) {
      return;
    }

    if (await this.facade.publishReportCard(reportCard.id)) {
      this.closeDrawer();
    }
  }

  protected async openPdf(reportCardId: string): Promise<void> {
    const pdfAccess = await this.facade.resolveReportCardPdf(reportCardId);

    if (pdfAccess && this.browser) {
      window.open(pdfAccess.url, '_blank', 'noopener');
    }
  }

  protected noticeTitle(): string {
    switch (this.vm().reportCardsState.status) {
      case 'loading':
        return this.vm().reportCardsState.page?.content?.length
          ? 'Refreshing report cards'
          : 'Loading report cards';
      case 'idle':
        return 'Role access required';
      case 'empty':
        return 'No report cards found';
      case 'error':
        return 'Report-card queue unavailable';
      default:
        return '';
    }
  }

  protected noticeTone(): 'neutral' | 'accent' | 'danger' {
    switch (this.vm().reportCardsState.status) {
      case 'loading':
      case 'idle':
        return 'accent';
      case 'error':
        return 'danger';
      default:
        return 'neutral';
    }
  }

  protected generatedAtLabel(reportCard: LearningReportCardRecord): string {
    return formatDateTime(reportCard.generatedAt ?? reportCard.createdAt);
  }

  protected createdAtLabel(reportCard: LearningReportCardRecord): string {
    return formatDateTime(reportCard.createdAt);
  }

  protected averageLabel(reportCard: LearningReportCardRecord): string {
    return formatScore(reportCard.overallAverage);
  }

  protected termLabel(reportCard: LearningReportCardRecord): string {
    return reportCard.termId ? compactId(reportCard.termId) : 'Full year';
  }
}
