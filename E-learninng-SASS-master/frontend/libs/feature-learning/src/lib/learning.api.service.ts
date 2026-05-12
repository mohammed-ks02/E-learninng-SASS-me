import { Injectable, inject } from '@angular/core';
import { ApiClientService } from '@frontend/api-client';
import {
  BulkLearningGradesPayload,
  CreateLearningAssessmentPayload,
  GenerateLearningReportCardPayload,
  LearningAssessmentRecord,
  LearningAssessmentsQuery,
  LearningGradeRecord,
  LearningReportCardPdfAccess,
  LearningReportCardRecord,
  LearningReportCardsQuery,
} from './learning.models';

@Injectable({
  providedIn: 'root',
})
export class LearningApiService {
  private readonly apiClient = inject(ApiClientService);

  listAssessments(query: LearningAssessmentsQuery) {
    return this.apiClient.getPage<LearningAssessmentRecord>(
      'learning',
      'assessments',
      {
        page: query.page,
        size: query.size,
      },
      {
        params: {
          classGroupId: query.classGroupId,
        },
      },
    );
  }

  createAssessment(payload: CreateLearningAssessmentPayload) {
    return this.apiClient.post<
      LearningAssessmentRecord,
      CreateLearningAssessmentPayload
    >('learning', 'assessments', payload);
  }

  listGrades(assessmentId: string, page: number, size: number) {
    return this.apiClient.getPage<LearningGradeRecord>(
      'learning',
      `assessments/${assessmentId}/grades`,
      {
        page,
        size,
      },
    );
  }

  bulkUpsertGrades(assessmentId: string, payload: BulkLearningGradesPayload) {
    return this.apiClient.post<
      readonly LearningGradeRecord[],
      BulkLearningGradesPayload
    >('learning', `assessments/${assessmentId}/grades/bulk`, payload);
  }

  publishAssessment(assessmentId: string) {
    return this.apiClient.post<LearningAssessmentRecord, null>(
      'learning',
      `assessments/${assessmentId}/publish`,
      null,
    );
  }

  listReportCards(query: LearningReportCardsQuery) {
    return this.apiClient.getPage<LearningReportCardRecord>(
      'learning',
      'report-cards',
      {
        page: query.page,
        size: query.size,
      },
      {
        params: {
          studentId: query.studentId,
        },
      },
    );
  }

  generateReportCard(payload: GenerateLearningReportCardPayload) {
    return this.apiClient.post<
      LearningReportCardRecord,
      GenerateLearningReportCardPayload
    >('learning', 'report-cards/generate', payload);
  }

  publishReportCard(reportCardId: string) {
    return this.apiClient.post<LearningReportCardRecord, null>(
      'learning',
      `report-cards/${reportCardId}/publish`,
      null,
    );
  }

  getReportCardPdf(reportCardId: string) {
    return this.apiClient.get<LearningReportCardPdfAccess>(
      'learning',
      `report-cards/${reportCardId}/pdf`,
    );
  }
}
