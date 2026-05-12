import { InjectionToken, Provider } from '@angular/core';
import { FrontendAppId } from '@frontend/shared-models';

export interface AuditWorkspaceOptions {
  appId: FrontendAppId;
}

export const AUDIT_WORKSPACE_OPTIONS = new InjectionToken<AuditWorkspaceOptions>(
  'AUDIT_WORKSPACE_OPTIONS',
);

export function provideAuditWorkspace(
  options: AuditWorkspaceOptions,
): Provider[] {
  return [
    {
      provide: AUDIT_WORKSPACE_OPTIONS,
      useValue: options,
    },
  ];
}
