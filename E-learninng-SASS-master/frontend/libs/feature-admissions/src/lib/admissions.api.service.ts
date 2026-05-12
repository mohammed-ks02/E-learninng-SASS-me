import { Injectable, inject } from '@angular/core';
import { ApiClientService } from '@frontend/api-client';
import {
  AdmissionDocumentRecord,
  AdmissionRecord,
  ApprovedStudentRecord,
  ApproveAdmissionPayload,
  RejectAdmissionPayload,
  AdmissionsListQuery,
} from './admissions.models';

@Injectable({
  providedIn: 'root',
})
export class AdmissionsApiService {
  private readonly apiClient = inject(ApiClientService);

  listAdmissions(query: AdmissionsListQuery) {
    const status =
      query.status === 'ALL'
        ? undefined
        : query.status;

    return this.apiClient.getPage<AdmissionRecord>(
      'sis',
      'admissions',
      {
        page: query.page,
        size: query.size,
      },
      {
        params: {
          status,
          sort: query.sort,
        },
      },
    );
  }

  getAdmission(admissionId: string) {
    return this.apiClient.get<AdmissionRecord>('sis', `admissions/${admissionId}`);
  }

  reviewAdmission(admissionId: string) {
    return this.apiClient.patch<AdmissionRecord, null>(
      'sis',
      `admissions/${admissionId}/review`,
      null,
    );
  }

  approveAdmission(
    admissionId: string,
    payload: ApproveAdmissionPayload,
  ) {
    return this.apiClient.post<ApprovedStudentRecord, ApproveAdmissionPayload>(
      'sis',
      `admissions/${admissionId}/approve`,
      payload,
    );
  }

  rejectAdmission(admissionId: string, payload: RejectAdmissionPayload) {
    return this.apiClient.post<AdmissionRecord, RejectAdmissionPayload>(
      'sis',
      `admissions/${admissionId}/reject`,
      payload,
    );
  }

  listAdmissionDocuments(admissionId: string, page: number, size: number) {
    return this.apiClient.getPage<AdmissionDocumentRecord>(
      'sis',
      `admissions/${admissionId}/documents`,
      {
        page,
        size,
      },
    );
  }
}
