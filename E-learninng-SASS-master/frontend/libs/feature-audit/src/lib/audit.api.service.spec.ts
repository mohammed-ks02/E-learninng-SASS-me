import { TestBed } from '@angular/core/testing';
import { of } from 'rxjs';
import { ApiClientService } from '@frontend/api-client';
import { AuditApiService } from './audit.api.service';

describe('AuditApiService', () => {
  const apiClient = {
    getPage: jest.fn(),
  };

  beforeEach(() => {
    apiClient.getPage.mockReset();
    apiClient.getPage.mockReturnValue(of(null));

    TestBed.configureTestingModule({
      providers: [
        AuditApiService,
        {
          provide: ApiClientService,
          useValue: apiClient,
        },
      ],
    });
  });

  it('maps audit search filters to the backend query params', () => {
    const service = TestBed.inject(AuditApiService);

    service.search({
      tenantId: 'tenant-1',
      actorId: 'actor-1',
      action: 'PROFILE_UPDATED',
      entityType: 'Profile',
      entityId: 'entity-1',
      correlationId: 'corr-1',
      from: '2026-03-29T09:00:00.000Z',
      to: '2026-03-29T10:00:00.000Z',
      page: 2,
      size: 25,
    });

    expect(apiClient.getPage).toHaveBeenCalledWith(
      'audit',
      'audit-logs',
      {
        page: 2,
        size: 25,
      },
      {
        params: {
          tenantId: 'tenant-1',
          actorId: 'actor-1',
          action: 'PROFILE_UPDATED',
          entityType: 'Profile',
          entityId: 'entity-1',
          correlationId: 'corr-1',
          from: '2026-03-29T09:00:00.000Z',
          to: '2026-03-29T10:00:00.000Z',
        },
      },
    );
  });

  it('maps correlation timeline requests through the dedicated timeline endpoint', () => {
    const service = TestBed.inject(AuditApiService);

    service.timeline('corr/1', 1, 15);

    expect(apiClient.getPage).toHaveBeenCalledWith(
      'audit',
      'audit-logs/by-correlation/corr%2F1',
      {
        page: 1,
        size: 15,
      },
    );
  });
});
