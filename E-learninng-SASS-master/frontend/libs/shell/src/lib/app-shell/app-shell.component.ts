import { isPlatformBrowser } from '@angular/common';
import { Component, PLATFORM_ID, computed, inject, input } from '@angular/core';
import { RouterLink, RouterLinkActive, RouterOutlet } from '@angular/router';
import {
  AuthSessionFacade,
  TenantContextService,
  describeRoles,
  describeTenantContext,
  filterNavSectionsByAccess,
} from '@frontend/auth';
import { ShellConfig } from '@frontend/shared-models';
import { StatCardComponent } from '@frontend/ui';

@Component({
  selector: 'lib-app-shell',
  imports: [RouterLink, RouterLinkActive, RouterOutlet, StatCardComponent],
  templateUrl: './app-shell.component.html',
  styleUrl: './app-shell.component.css',
})
export class AppShellComponent {
  readonly config = input.required<ShellConfig>();

  private readonly platformId = inject(PLATFORM_ID);
  private readonly authSession = inject(AuthSessionFacade);
  private readonly tenantContext = inject(TenantContextService);

  readonly navSections = computed(() => {
    const shellConfig = this.config();

    if (!isPlatformBrowser(this.platformId)) {
      return shellConfig.navSections;
    }

    return filterNavSectionsByAccess(
      shellConfig.navSections,
      this.authSession.session(),
    );
  });

  readonly sessionRolesLabel = computed(() =>
    describeRoles(this.authSession.roles()),
  );

  readonly tenantContextLabel = computed(() =>
    describeTenantContext(this.tenantContext.context()),
  );
}
