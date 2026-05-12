import { routeAccessGuard } from '@frontend/auth';
import { Route } from '@angular/router';
import { AuditWorkspacePageComponent, provideAuditWorkspace } from '@frontend/feature-audit';
import {
  provideTenantWorkspace,
  TenantsWorkspacePageComponent,
} from '@frontend/feature-tenants';
import { FeaturePageComponent } from '@frontend/shell';
import {
  buildAccessDeniedPageData,
  buildFeaturePageData,
  buildOverviewPageData,
  createRouteAccessRequirement,
  flattenFeatures,
  getDefaultRoute,
} from '@frontend/shared-utils';
import { FRONTEND_APP_ACCESS_POLICIES } from '@frontend/shared-models';
import { OPERATOR_WEB_DEFINITION } from './app.definition';

const defaultRoute = getDefaultRoute(OPERATOR_WEB_DEFINITION);
const appAccessPolicy = FRONTEND_APP_ACCESS_POLICIES[OPERATOR_WEB_DEFINITION.id];

export const appRoutes: Route[] = [
  {
    path: '',
    pathMatch: 'full',
    redirectTo: defaultRoute,
  },
  {
    path: 'access-denied',
    component: FeaturePageComponent,
    title: `Access denied | ${OPERATOR_WEB_DEFINITION.logicalName}`,
    data: {
      page: buildAccessDeniedPageData(OPERATOR_WEB_DEFINITION),
    },
  },
  ...flattenFeatures(OPERATOR_WEB_DEFINITION).map(({ section, feature }) => ({
    path: feature.slug,
    component: resolveRouteComponent(feature.slug, defaultRoute),
    canActivate: [routeAccessGuard],
    title: `${feature.title} | ${OPERATOR_WEB_DEFINITION.logicalName}`,
    data: {
      access: createRouteAccessRequirement(
        OPERATOR_WEB_DEFINITION.id,
        feature.roles,
        appAccessPolicy.requiresTenantContext,
        defaultRoute,
      ),
      ...(usesCustomRouteComponent(feature.slug)
        ? {}
        : {
            page:
              feature.slug === defaultRoute
                ? buildOverviewPageData(OPERATOR_WEB_DEFINITION)
                : buildFeaturePageData(OPERATOR_WEB_DEFINITION, section, feature),
          }),
    },
    providers: resolveRouteProviders(feature.slug),
  })),
  {
    path: '**',
    redirectTo: defaultRoute,
  },
];

function resolveRouteComponent(featureSlug: string, overviewSlug: string) {
  if (featureSlug === 'audit') {
    return AuditWorkspacePageComponent;
  }

  if (featureSlug === 'tenants' || featureSlug === 'lifecycle') {
    return TenantsWorkspacePageComponent;
  }

  if (featureSlug === overviewSlug) {
    return FeaturePageComponent;
  }

  return FeaturePageComponent;
}

function usesCustomRouteComponent(featureSlug: string): boolean {
  return (
    featureSlug === 'audit' ||
    featureSlug === 'tenants' ||
    featureSlug === 'lifecycle'
  );
}

function resolveRouteProviders(featureSlug: string) {
  if (featureSlug === 'audit') {
    return provideAuditWorkspace({
      appId: 'operator',
    });
  }

  if (featureSlug === 'tenants') {
    return provideTenantWorkspace({
      entryPoint: 'provisioning',
    });
  }

  if (featureSlug === 'lifecycle') {
    return provideTenantWorkspace({
      entryPoint: 'lifecycle',
    });
  }

  return [];
}
