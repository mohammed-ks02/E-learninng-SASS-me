import { TestBed } from '@angular/core/testing';
import { of } from 'rxjs';
import { ApiClientService } from '@frontend/api-client';
import { TenantApiService } from './tenant.api.service';

describe('TenantApiService', () => {
  const apiClient = {
    post: jest.fn(),
    get: jest.fn(),
    patch: jest.fn(),
  };

  beforeEach(() => {
    apiClient.post.mockReset();
    apiClient.get.mockReset();
    apiClient.patch.mockReset();

    apiClient.post.mockReturnValue(of(null));
    apiClient.get.mockReturnValue(of(null));
    apiClient.patch.mockReturnValue(of(null));

    TestBed.configureTestingModule({
      providers: [
        TenantApiService,
        {
          provide: ApiClientService,
          useValue: apiClient,
        },
      ],
    });
  });

  it('maps tenant create to the canonical tenant endpoint', () => {
    const service = TestBed.inject(TenantApiService);

    service.createTenant({
      name: 'Alpha School',
      slug: 'alpha-school',
      plan: 'PRO',
      contactEmail: 'admin@alpha.com',
    });

    expect(apiClient.post).toHaveBeenCalledWith('tenant', 'tenants', {
      name: 'Alpha School',
      slug: 'alpha-school',
      plan: 'PRO',
      contactEmail: 'admin@alpha.com',
    });
  });

  it('maps tenant detail and status updates to the id-scoped backend endpoints', () => {
    const service = TestBed.inject(TenantApiService);

    service.getTenant('tenant/id');
    service.updateTenantStatus('tenant/id', {
      status: 'SUSPENDED',
    });

    expect(apiClient.get).toHaveBeenCalledWith(
      'tenant',
      'tenants/tenant%2Fid',
    );
    expect(apiClient.patch).toHaveBeenCalledWith(
      'tenant',
      'tenants/tenant%2Fid/status',
      {
        status: 'SUSPENDED',
      },
    );
  });
});
