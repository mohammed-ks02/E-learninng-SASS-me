import {
  API_SERVICES,
  DEFAULT_API_PREFIX,
  DEFAULT_API_VERSION,
  DEFAULT_PAGE_SIZE,
  FRONTEND_APP_ACCESS_POLICIES,
  FRONTEND_APP_IDS,
  MAX_PAGE_SIZE,
  PLATFORM_ROLES,
} from './shared-models';

describe('shared-models', () => {
  it('exposes the supported frontend app ids', () => {
    expect(FRONTEND_APP_IDS).toEqual(['school', 'operator']);
  });

  it('keeps the documented platform roles available to both apps', () => {
    expect(PLATFORM_ROLES).toContain('SCHOOL_ADMIN');
    expect(PLATFORM_ROLES).toContain('SUPER_ADMIN');
  });

  it('exposes the canonical api conventions from the backend docs', () => {
    expect(API_SERVICES).toEqual([
      'tenant',
      'people',
      'sis',
      'learning',
      'finance',
      'comm',
      'audit',
    ]);
    expect(DEFAULT_API_PREFIX).toBe('/api');
    expect(DEFAULT_API_VERSION).toBe('v1');
    expect(DEFAULT_PAGE_SIZE).toBe(20);
    expect(MAX_PAGE_SIZE).toBe(100);
  });

  it('keeps the app-level access policies aligned with the workspace split', () => {
    expect(FRONTEND_APP_ACCESS_POLICIES.school.allowedRoles).toContain(
      'TEACHER',
    );
    expect(FRONTEND_APP_ACCESS_POLICIES.school.requiresTenantContext).toBe(
      true,
    );
    expect(FRONTEND_APP_ACCESS_POLICIES.operator.allowedRoles).toEqual([
      'SUPER_ADMIN',
    ]);
    expect(FRONTEND_APP_ACCESS_POLICIES.operator.scope).toBe('global');
  });
});
