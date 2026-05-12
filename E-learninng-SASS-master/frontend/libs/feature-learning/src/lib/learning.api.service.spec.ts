import { TestBed } from '@angular/core/testing';
import { of } from 'rxjs';
import { ApiClientService } from '@frontend/api-client';
import { LearningApiService } from './learning.api.service';

describe('LearningApiService', () => {
  const apiClient = {
    get: jest.fn(),
    getPage: jest.fn(),
    post: jest.fn(),
  };

  beforeEach(() => {
    apiClient.get.mockReset();
    apiClient.getPage.mockReset();
    apiClient.post.mockReset();
    apiClient.get.mockReturnValue(of(null));
    apiClient.getPage.mockReturnValue(of(null));
    apiClient.post.mockReturnValue(of(null));

    TestBed.configureTestingModule({
      providers: [
        LearningApiService,
        {
          provide: ApiClientService,
          useValue: apiClient,
        },
      ],
    });
  });

  it('lists assessments through the learning service with the required class filter', () => {
    const service = TestBed.inject(LearningApiService);

    service.listAssessments({
      classGroupId: 'class-1',
      page: 0,
      size: 10,
    });

    expect(apiClient.getPage).toHaveBeenCalledWith(
      'learning',
      'assessments',
      expect.objectContaining({
        page: 0,
        size: 10,
      }),
      {
        params: {
          classGroupId: 'class-1',
        },
      },
    );
  });

  it('bulk upserts grades under the selected assessment', () => {
    const service = TestBed.inject(LearningApiService);

    service.bulkUpsertGrades('assessment-1', {
      grades: [
        {
          studentId: 'student-1',
          score: 14.5,
          comment: 'Good progress',
        },
      ],
    });

    expect(apiClient.post).toHaveBeenCalledWith(
      'learning',
      'assessments/assessment-1/grades/bulk',
      {
        grades: [
          {
            studentId: 'student-1',
            score: 14.5,
            comment: 'Good progress',
          },
        ],
      },
    );
  });

  it('generates report cards from the learning service', () => {
    const service = TestBed.inject(LearningApiService);

    service.generateReportCard({
      studentId: 'student-1',
      academicYearId: 'year-1',
      termId: null,
    });

    expect(apiClient.post).toHaveBeenCalledWith(
      'learning',
      'report-cards/generate',
      {
        studentId: 'student-1',
        academicYearId: 'year-1',
        termId: null,
      },
    );
  });

  it('retrieves a report-card PDF access URL without hardcoding the path', () => {
    const service = TestBed.inject(LearningApiService);

    service.getReportCardPdf('report-card-1');

    expect(apiClient.get).toHaveBeenCalledWith(
      'learning',
      'report-cards/report-card-1/pdf',
    );
  });
});
