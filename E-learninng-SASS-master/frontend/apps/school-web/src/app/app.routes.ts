import { routeAccessGuard } from '@frontend/auth';
import { Route } from '@angular/router';
import { AcademicStructurePageComponent } from '@frontend/feature-academic-structure';
import { AuditWorkspacePageComponent, provideAuditWorkspace } from '@frontend/feature-audit';
import { AdmissionsWorkspacePageComponent } from '@frontend/feature-admissions';
import { AttendanceWorkspacePageComponent } from '@frontend/feature-attendance';
import { CommunicationWorkspacePageComponent } from '@frontend/feature-communication';
import { SchoolDashboardPageComponent } from '@frontend/feature-dashboard';
import { FinanceWorkspacePageComponent } from '@frontend/feature-finance';
import { LearningWorkspacePageComponent } from '@frontend/feature-learning';
import { FeaturePageComponent } from '@frontend/shell';
import {
  buildAccessDeniedPageData,
  buildFeaturePageData,
  createRouteAccessRequirement,
  flattenFeatures,
  getDefaultRoute,
} from '@frontend/shared-utils';
import { FRONTEND_APP_ACCESS_POLICIES } from '@frontend/shared-models';
import { SCHOOL_WEB_DEFINITION } from './app.definition';

const defaultRoute = getDefaultRoute(SCHOOL_WEB_DEFINITION);
const appAccessPolicy = FRONTEND_APP_ACCESS_POLICIES[SCHOOL_WEB_DEFINITION.id];

export const appRoutes: Route[] = [
  {
    path: '',
    pathMatch: 'full',
    redirectTo: defaultRoute,
  },
  {
    path: 'access-denied',
    component: FeaturePageComponent,
    title: `Access denied | ${SCHOOL_WEB_DEFINITION.logicalName}`,
    data: {
      page: buildAccessDeniedPageData(SCHOOL_WEB_DEFINITION),
    },
  },
  ...flattenFeatures(SCHOOL_WEB_DEFINITION).map(({ section, feature }) => ({
    path: feature.slug,
    component: resolveRouteComponent(feature.slug, defaultRoute),
    canActivate: [routeAccessGuard],
    title: `${feature.title} | ${SCHOOL_WEB_DEFINITION.logicalName}`,
    data: {
      access: createRouteAccessRequirement(
        SCHOOL_WEB_DEFINITION.id,
        feature.roles,
        appAccessPolicy.requiresTenantContext,
        defaultRoute,
      ),
      ...(usesCustomRouteComponent(feature.slug, defaultRoute)
        ? {}
        : {
            page: buildFeaturePageData(SCHOOL_WEB_DEFINITION, section, feature),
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
  if (featureSlug === overviewSlug) {
    return SchoolDashboardPageComponent;
  }

  if (featureSlug === 'structure') {
    return AcademicStructurePageComponent;
  }

  if (featureSlug === 'admissions') {
    return AdmissionsWorkspacePageComponent;
  }

  if (featureSlug === 'attendance') {
    return AttendanceWorkspacePageComponent;
  }

  if (featureSlug === 'learning') {
    return LearningWorkspacePageComponent;
  }

  if (featureSlug === 'finance') {
    return FinanceWorkspacePageComponent;
  }

  if (featureSlug === 'communication') {
    return CommunicationWorkspacePageComponent;
  }

  if (featureSlug === 'audit') {
    return AuditWorkspacePageComponent;
  }

  return FeaturePageComponent;
}

function usesCustomRouteComponent(featureSlug: string, overviewSlug: string): boolean {
  return (
    featureSlug === overviewSlug ||
    featureSlug === 'structure' ||
    featureSlug === 'admissions' ||
    featureSlug === 'attendance' ||
    featureSlug === 'learning' ||
    featureSlug === 'finance' ||
    featureSlug === 'communication' ||
    featureSlug === 'audit'
  );
}

function resolveRouteProviders(featureSlug: string) {
  if (featureSlug === 'audit') {
    return provideAuditWorkspace({
      appId: 'school',
    });
  }

  return [];
}
