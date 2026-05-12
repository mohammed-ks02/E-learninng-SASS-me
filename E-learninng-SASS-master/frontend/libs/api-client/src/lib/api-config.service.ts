import { Injectable, inject } from '@angular/core';
import {
  API_SERVICES,
  ApiServiceName,
  DEFAULT_PAGE_SIZE,
  MAX_PAGE_SIZE,
} from '@frontend/shared-models';
import { buildApiUrl } from '@frontend/shared-utils';
import { API_CLIENT_CONFIG } from './api-client.tokens';

@Injectable({
  providedIn: 'root',
})
export class ApiConfigService {
  private readonly config = inject(API_CLIENT_CONFIG);
  private readonly serviceRoots = API_SERVICES.map((service) =>
    buildApiUrl(this.config, service),
  );

  readonly defaultPageSize = this.normalizePositiveInteger(
    this.config.defaultPageSize,
    DEFAULT_PAGE_SIZE,
  );

  readonly maxPageSize = this.normalizePositiveInteger(
    this.config.maxPageSize,
    MAX_PAGE_SIZE,
  );

  resolveServiceRoot(service: ApiServiceName): string {
    return buildApiUrl(this.config, service);
  }

  resolveUrl(service: ApiServiceName, resourcePath = ''): string {
    return buildApiUrl(this.config, service, resourcePath);
  }

  isApiRequest(url: string): boolean {
    return this.serviceRoots.some((serviceRoot) =>
      this.matchesServiceRoot(url, serviceRoot),
    );
  }

  private matchesServiceRoot(url: string, serviceRoot: string): boolean {
    if (!url || !serviceRoot) {
      return false;
    }

    return (
      url === serviceRoot ||
      url.startsWith(`${serviceRoot}/`) ||
      url.startsWith(`${serviceRoot}?`)
    );
  }

  private normalizePositiveInteger(
    value: number | undefined,
    fallback: number,
  ): number {
    if (typeof value !== 'number' || Number.isNaN(value)) {
      return fallback;
    }

    return Math.max(1, Math.trunc(value));
  }
}
