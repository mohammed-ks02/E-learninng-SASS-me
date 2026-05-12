import { Component, computed, effect, inject } from '@angular/core';
import { toSignal } from '@angular/core/rxjs-interop';
import { ActivatedRoute, ParamMap, Router } from '@angular/router';
import {
  SegmentedTabItem,
  SegmentedTabsComponent,
  StatCardComponent,
  StatusBadgeComponent,
} from '@frontend/ui';
import { map } from 'rxjs';
import { LearningFacade } from '../learning.facade';
import { LearningAssessmentRecord, LearningWorkspaceView } from '../learning.models';
import { LearningAssessmentsPageComponent } from '../learning-assessments-page/learning-assessments-page.component';
import { LearningGradeEntryPageComponent } from '../learning-grade-entry-page/learning-grade-entry-page.component';
import { LearningReportCardsPageComponent } from '../learning-report-cards-page/learning-report-cards-page.component';
import {
  compactId,
  normalizeLearningId,
  normalizeLearningView,
} from '../learning.utils';

interface LearningRouteState {
  requestedView: LearningWorkspaceView | null;
  assessmentId: string | null;
}

@Component({
  selector: 'lib-learning-workspace-page',
  imports: [
    LearningAssessmentsPageComponent,
    LearningGradeEntryPageComponent,
    LearningReportCardsPageComponent,
    SegmentedTabsComponent,
    StatCardComponent,
    StatusBadgeComponent,
  ],
  providers: [LearningFacade],
  templateUrl: './learning-workspace-page.component.html',
  styleUrl: './learning-workspace-page.component.css',
})
export class LearningWorkspacePageComponent {
  private readonly route = inject(ActivatedRoute);
  private readonly router = inject(Router);
  private readonly facade = inject(LearningFacade);
  private readonly routeState = toSignal(
    this.route.queryParamMap.pipe(map((queryParamMap) => readRouteState(queryParamMap))),
    {
      initialValue: readRouteState(this.route.snapshot.queryParamMap),
    },
  );

  readonly vm = this.facade.vm;
  readonly defaultView = computed<LearningWorkspaceView>(() =>
    this.vm().canReadAssessments ? 'assessments' : 'report-cards',
  );
  readonly activeView = computed<LearningWorkspaceView>(() => {
    const requestedView = this.routeState().requestedView;

    if (!requestedView) {
      return this.defaultView();
    }

    if (
      (requestedView === 'assessments' || requestedView === 'grades') &&
      !this.vm().canReadAssessments
    ) {
      return 'report-cards';
    }

    if (requestedView === 'report-cards' && !this.vm().canReadReportCards) {
      return this.defaultView();
    }

    if (requestedView === 'grades' && !this.routeState().assessmentId) {
      return this.defaultView();
    }

    return requestedView;
  });
  readonly tabs = computed<readonly SegmentedTabItem[]>(() => [
    {
      id: 'assessments',
      label: 'Assessments',
      badge: countBadge(this.vm().assessmentsState.page?.totalElements),
      description: 'Teacher-owned assessment queue and creation workflow.',
      disabled: !this.vm().canReadAssessments,
    },
    {
      id: 'grades',
      label: 'Grades',
      badge: this.vm().selectedAssessmentId
        ? compactId(this.vm().selectedAssessmentId)
        : 'Select',
      description: 'Bulk grade entry for the selected assessment.',
      disabled: !this.vm().canReadAssessments || !this.routeState().assessmentId,
    },
    {
      id: 'report-cards',
      label: 'Report cards',
      badge: countBadge(this.vm().reportCardsState.page?.totalElements),
      description: 'Generation, publication, and PDF access.',
      disabled: !this.vm().canReadReportCards,
    },
  ]);
  readonly viewSummary = computed(() => {
    switch (this.activeView()) {
      case 'assessments':
        return 'Create and review teacher-owned assessments without mixing report-card operations into the same workflow.';
      case 'grades':
        return 'Edit grades in a table-driven workspace that stays attached to the selected assessment and uses publish confirmation when needed.';
      case 'report-cards':
        return 'Generate, publish, and access report-card PDFs independently from the assessment and grading workflow.';
    }
  });
  readonly metrics = computed(() => [
    {
      label: 'Assessments',
      value: valueLabel(this.vm().assessmentsState.page?.totalElements),
      note: 'Tenant-scoped assessment rows returned for the active class filter.',
    },
    {
      label: 'Focus',
      value: this.vm().selectedAssessmentId
        ? compactId(this.vm().selectedAssessmentId)
        : this.activeView() === 'report-cards'
          ? 'Report cards'
          : 'Queue',
      note:
        this.activeView() === 'grades'
          ? 'The selected assessment remains stable while entering and publishing grades.'
          : 'Learning workflows stay split between assessment and report-card operations.',
    },
    {
      label: 'Report cards',
      value: valueLabel(this.vm().reportCardsState.page?.totalElements),
      note: 'Generated report cards visible under the current student filter.',
    },
  ] as const);

  constructor() {
    effect(() => {
      this.facade.setAssessmentId(this.routeState().assessmentId);
    });
  }

  protected refresh(): void {
    if (this.vm().canReadAssessments) {
      this.facade.refreshAssessments();
    }

    if (this.routeState().assessmentId) {
      this.facade.refreshSelectedAssessmentContext();
    }

    if (this.vm().canReadReportCards) {
      this.facade.refreshReportCards();
    }
  }

  protected async changeView(view: string): Promise<void> {
    const nextView = normalizeLearningView(view) ?? this.defaultView();
    await this.navigate(
      nextView,
      nextView === 'grades' ? this.routeState().assessmentId : null,
    );
  }

  protected async openGrades(
    assessment: LearningAssessmentRecord,
  ): Promise<void> {
    this.facade.selectAssessment(assessment);
    await this.navigate('grades', assessment.id);
  }

  protected async returnToAssessments(): Promise<void> {
    await this.navigate(this.vm().canReadAssessments ? 'assessments' : 'report-cards');
  }

  private navigate(
    view: LearningWorkspaceView,
    assessmentId: string | null = null,
  ): Promise<boolean> {
    return this.router.navigate([], {
      relativeTo: this.route,
      queryParams: {
        view: view === this.defaultView() ? null : view,
        assessmentId,
      },
    });
  }
}

function readRouteState(queryParamMap: ParamMap): LearningRouteState {
  return {
    requestedView: normalizeLearningView(queryParamMap.get('view')),
    assessmentId: normalizeLearningId(queryParamMap.get('assessmentId')),
  };
}

function countBadge(count: number | undefined): string {
  return typeof count === 'number' ? `${count}` : 'Pending';
}

function valueLabel(value: number | undefined): string {
  return typeof value === 'number' ? `${value}` : 'Pending';
}
