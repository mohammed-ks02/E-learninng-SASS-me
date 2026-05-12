import { Injectable, inject } from '@angular/core';
import { ApiClientService } from '@frontend/api-client';
import { AuditLogRecord, AuditSearchQuery } from './audit.models';

@Injectable({
  providedIn: 'root',
})
export class AuditApiService {
  private readonly apiClient = inject(ApiClientService);

  search(query: AuditSearchQuery) {
    return this.apiClient.getPage<AuditLogRecord>(
      'audit',
      'audit-logs',
      {
        page: query.page,
        size: query.size,
      },
      {
        params: {
          tenantId: query.tenantId,
          actorId: query.actorId,
          action: query.action,
          entityType: query.entityType,
          entityId: query.entityId,
          correlationId: query.correlationId,
          from: query.from,
          to: query.to,
        },
      },
    );
  }

  timeline(correlationId: string, page: number, size: number) {
    return this.apiClient.getPage<AuditLogRecord>(
      'audit',
      `audit-logs/by-correlation/${encodeURIComponent(correlationId)}`,
      {
        page,
        size,
      },
    );
  }
}
