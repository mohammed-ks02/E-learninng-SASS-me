import { provideHttpClient, withFetch, withInterceptors } from '@angular/common/http';
import { EnvironmentProviders, makeEnvironmentProviders } from '@angular/core';
import {
  ApiClientConfig,
  DEFAULT_API_STORAGE_KEYS,
} from '@frontend/shared-models';
import {
  extractTenantIdFromJwt,
  generateCorrelationId,
} from '@frontend/shared-utils';
import {
  API_ACCESS_TOKEN_RESOLVER,
  API_CLIENT_CONFIG,
  API_CORRELATION_ID_FACTORY,
  API_TENANT_ID_RESOLVER,
  ApiValueResolver,
} from './api-client.tokens';
import { authInterceptor } from './interceptors/auth.interceptor';
import { errorMappingInterceptor } from './interceptors/error-mapping.interceptor';
import { requestContextInterceptor } from './interceptors/request-context.interceptor';

export interface ApiClientProviderOptions {
  config: ApiClientConfig;
  accessTokenResolver?: ApiValueResolver<string | null | undefined>;
  tenantIdResolver?: ApiValueResolver<string | null | undefined>;
  correlationIdFactory?: ApiValueResolver<string>;
}

export function provideApiClient(
  options: ApiClientProviderOptions,
): EnvironmentProviders {
  const accessTokenResolver =
    options.accessTokenResolver ??
    createBrowserAccessTokenResolver(options.config);
  const tenantIdResolver =
    options.tenantIdResolver ??
    createBrowserTenantResolver(options.config, accessTokenResolver);

  return makeEnvironmentProviders([
    {
      provide: API_CLIENT_CONFIG,
      useValue: options.config,
    },
    {
      provide: API_ACCESS_TOKEN_RESOLVER,
      useValue: accessTokenResolver,
    },
    {
      provide: API_TENANT_ID_RESOLVER,
      useValue: tenantIdResolver,
    },
    {
      provide: API_CORRELATION_ID_FACTORY,
      useValue: options.correlationIdFactory ?? (() => generateCorrelationId()),
    },
    provideHttpClient(
      withFetch(),
      withInterceptors([
        authInterceptor,
        requestContextInterceptor,
        errorMappingInterceptor,
      ]),
    ),
  ]);
}

export function createBrowserAccessTokenResolver(
  config: ApiClientConfig,
): ApiValueResolver<string | null> {
  const storageKeys =
    config.storageKeys?.accessToken ?? DEFAULT_API_STORAGE_KEYS.accessToken;

  return () => readStoredValue(storageKeys);
}

export function createBrowserTenantResolver(
  config: ApiClientConfig,
  accessTokenResolver: ApiValueResolver<string | null | undefined>,
): ApiValueResolver<string | null> {
  const storageKeys =
    config.storageKeys?.tenantId ?? DEFAULT_API_STORAGE_KEYS.tenantId;

  return () => {
    const storedTenantId = readStoredValue(storageKeys);

    if (storedTenantId) {
      return storedTenantId;
    }

    const accessToken = accessTokenResolver();

    return accessToken ? extractTenantIdFromJwt(accessToken) : null;
  };
}

function readStoredValue(keys: readonly string[]): string | null {
  const storages = [
    (globalThis as { localStorage?: Storage }).localStorage,
    (globalThis as { sessionStorage?: Storage }).sessionStorage,
  ];

  for (const storage of storages) {
    if (!storage) {
      continue;
    }

    for (const key of keys) {
      try {
        const value = storage.getItem(key);

        if (typeof value === 'string' && value.trim()) {
          return value.trim();
        }
      } catch {
        continue;
      }
    }
  }

  return null;
}
