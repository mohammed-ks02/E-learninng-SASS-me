import {
  ENVIRONMENT_INITIALIZER,
  EnvironmentProviders,
  inject,
  makeEnvironmentProviders,
} from '@angular/core';
import { DEFAULT_API_STORAGE_KEYS, FrontendAppId } from '@frontend/shared-models';
import { extractTenantIdFromJwt } from '@frontend/shared-utils';
import { AuthSessionFacade } from './auth-session.facade';
import {
  AUTH_ACCESS_TOKEN_RESOLVER,
  AUTH_SESSION_CONFIG,
  AUTH_TENANT_ID_RESOLVER,
  AuthValueResolver,
} from './auth.tokens';

export interface AuthSessionProviderOptions {
  appId: FrontendAppId;
  accessTokenResolver?: AuthValueResolver<string | null | undefined>;
  tenantIdResolver?: AuthValueResolver<string | null | undefined>;
}

export function provideAuthSession(
  options: AuthSessionProviderOptions,
): EnvironmentProviders {
  const accessTokenResolver =
    options.accessTokenResolver ?? createBrowserAccessTokenResolver();
  const tenantIdResolver =
    options.tenantIdResolver ??
    createBrowserTenantResolver(accessTokenResolver);

  return makeEnvironmentProviders([
    {
      provide: AUTH_SESSION_CONFIG,
      useValue: {
        appId: options.appId,
      },
    },
    {
      provide: AUTH_ACCESS_TOKEN_RESOLVER,
      useValue: accessTokenResolver,
    },
    {
      provide: AUTH_TENANT_ID_RESOLVER,
      useValue: tenantIdResolver,
    },
    {
      provide: ENVIRONMENT_INITIALIZER,
      multi: true,
      useValue: () => {
        const sessionFacade = inject(AuthSessionFacade);
        sessionFacade.initialize();
      },
    },
  ]);
}

export function createBrowserAccessTokenResolver(): AuthValueResolver<
  string | null
> {
  return () => readStoredValue(DEFAULT_API_STORAGE_KEYS.accessToken);
}

export function createBrowserTenantResolver(
  accessTokenResolver: AuthValueResolver<string | null | undefined>,
): AuthValueResolver<string | null> {
  return () => {
    const storedTenantId = readStoredValue(DEFAULT_API_STORAGE_KEYS.tenantId);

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
