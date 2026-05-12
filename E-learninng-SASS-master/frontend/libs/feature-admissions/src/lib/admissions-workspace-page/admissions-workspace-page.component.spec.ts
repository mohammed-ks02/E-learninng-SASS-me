import { TestBed } from '@angular/core/testing';
import { signal } from '@angular/core';
import {
  ActivatedRoute,
  Router,
  convertToParamMap,
} from '@angular/router';
import { BehaviorSubject } from 'rxjs';
import { AdmissionsFacade } from '../admissions.facade';
import { AdmissionsWorkspacePageComponent } from './admissions-workspace-page.component';

describe('AdmissionsWorkspacePageComponent', () => {
  const queryParamMap$ = new BehaviorSubject(
    convertToParamMap({
      status: 'SUBMITTED',
      page: '2',
    }),
  );
  let currentParamMap = convertToParamMap({
    status: 'SUBMITTED',
    page: '2',
  });

  const router = {
    navigate: jest.fn().mockResolvedValue(true),
  };

  const facade = {
    vm: signal({
      tenantLabel: 'Tenant 01ARZ3',
      readinessLabel: 'Live SIS workflow',
      lastUpdatedLabel: 'Updated Mar 29, 11:00 AM',
      query: {
        status: 'SUBMITTED' as const,
        sort: 'submittedAt,desc' as const,
        page: 2,
        size: 10,
      },
      listState: {
        status: 'ready' as const,
        page: {
          content: [
            {
              id: 'admission-1',
              tenantId: 'tenant-1',
              academicYearId: 'year-1',
              levelId: 'level-1',
              studentFirstName: 'Aya',
              studentLastName: 'Diallo',
              studentBirthDate: '2017-03-10',
              parentId: 'parent-1',
              status: 'SUBMITTED' as const,
              rejectionReason: null,
              submittedAt: '2026-03-29T08:00:00Z',
              reviewedAt: null,
              reviewedBy: null,
              createdAt: '2026-03-29T08:00:00Z',
              updatedAt: '2026-03-29T08:00:00Z',
            },
          ],
          page: 2,
          size: 10,
          totalElements: 21,
          totalPages: 3,
          hasPrevious: true,
          hasNext: false,
          isEmpty: false,
        },
        message: '',
      },
      detailState: {
        status: 'ready' as const,
        data: {
          id: 'admission-1',
          tenantId: 'tenant-1',
          academicYearId: 'year-1',
          levelId: 'level-1',
          studentFirstName: 'Aya',
          studentLastName: 'Diallo',
          studentBirthDate: '2017-03-10',
          parentId: 'parent-1',
          status: 'SUBMITTED' as const,
          rejectionReason: null,
          submittedAt: '2026-03-29T08:00:00Z',
          reviewedAt: null,
          reviewedBy: null,
          createdAt: '2026-03-29T08:00:00Z',
          updatedAt: '2026-03-29T08:00:00Z',
        },
        message: '',
      },
      documentsState: {
        status: 'ready' as const,
        page: {
          content: [],
          page: 0,
          size: 5,
          totalElements: 0,
          totalPages: 0,
          hasPrevious: false,
          hasNext: false,
          isEmpty: true,
        },
        message: '',
      },
      latestApprovedStudent: null,
      actionNotice: '',
      reviewState: {
        status: 'idle' as const,
        message: '',
      },
      approveState: {
        status: 'idle' as const,
        message: '',
      },
      rejectState: {
        status: 'idle' as const,
        message: '',
      },
      canReview: true,
      canApprove: true,
      canReject: true,
    }),
    setQuery: jest.fn(),
    setAdmissionId: jest.fn(),
    refreshList: jest.fn(),
    refreshCurrentAdmission: jest.fn(),
    resetActionState: jest.fn(),
    reviewAdmission: jest.fn().mockResolvedValue(true),
    approveAdmission: jest.fn().mockResolvedValue(true),
    rejectAdmission: jest.fn().mockResolvedValue(true),
    setDocumentsPage: jest.fn(),
  };

  beforeEach(async () => {
    currentParamMap = convertToParamMap({
      status: 'SUBMITTED',
      page: '2',
    });
    queryParamMap$.next(currentParamMap);

    router.navigate.mockClear();
    facade.setQuery.mockReset();
    facade.setAdmissionId.mockReset();
    facade.refreshList.mockReset();
    facade.refreshCurrentAdmission.mockReset();
    facade.resetActionState.mockReset();
    facade.reviewAdmission.mockClear();
    facade.approveAdmission.mockClear();
    facade.rejectAdmission.mockClear();
    facade.setDocumentsPage.mockReset();

    await TestBed.configureTestingModule({
      imports: [AdmissionsWorkspacePageComponent],
      providers: [
        {
          provide: Router,
          useValue: router,
        },
        {
          provide: ActivatedRoute,
          useValue: {
            queryParamMap: queryParamMap$.asObservable(),
            snapshot: {
              get queryParamMap() {
                return currentParamMap;
              },
            },
          },
        },
      ],
    })
      .overrideComponent(AdmissionsWorkspacePageComponent, {
        set: {
          providers: [
            {
              provide: AdmissionsFacade,
              useValue: facade,
            },
          ],
        },
      })
      .compileComponents();
  });

  it('syncs route filters into the facade and preserves them when opening and closing detail', async () => {
    const fixture = TestBed.createComponent(AdmissionsWorkspacePageComponent);
    fixture.detectChanges();
    await fixture.whenStable();
    fixture.detectChanges();

    expect(facade.setQuery).toHaveBeenCalledWith({
      status: 'SUBMITTED',
      sort: 'submittedAt,desc',
      page: 2,
      size: 10,
    });
    expect(facade.setAdmissionId).toHaveBeenCalledWith(null);
    expect((fixture.nativeElement as HTMLElement).textContent).toContain(
      'Admissions queue',
    );

    clickButton(fixture.nativeElement as HTMLElement, 'Open record');

    expect(router.navigate).toHaveBeenCalledWith([], {
      relativeTo: expect.any(Object),
      queryParams: {
        status: 'SUBMITTED',
        sort: null,
        page: 2,
        admissionId: 'admission-1',
      },
    });

    currentParamMap = convertToParamMap({
      status: 'SUBMITTED',
      page: '2',
      admissionId: 'admission-1',
    });
    queryParamMap$.next(currentParamMap);
    fixture.detectChanges();
    await fixture.whenStable();
    fixture.detectChanges();

    expect((fixture.nativeElement as HTMLElement).textContent).toContain(
      'Review actions',
    );

    clickButton(fixture.nativeElement as HTMLElement, 'Back to queue');

    expect(router.navigate).toHaveBeenLastCalledWith([], {
      relativeTo: expect.any(Object),
      queryParams: {
        status: 'SUBMITTED',
        sort: null,
        page: 2,
        admissionId: null,
      },
    });
  });
});

function clickButton(root: HTMLElement, label: string): void {
  const button = Array.from(root.querySelectorAll('button')).find(
    (candidate) => candidate.textContent?.trim() === label,
  ) as HTMLButtonElement | undefined;

  expect(button).toBeDefined();
  button?.click();
}
