import { FrontendDefinition } from '@frontend/shared-models';
import {
  buildApiUrl,
  buildFeaturePageData,
  buildPaginationQuery,
  buildOverviewPageData,
  createApiClientConfig,
  createApiPageResult,
  createNavSections,
  createShellConfig,
  extractTenantIdFromJwt,
  getDefaultRoute,
} from './shared-utils';
import {
  createTestApiPageResult,
  createTestJwt,
  createTestSessionSnapshot,
} from './testing/frontend-test-utils';

const definition: FrontendDefinition = {
  id: 'school',
  logicalName: 'school-web',
  title: 'School Backoffice',
  summary: 'School-facing workspace.',
  audience: 'SCHOOL_ADMIN, DIRECTION',
  authRealm: 'school-saas',
  gateway: 'Gateway on localhost:8090',
  workspaceNote: 'Tenant isolation stays server-side.',
  theme: {
    accent: '#0f766e',
    accentSoft: '#ccfbf1',
    accentStrong: '#134e4a',
    highlight: '#f59e0b',
    surface: '#f8fafc',
    ink: '#0f172a',
  },
  metrics: [
    {
      label: 'Routes',
      value: '2',
      note: 'Overview plus one feature placeholder',
    },
  ],
  sections: [
    {
      title: 'Workspace',
      summary: 'Shared navigation shell.',
      features: [
        {
          slug: 'overview',
          title: 'Overview',
          summary: 'Landing route.',
          service: 'gateway',
          roles: ['SCHOOL_ADMIN'],
          bullets: ['No mock payloads'],
          callout: 'Top-level landing page.',
          metrics: [
            {
              label: 'Roles',
              value: '1',
              note: 'School admin only in this sample',
            },
          ],
        },
      ],
    },
  ],
};

describe('shared-utils', () => {
  it('builds the shell config and nav from the provided definition', () => {
    const shellConfig = createShellConfig(definition);

    expect(shellConfig.logicalName).toBe('school-web');
    expect(shellConfig.scope).toBe('tenant');
    expect(createNavSections(definition)[0]?.items[0]?.path).toBe('overview');
    expect(
      createNavSections(definition)[0]?.items[0]?.access.requiresTenantContext,
    ).toBe(true);
    expect(getDefaultRoute(definition)).toBe('overview');
  });

  it('creates placeholder page data for overview and feature routes', () => {
    const overview = buildOverviewPageData(definition);
    const feature = buildFeaturePageData(
      definition,
      definition.sections[0],
      definition.sections[0].features[0],
    );

    expect(overview.title).toBe('School Backoffice');
    expect(feature.service).toBe('gateway');
    expect(feature.panels[0]?.title).toBe('Frontend placeholder');
  });

  it('builds canonical api urls and paginated query params', () => {
    const config = createApiClientConfig('school', {
      gatewayBaseUrl: 'http://localhost:8090/',
    });
    const query = buildPaginationQuery(
      {
        page: 2,
        size: 250,
        sort: { field: 'createdAt', direction: 'desc' },
      },
      {
        targetClassId: '01CLASS',
      },
    );

    expect(buildApiUrl(config, 'comm', 'announcements')).toBe(
      'http://localhost:8090/api/comm/v1/announcements',
    );
    expect(query).toEqual({
      page: 2,
      size: 100,
      sort: 'createdAt,desc',
      targetClassId: '01CLASS',
    });
  });

  it('blocks absolute service overrides unless a test or dev caller opts in explicitly', () => {
    const config = createApiClientConfig('school', {
      gatewayBaseUrl: 'https://school.example',
      servicePathOverrides: {
        learning: 'http://learning-service:8085',
      },
    });

    expect(() => buildApiUrl(config, 'learning', 'assessments')).toThrow(
      /Route production frontend traffic through the gateway/,
    );

    const devConfig = createApiClientConfig('school', {
      allowDirectServiceUrls: true,
      servicePathOverrides: {
        learning: 'http://localhost:8085',
      },
    });

    expect(buildApiUrl(devConfig, 'learning', 'assessments')).toBe(
      'http://localhost:8085/assessments',
    );
  });

  it('maps paginated responses and derives tenant ids from jwt payloads', () => {
    const page = createApiPageResult({
      content: [{ id: '01ITEM' }],
      page: 1,
      size: 20,
      totalElements: 45,
      totalPages: 3,
    });
    const token =
      'eyJhbGciOiJub25lIn0.eyJ0ZW5hbnRfaWQiOiIwMUEyQjNDNEQ1RTZG' +
      'N0g4STlKSktMTU5PUFEifQ.';

    expect(page.hasNext).toBe(true);
    expect(page.hasPrevious).toBe(true);
    expect(extractTenantIdFromJwt(token)).toBe('01A2B3C4D5E6F7H8I9JJKLMNOPQ');
  });

  it('provides reusable test helpers for jwt, session, and paginated mock setup', () => {
    const jwt = createTestJwt({
      sub: 'teacher-1',
      tenant_id: 'tenant-1',
      realm_access: {
        roles: ['TEACHER'],
      },
    });
    const session = createTestSessionSnapshot({
      appId: 'operator',
      tenantId: null,
    });
    const page = createTestApiPageResult([{ id: 'invoice-1' }], {
      page: 1,
      size: 5,
      totalElements: 12,
    });

    expect(extractTenantIdFromJwt(jwt)).toBe('tenant-1');
    expect(session.activeTenant.scope).toBe('global');
    expect(page.hasPrevious).toBe(true);
    expect(page.hasNext).toBe(true);
  });

  it('rejects runtime absolute service overrides in production-like environment', () => {
    const originalRuntime = (globalThis as any).__frontendRuntimeConfig;
    const originalLocation = (globalThis as any).location;

    try {
      (globalThis as any).__frontendRuntimeConfig = {
        gatewayBaseUrl: 'https://gateway.example',
        allowDirectServiceUrls: true,
        servicePathOverrides: {
          learning: 'http://evil.example:8085',
        },
        // test hook: force production behaviour regardless of environment
        forceProduction: true,
      };

      const config = createApiClientConfig('school');

      expect(() => buildApiUrl(config, 'learning', 'assessments')).toThrow(
        /forbidden in production/i,
      );
    } finally {
      (globalThis as any).__frontendRuntimeConfig = originalRuntime;
      if (originalLocation !== undefined) {
        Object.defineProperty(globalThis, 'location', {
          value: originalLocation,
          configurable: true,
        });
      }
    }
  });

  it('allows direct service overrides on localhost when explicitly opted-in', () => {
    const originalRuntime = (globalThis as any).__frontendRuntimeConfig;
    const originalLocation = (globalThis as any).location;

    try {
      (globalThis as any).__frontendRuntimeConfig = {
        gatewayBaseUrl: 'http://localhost:8090',
        allowDirectServiceUrls: true,
        servicePathOverrides: {
          learning: 'http://localhost:8085',
        },
      };

      // simulate running on localhost
      Object.defineProperty(globalThis, 'location', {
        value: { hostname: 'localhost' },
        configurable: true,
      });

      const config = createApiClientConfig('school');

      expect(buildApiUrl(config, 'learning', 'assessments')).toBe(
        'http://localhost:8085/assessments',
      );
    } finally {
      (globalThis as any).__frontendRuntimeConfig = originalRuntime;
      if (originalLocation !== undefined) {
        Object.defineProperty(globalThis, 'location', {
          value: originalLocation,
          configurable: true,
        });
      } else {
        try {
          // delete fallback for environments where location is not writable
          delete (globalThis as any).location;
        } catch {}
      }
    }
  });
});
