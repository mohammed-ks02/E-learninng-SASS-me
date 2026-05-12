import { HttpInterceptorFn } from '@angular/common/http';
import { inject } from '@angular/core';
import { ApiConfigService } from '../api-config.service';
import {
  API_CORRELATION_ID_FACTORY,
  API_TENANT_ID_RESOLVER,
  BYPASS_API_CLIENT,
} from '../api-client.tokens';

export const requestContextInterceptor: HttpInterceptorFn = (
  request,
  next,
) => {
  const apiConfig = inject(ApiConfigService);

  if (
    request.context.get(BYPASS_API_CLIENT) ||
    !apiConfig.isApiRequest(request.url)
  ) {
    return next(request);
  }

  const resolveTenantId = inject(API_TENANT_ID_RESOLVER);
  const createCorrelationId = inject(API_CORRELATION_ID_FACTORY);
  const nextHeaders: Record<string, string> = {};

  if (!request.headers.has('X-Tenant-Id')) {
    const tenantId = normalizeHeaderValue(resolveTenantId());

    if (tenantId) {
      nextHeaders['X-Tenant-Id'] = tenantId;
    }
  }

  if (!request.headers.has('X-Correlation-Id')) {
    const correlationId = normalizeHeaderValue(createCorrelationId());

    if (correlationId) {
      nextHeaders['X-Correlation-Id'] = correlationId;
    }
  }

  return next(
    Object.keys(nextHeaders).length > 0
      ? request.clone({
          setHeaders: nextHeaders,
        })
      : request,
  );
};

function normalizeHeaderValue(value: string | null | undefined): string | null {
  return typeof value === 'string' && value.trim() ? value.trim() : null;
}
