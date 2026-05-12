import { Injectable, computed, inject } from '@angular/core';
import { AuthSessionFacade } from './auth-session.facade';

@Injectable({
  providedIn: 'root',
})
export class TenantContextService {
  private readonly authSession = inject(AuthSessionFacade);

  readonly context = computed(() => this.authSession.activeTenant());
  readonly tenantId = computed(() => this.authSession.activeTenant().tenantId);

  setActiveTenantId(tenantId: string | null): void {
    this.authSession.setActiveTenantId(tenantId);
  }

  clear(): void {
    this.authSession.setActiveTenantId(null);
  }
}
