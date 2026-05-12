import { Injectable, inject } from '@angular/core';
import { ApiClientService } from '@frontend/api-client';
import {
  CreateTenantPayload,
  TenantRecord,
  UpdateTenantStatusPayload,
} from './tenant.models';

@Injectable({
  providedIn: 'root',
})
export class TenantApiService {
  private readonly apiClient = inject(ApiClientService);

  createTenant(payload: CreateTenantPayload) {
    return this.apiClient.post<TenantRecord, CreateTenantPayload>(
      'tenant',
      'tenants',
      payload,
    );
  }

  getTenant(tenantId: string) {
    return this.apiClient.get<TenantRecord>(
      'tenant',
      `tenants/${encodeURIComponent(tenantId)}`,
    );
  }

  updateTenantStatus(tenantId: string, payload: UpdateTenantStatusPayload) {
    return this.apiClient.patch<TenantRecord, UpdateTenantStatusPayload>(
      'tenant',
      `tenants/${encodeURIComponent(tenantId)}/status`,
      payload,
    );
  }
}
