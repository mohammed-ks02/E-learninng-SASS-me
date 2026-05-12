import { TestBed } from '@angular/core/testing';
import { signal } from '@angular/core';
import { AdmissionDetailPageComponent } from './admission-detail-page.component';
import { AdmissionsFacade } from '../admissions.facade';

describe('AdmissionDetailPageComponent', () => {
  const facade = {
    vm: signal({
      tenantLabel: 'Tenant 01ARZ3',
      readinessLabel: 'Live SIS workflow',
      lastUpdatedLabel: 'Updated Mar 29, 11:00 AM',
      query: {
        status: 'ALL' as const,
        sort: 'submittedAt,desc' as const,
        page: 0,
        size: 10,
      },
      listState: {
        status: 'ready' as const,
        page: {
          content: [],
          page: 0,
          size: 10,
          totalElements: 0,
          totalPages: 0,
          hasPrevious: false,
          hasNext: false,
          isEmpty: true,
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
          content: [
            {
              id: 'doc-1',
              tenantId: 'tenant-1',
              admissionId: 'admission-1',
              documentType: 'BIRTH_CERTIFICATE',
              mediaId: 'media-1',
              uploadedAt: '2026-03-29T09:00:00Z',
            },
          ],
          page: 0,
          size: 5,
          totalElements: 1,
          totalPages: 1,
          hasPrevious: false,
          hasNext: false,
          isEmpty: false,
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
    refreshCurrentAdmission: jest.fn(),
    setDocumentsPage: jest.fn(),
    resetActionState: jest.fn(),
    reviewAdmission: jest.fn().mockResolvedValue(true),
    approveAdmission: jest.fn().mockResolvedValue(true),
    rejectAdmission: jest.fn().mockResolvedValue(true),
  };

  beforeEach(async () => {
    facade.refreshCurrentAdmission.mockReset();
    facade.setDocumentsPage.mockReset();
    facade.resetActionState.mockReset();
    facade.reviewAdmission.mockClear();
    facade.approveAdmission.mockClear();
    facade.rejectAdmission.mockClear();

    await TestBed.configureTestingModule({
      imports: [AdmissionDetailPageComponent],
    })
      .overrideComponent(AdmissionDetailPageComponent, {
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

  it('runs review, approve, and reject action flows from the drawer actions', async () => {
    const fixture = TestBed.createComponent(AdmissionDetailPageComponent);
    fixture.detectChanges();

    clickButton(fixture.nativeElement as HTMLElement, 'Move to review');
    fixture.detectChanges();
    clickButton(fixture.nativeElement as HTMLElement, 'Confirm review');
    await fixture.whenStable();
    fixture.detectChanges();

    expect(facade.reviewAdmission).toHaveBeenCalled();

    clickButton(fixture.nativeElement as HTMLElement, 'Approve');
    fixture.detectChanges();
    clickButton(fixture.nativeElement as HTMLElement, 'Approve admission');
    await fixture.whenStable();
    fixture.detectChanges();

    expect(facade.approveAdmission).toHaveBeenCalledWith({
      keycloakUserId: null,
      classGroupId: null,
      medicalNotes: null,
    });

    clickButton(fixture.nativeElement as HTMLElement, 'Reject');
    fixture.detectChanges();

    const textarea = fixture.nativeElement.querySelector('textarea') as
      | HTMLTextAreaElement
      | null;
    expect(textarea).not.toBeNull();
    if (!textarea) {
      throw new Error('Expected reject textarea to be rendered.');
    }

    textarea.value = 'Missing prerequisite documents.';
    textarea.dispatchEvent(new Event('input'));
    fixture.detectChanges();

    clickButton(fixture.nativeElement as HTMLElement, 'Reject admission');
    await fixture.whenStable();
    fixture.detectChanges();

    expect(facade.rejectAdmission).toHaveBeenCalledWith({
      reason: 'Missing prerequisite documents.',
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
