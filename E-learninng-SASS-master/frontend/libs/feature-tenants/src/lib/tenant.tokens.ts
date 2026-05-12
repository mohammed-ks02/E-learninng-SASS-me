import { InjectionToken, Provider } from '@angular/core';
import { TenantWorkspaceEntryPoint } from './tenant.models';

export interface TenantWorkspaceOptions {
  entryPoint: TenantWorkspaceEntryPoint;
}

export const TENANT_WORKSPACE_OPTIONS =
  new InjectionToken<TenantWorkspaceOptions>('TENANT_WORKSPACE_OPTIONS');

export function provideTenantWorkspace(
  options: TenantWorkspaceOptions,
): Provider[] {
  return [
    {
      provide: TENANT_WORKSPACE_OPTIONS,
      useValue: options,
    },
  ];
}
