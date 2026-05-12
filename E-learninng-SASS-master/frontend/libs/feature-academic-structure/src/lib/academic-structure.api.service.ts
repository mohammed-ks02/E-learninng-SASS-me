import { Injectable, inject } from '@angular/core';
import { ApiClientService } from '@frontend/api-client';
import {
  AcademicLevel,
  AcademicSubject,
  AcademicYear,
  ApiPageRequest,
  ClassGroup,
  CreateAcademicLevelRequest,
  CreateAcademicSubjectRequest,
  CreateAcademicYearRequest,
  CreateClassGroupRequest,
} from '@frontend/shared-models';

@Injectable({
  providedIn: 'root',
})
export class AcademicStructureApiService {
  private readonly apiClient = inject(ApiClientService);

  listAcademicYears(request: ApiPageRequest = {}) {
    return this.apiClient.getPage<AcademicYear>(
      'tenant',
      'academic-years',
      request,
    );
  }

  createAcademicYear(request: CreateAcademicYearRequest) {
    return this.apiClient.post<AcademicYear, CreateAcademicYearRequest>(
      'tenant',
      'academic-years',
      request,
    );
  }

  listLevels(academicYearId: string, request: ApiPageRequest = {}) {
    return this.apiClient.getPage<AcademicLevel>(
      'tenant',
      buildResourcePath('academic-years', academicYearId, 'levels'),
      request,
    );
  }

  createLevel(academicYearId: string, request: CreateAcademicLevelRequest) {
    return this.apiClient.post<AcademicLevel, CreateAcademicLevelRequest>(
      'tenant',
      buildResourcePath('academic-years', academicYearId, 'levels'),
      request,
    );
  }

  listClassGroups(levelId: string, request: ApiPageRequest = {}) {
    return this.apiClient.getPage<ClassGroup>(
      'tenant',
      buildResourcePath('levels', levelId, 'classes'),
      request,
    );
  }

  createClassGroup(levelId: string, request: CreateClassGroupRequest) {
    return this.apiClient.post<ClassGroup, CreateClassGroupRequest>(
      'tenant',
      buildResourcePath('levels', levelId, 'classes'),
      request,
    );
  }

  listSubjects(academicYearId: string, request: ApiPageRequest = {}) {
    return this.apiClient.getPage<AcademicSubject>(
      'tenant',
      buildResourcePath('academic-years', academicYearId, 'subjects'),
      request,
    );
  }

  createSubject(academicYearId: string, request: CreateAcademicSubjectRequest) {
    return this.apiClient.post<AcademicSubject, CreateAcademicSubjectRequest>(
      'tenant',
      buildResourcePath('academic-years', academicYearId, 'subjects'),
      request,
    );
  }
}

function buildResourcePath(...segments: readonly string[]): string {
  return segments.map((segment) => encodeURIComponent(segment)).join('/');
}
