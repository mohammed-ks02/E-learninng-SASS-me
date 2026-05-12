import { isPlatformBrowser } from '@angular/common';
import { PLATFORM_ID, inject } from '@angular/core';
import { CanActivateFn, Router } from '@angular/router';
import { RouteAccessRequirement } from '@frontend/shared-models';
import { AuthSessionFacade } from './auth-session.facade';
import { evaluateRouteAccess } from './role-helpers';

export const routeAccessGuard: CanActivateFn = (route, state) => {
  const platformId = inject(PLATFORM_ID);

  if (!isPlatformBrowser(platformId)) {
    return true;
  }

  const router = inject(Router);
  const authSession = inject(AuthSessionFacade);

  if (!authSession.isResolved()) {
    authSession.initialize();
  }

  const accessRequirement = route.data['access'] as
    | RouteAccessRequirement
    | undefined;

  if (!accessRequirement) {
    return true;
  }

  const accessDecision = evaluateRouteAccess(
    authSession.session(),
    accessRequirement,
  );

  if (accessDecision.allowed) {
    return true;
  }

  if (
    accessDecision.reason === 'route-role' &&
    accessRequirement.fallbackPath &&
    accessRequirement.fallbackPath !== route.routeConfig?.path
  ) {
    return router.createUrlTree(['/', accessRequirement.fallbackPath]);
  }

  return router.createUrlTree(['/access-denied'], {
    queryParams: {
      from: state.url,
    },
  });
};
