import { InjectionToken } from '@angular/core';
import { FrontendAppId } from '@frontend/shared-models';

export type AuthValueResolver<T> = () => T;

export interface AuthSessionConfig {
  appId: FrontendAppId;
}

export const AUTH_SESSION_CONFIG = new InjectionToken<AuthSessionConfig>(
  'AUTH_SESSION_CONFIG',
);

export const AUTH_ACCESS_TOKEN_RESOLVER = new InjectionToken<
  AuthValueResolver<string | null | undefined>
>('AUTH_ACCESS_TOKEN_RESOLVER');

export const AUTH_TENANT_ID_RESOLVER = new InjectionToken<
  AuthValueResolver<string | null | undefined>
>('AUTH_TENANT_ID_RESOLVER');
