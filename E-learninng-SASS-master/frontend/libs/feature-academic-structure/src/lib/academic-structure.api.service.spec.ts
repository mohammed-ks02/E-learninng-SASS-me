import { TestBed } from '@angular/core/testing';
import { of } from 'rxjs';
import { ApiClientService } from '@frontend/api-client';
import { AcademicStructureApiService } from './academic-structure.api.service';

describe('AcademicStructureApiService', () => {
  const apiClient = {
    getPage: jest.fn(),
    post: jest.fn(),
  };

  beforeEach(() => {
    apiClient.getPage.mockReset();
    apiClient.post.mockReset();
    apiClient.getPage.mockReturnValue(of(null));
    apiClient.post.mockReturnValue(of(null));

    TestBed.configureTestingModule({
      providers: [
        AcademicStructureApiService,
        {
          provide: ApiClientService,
          useValue: apiClient,
        },
      ],
    });
  });

  it('lists academic years through the tenant service root', () => {
    const service = TestBed.inject(AcademicStructureApiService);

    service.listAcademicYears({
      page: 0,
      size: 8,
    });

    expect(apiClient.getPage).toHaveBeenCalledWith(
      'tenant',
      'academic-years',
      expect.objectContaining({
        page: 0,
        size: 8,
      }),
    );
  });

  it('creates levels under the selected academic year', () => {
    const service = TestBed.inject(AcademicStructureApiService);

    service.createLevel('year-1', {
      name: 'Lower primary',
      orderIndex: 1,
    });

    expect(apiClient.post).toHaveBeenCalledWith(
      'tenant',
      'academic-years/year-1/levels',
      {
        name: 'Lower primary',
        orderIndex: 1,
      },
    );
  });

  it('lists classes under the selected level', () => {
    const service = TestBed.inject(AcademicStructureApiService);

    service.listClassGroups('level-7', {
      page: 2,
      size: 6,
    });

    expect(apiClient.getPage).toHaveBeenCalledWith(
      'tenant',
      'levels/level-7/classes',
      expect.objectContaining({
        page: 2,
        size: 6,
      }),
    );
  });

  it('creates subjects under the selected academic year', () => {
    const service = TestBed.inject(AcademicStructureApiService);

    service.createSubject('year-2', {
      name: 'Mathematics',
      code: 'MATH',
      coefficient: 2,
    });

    expect(apiClient.post).toHaveBeenCalledWith(
      'tenant',
      'academic-years/year-2/subjects',
      {
        name: 'Mathematics',
        code: 'MATH',
        coefficient: 2,
      },
    );
  });
});
