import { HttpContextToken } from '@angular/common/http';
import { InjectionToken } from '@angular/core';
import { ApiClientConfig } from '@frontend/shared-models';

export type ApiValueResolver<T> = () => T;

export const API_CLIENT_CONFIG = new InjectionToken<ApiClientConfig>(
  'API_CLIENT_CONFIG',
);

export const API_ACCESS_TOKEN_RESOLVER = new InjectionToken<
  ApiValueResolver<string | null | undefined>
>('API_ACCESS_TOKEN_RESOLVER');

export const API_TENANT_ID_RESOLVER = new InjectionToken<
  ApiValueResolver<string | null | undefined>
>('API_TENANT_ID_RESOLVER');

export const API_CORRELATION_ID_FACTORY = new InjectionToken<
  ApiValueResolver<string>
>('API_CORRELATION_ID_FACTORY');

export const BYPASS_API_CLIENT = new HttpContextToken<boolean>(() => false);
