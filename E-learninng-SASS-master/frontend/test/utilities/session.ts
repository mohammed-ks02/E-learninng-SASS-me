import type { Page } from '@playwright/test';

export const SCHOOL_BASE_URL =
  process.env['PLAYWRIGHT_SCHOOL_BASE_URL'] ?? 'http://127.0.0.1:4200';
export const OPERATOR_BASE_URL =
  process.env['PLAYWRIGHT_OPERATOR_BASE_URL'] ?? 'http://127.0.0.1:4300';

export const TEST_TENANT_ID = '01ARZ3NDEKTSV4RRFFQ69G5FAV';
export const DEFAULT_STORAGE_KEYS = {
  accessToken: 'school-saas.access-token',
  tenantId: 'school-saas.tenant-id',
} as const;

export type TestAppId = 'school' | 'operator';
export type TestRoleProfile =
  | 'school-admin'
  | 'teacher'
  | 'accounting'
  | 'super-admin';

interface SessionProfile {
  actorId: string;
  roles: readonly string[];
  tenantId: string | null;
}

const SESSION_PROFILES: Record<TestRoleProfile, SessionProfile> = {
  'school-admin': {
    actorId: 'usr-school-admin-01',
    roles: ['SCHOOL_ADMIN'],
    tenantId: TEST_TENANT_ID,
  },
  teacher: {
    actorId: 'usr-teacher-01',
    roles: ['TEACHER'],
    tenantId: TEST_TENANT_ID,
  },
  accounting: {
    actorId: 'usr-accounting-01',
    roles: ['ACCOUNTING'],
    tenantId: TEST_TENANT_ID,
  },
  'super-admin': {
    actorId: 'usr-super-admin-01',
    roles: ['SUPER_ADMIN'],
    tenantId: null,
  },
};

interface SeedSessionOptions {
  appId: TestAppId;
  profile: TestRoleProfile;
  tenantId?: string | null;
}

interface OpenAppOptions extends SeedSessionOptions {
  path: string;
}

export async function openBackOfficePage(
  page: Page,
  options: OpenAppOptions,
): Promise<void> {
  await seedAuthenticatedSession(page, options);
  await page.goto(resolveAppUrl(options.appId, options.path), {
    waitUntil: 'domcontentloaded',
  });
}

export async function seedAuthenticatedSession(
  page: Page,
  options: SeedSessionOptions,
): Promise<void> {
  const profile = SESSION_PROFILES[options.profile];
  const tenantId =
    options.tenantId !== undefined ? options.tenantId : profile.tenantId;
  const accessToken = createTestJwt({
    sub: profile.actorId,
    roles: profile.roles,
    tenant_id: tenantId,
  });

  await page.addInitScript(
    ({
      storageKeys,
      accessToken,
      tenantId,
    }: {
      storageKeys: typeof DEFAULT_STORAGE_KEYS;
      accessToken: string;
      tenantId: string | null;
    }) => {
      localStorage.clear();
      sessionStorage.clear();

      localStorage.setItem(storageKeys.accessToken, accessToken);

      if (tenantId) {
        localStorage.setItem(storageKeys.tenantId, tenantId);
      } else {
        localStorage.removeItem(storageKeys.tenantId);
      }
    },
    {
      storageKeys: DEFAULT_STORAGE_KEYS,
      accessToken,
      tenantId,
    },
  );
}

export function resolveAppUrl(appId: TestAppId, path: string): string {
  const normalizedPath = path.startsWith('/') ? path : `/${path}`;

  return `${appId === 'school' ? SCHOOL_BASE_URL : OPERATOR_BASE_URL}${normalizedPath}`;
}

export function actorIdFor(profile: TestRoleProfile): string {
  return SESSION_PROFILES[profile].actorId;
}

function createTestJwt(payload: Record<string, unknown>): string {
  return [
    encodeSegment({ alg: 'none', typ: 'JWT' }),
    encodeSegment(payload),
    '',
  ].join('.');
}

function encodeSegment(value: unknown): string {
  const serializedValue = JSON.stringify(value);
  return Buffer.from(serializedValue).toString('base64url');
}
