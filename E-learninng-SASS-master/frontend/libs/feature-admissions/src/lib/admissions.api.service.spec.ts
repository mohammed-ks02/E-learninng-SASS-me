import { TestBed } from '@angular/core/testing';
import { of } from 'rxjs';
import { ApiClientService } from '@frontend/api-client';
import { AdmissionsApiService } from './admissions.api.service';

describe('AdmissionsApiService', () => {
  const apiClient = {
    get: jest.fn(),
    getPage: jest.fn(),
    patch: jest.fn(),
    post: jest.fn(),
  };

  beforeEach(() => {
    apiClient.get.mockReset();
    apiClient.getPage.mockReset();
    apiClient.patch.mockReset();
    apiClient.post.mockReset();
    apiClient.get.mockReturnValue(of(null));
    apiClient.getPage.mockReturnValue(of(null));
    apiClient.patch.mockReturnValue(of(null));
    apiClient.post.mockReturnValue(of(null));

    TestBed.configureTestingModule({
      providers: [
        AdmissionsApiService,
        {
          provide: ApiClientService,
          useValue: apiClient,
        },
      ],
    });
  });

  it('lists admissions with the current status and sort query', () => {
    const service = TestBed.inject(AdmissionsApiService);

    service.listAdmissions({
      status: 'SUBMITTED',
      sort: 'submittedAt,desc',
      page: 2,
      size: 10,
    });

    expect(apiClient.getPage).toHaveBeenCalledWith(
      'sis',
      'admissions',
      {
        page: 2,
        size: 10,
      },
      {
        params: {
          status: 'SUBMITTED',
          sort: 'submittedAt,desc',
        },
      },
    );
  });

  it('loads one admission by id', () => {
    const service = TestBed.inject(AdmissionsApiService);

    service.getAdmission('admission-1');

    expect(apiClient.get).toHaveBeenCalledWith('sis', 'admissions/admission-1');
  });

  it('patches the review transition without a request body', () => {
    const service = TestBed.inject(AdmissionsApiService);

    service.reviewAdmission('admission-2');

    expect(apiClient.patch).toHaveBeenCalledWith(
      'sis',
      'admissions/admission-2/review',
      null,
    );
  });

  it('posts the approve payload to the approval endpoint', () => {
    const service = TestBed.inject(AdmissionsApiService);

    service.approveAdmission('admission-3', {
      keycloakUserId: null,
      classGroupId: 'class-1',
      medicalNotes: null,
    });

    expect(apiClient.post).toHaveBeenCalledWith(
      'sis',
      'admissions/admission-3/approve',
      {
        keycloakUserId: null,
        classGroupId: 'class-1',
        medicalNotes: null,
      },
    );
  });

  it('lists admission documents from the nested documents resource', () => {
    const service = TestBed.inject(AdmissionsApiService);

    service.listAdmissionDocuments('admission-9', 1, 5);

    expect(apiClient.getPage).toHaveBeenCalledWith(
      'sis',
      'admissions/admission-9/documents',
      {
        page: 1,
        size: 5,
      },
    );
  });
});
