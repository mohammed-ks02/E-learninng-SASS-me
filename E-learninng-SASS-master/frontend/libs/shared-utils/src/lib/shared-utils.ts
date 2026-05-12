import {
  ApiClientConfig,
  ApiErrorEnvelope,
  ApiPageRequest,
  ApiPageResult,
  ApiPaginatedResponse,
  ApiQueryParams,
  ApiQueryValue,
  ApiServiceName,
  ApiSortDescriptor,
  ApiValidationError,
  DEFAULT_API_PREFIX,
  DEFAULT_API_STORAGE_KEYS,
  DEFAULT_API_VERSION,
  DEFAULT_PAGE_SIZE,
  FeatureDescriptor,
  FeaturePageData,
  FeatureSection,
  FrontendAppId,
  FRONTEND_APP_ACCESS_POLICIES,
  FrontendDefinition,
  FrontendRuntimeConfig,
  MAX_PAGE_SIZE,
  NavSection,
  RouteAccessRequirement,
  ShellConfig,
} from '@frontend/shared-models';

export interface FlattenedFeature {
  section: FeatureSection;
  feature: FeatureDescriptor;
}

interface PaginationQueryOptions {
  defaultPageSize?: number;
  maxPageSize?: number;
}

const ULID_ALPHABET = '0123456789ABCDEFGHJKMNPQRSTVWXYZ';

export function flattenFeatures(
  definition: FrontendDefinition,
): FlattenedFeature[] {
  return definition.sections.flatMap((section) =>
    section.features.map((feature) => ({
      section,
      feature,
    })),
  );
}

export function getDefaultRoute(definition: FrontendDefinition): string {
  return flattenFeatures(definition)[0]?.feature.slug ?? '';
}

export function createNavSections(
  definition: FrontendDefinition,
): NavSection[] {
  const accessPolicy = FRONTEND_APP_ACCESS_POLICIES[definition.id];
  const defaultRoute = getDefaultRoute(definition);

  return definition.sections.map((section) => ({
    title: section.title,
    summary: section.summary,
    items: section.features.map((feature) => ({
      label: feature.title,
      path: feature.slug,
      service: feature.service,
      access: createRouteAccessRequirement(
        definition.id,
        feature.roles,
        accessPolicy.requiresTenantContext,
        defaultRoute,
      ),
    })),
  }));
}

export function createShellConfig(definition: FrontendDefinition): ShellConfig {
  const accessPolicy = FRONTEND_APP_ACCESS_POLICIES[definition.id];

  return {
    id: definition.id,
    scope: accessPolicy.scope,
    logicalName: definition.logicalName,
    title: definition.title,
    summary: definition.summary,
    audience: definition.audience,
    authRealm: definition.authRealm,
    gateway: definition.gateway,
    workspaceNote: definition.workspaceNote,
    theme: definition.theme,
    navSections: createNavSections(definition),
    metrics: definition.metrics,
  };
}

export function createRouteAccessRequirement(
  appId: FrontendAppId,
  allowedRoles: readonly FeatureDescriptor['roles'][number][],
  requiresTenantContext: boolean,
  fallbackPath?: string,
): RouteAccessRequirement {
  return {
    appId,
    allowedRoles,
    requiresTenantContext,
    fallbackPath,
  };
}

export function buildOverviewPageData(
  definition: FrontendDefinition,
): FeaturePageData {
  return {
    eyebrow: `${definition.logicalName} / workspace`,
    title: definition.title,
    summary: definition.summary,
    service: definition.gateway,
    rolesLabel: definition.audience,
    metrics: definition.metrics,
    panels: definition.sections.map((section) => ({
      title: section.title,
      body: section.summary,
      bullets: section.features.map(
        (feature) => `${feature.title}: ${feature.callout}`,
      ),
      badge: `${section.features.length} route${
        section.features.length === 1 ? '' : 's'
      }`,
    })),
  };
}

export function buildFeaturePageData(
  definition: FrontendDefinition,
  section: FeatureSection,
  feature: FeatureDescriptor,
): FeaturePageData {
  return {
    eyebrow: `${definition.logicalName} / ${section.title.toLowerCase()}`,
    title: feature.title,
    summary: feature.summary,
    service: feature.service,
    rolesLabel: feature.roles.join(', '),
    metrics: feature.metrics,
    panels: [
      {
        title: 'Frontend placeholder',
        body: feature.callout,
        bullets: feature.bullets,
        badge: 'route ready',
      },
      {
        title: 'Backend alignment',
        body: `This placeholder is reserved for ${feature.service} once real workflows are wired through ${definition.gateway}.`,
        bullets: [
          `Audience: ${feature.roles.join(', ')}`,
          `Realm: ${definition.authRealm}`,
          definition.workspaceNote,
        ],
        badge: section.title,
      },
    ],
  };
}

export function buildAccessDeniedPageData(
  definition: FrontendDefinition,
): FeaturePageData {
  return {
    eyebrow: `${definition.logicalName} / access control`,
    title: 'Access denied',
    summary:
      'This route is not available for the current UI session. Backend security remains the source of truth for every request.',
    service: definition.gateway,
    rolesLabel: definition.audience,
    metrics: [
      {
        label: 'UI RBAC',
        value: 'Advisory',
        note: 'Client guards help navigation, but do not replace server-side authorization.',
      },
      {
        label: 'Tenant scope',
        value: definition.id === 'school' ? 'Required' : 'Optional',
        note: 'School routes expect a resolved tenant context, while operator routes stay global.',
      },
      {
        label: 'Fallback',
        value: getDefaultRoute(definition) || 'overview',
        note: 'Authorized users are redirected to a safe in-app route when possible.',
      },
    ],
    panels: [
      {
        title: 'Why this happens',
        body: 'The current session does not meet the route role or tenant requirements for this app surface.',
        bullets: [
          `Expected app: ${definition.logicalName}`,
          `Audience baseline: ${definition.audience}`,
          definition.workspaceNote,
        ],
        badge: 'guarded route',
      },
      {
        title: 'Security note',
        body: 'Frontend guards keep navigation honest, but every backend call still enforces JWT, role, and tenant validation.',
        bullets: [
          'Do not rely on UI checks alone for security decisions.',
          'Use a valid tenant-scoped session for school-web routes.',
          'Use SUPER_ADMIN for operator-web routes.',
        ],
        badge: 'server enforced',
      },
    ],
  };
}

export function createApiClientConfig(
  appId: FrontendAppId,
  overrides: Partial<ApiClientConfig> = {},
): ApiClientConfig {
  return {
    appId,
    gatewayBaseUrl:
      overrides.gatewayBaseUrl ?? resolveGatewayBaseUrlFromRuntimeConfig(),
    apiPrefix: overrides.apiPrefix ?? DEFAULT_API_PREFIX,
    apiVersion: overrides.apiVersion ?? DEFAULT_API_VERSION,
    defaultPageSize: overrides.defaultPageSize ?? DEFAULT_PAGE_SIZE,
    maxPageSize: overrides.maxPageSize ?? MAX_PAGE_SIZE,
    servicePathOverrides: overrides.servicePathOverrides,
    allowDirectServiceUrls: overrides.allowDirectServiceUrls ?? false,
    storageKeys: {
      accessToken:
        overrides.storageKeys?.accessToken ??
        DEFAULT_API_STORAGE_KEYS.accessToken,
      tenantId:
        overrides.storageKeys?.tenantId ?? DEFAULT_API_STORAGE_KEYS.tenantId,
    },
  };
}

export function resolveGatewayBaseUrlFromRuntimeConfig(
  fallback = '',
): string {
  const runtimeConfig = readFrontendRuntimeConfig();

  return normalizeBaseUrl(runtimeConfig.gatewayBaseUrl ?? fallback);
}

export function readFrontendRuntimeConfig(): FrontendRuntimeConfig {
  const runtimeRaw = (globalThis as any).__frontendRuntimeConfig;
  const runtimeConfig = runtimeRaw && typeof runtimeRaw === 'object' ? { ...runtimeRaw } : {};

  // Production detection:
  // - Honor explicit `forceProduction` flag in runtime config for testability.
  // - Otherwise, treat non-localhost hostnames as production-like (deployed) environments.
  const isLocalDevHost = (() => {
    try {
      const hostname = (globalThis as any).location?.hostname ?? '';
      if (!hostname) {
        return false;
      }

      const n = hostname.toLowerCase();
      return (
        n === 'localhost' ||
        n === '127.0.0.1' ||
        n === '0.0.0.0' ||
        n === '::1' ||
        n.endsWith('.local') ||
        n.endsWith('.localhost')
      );
    } catch {
      return false;
    }
  })();

  const forceProduction = !!(runtimeRaw && (runtimeRaw as any).forceProduction);
  const runningInProdLike =
    forceProduction || (!!(globalThis as any).location?.hostname && !isLocalDevHost);

  // Enforce gateway-only routing in production-like environments by rejecting
  // any runtime-provided absolute service URLs. This prevents accidental or
  // malicious bypass of the API gateway when the app is deployed.
  if (runningInProdLike) {
    const rc = runtimeConfig as any;

    if (rc.allowDirectServiceUrls) {
      // If runtime wanted to enable direct service URLs in production, fail fast
      // if any absolute override is present. This is a security safeguard.
      const overrides = rc.servicePathOverrides as Record<string, unknown> | undefined;

      if (overrides && typeof overrides === 'object') {
        for (const [svc, value] of Object.entries(overrides)) {
          if (typeof value === 'string' && isAbsoluteUrl(value)) {
            throw new Error(
              `Rejected runtime configuration: absolute backend service URL override for '${svc}' is forbidden in production. Route traffic through the gateway instead.`,
            );
          }
        }
      }

      // Be defensive: disable direct service URLs in production-like runs.
      rc.allowDirectServiceUrls = false;
    }
  }

  return runtimeConfig as FrontendRuntimeConfig;
}

export function buildApiUrl(
  config: ApiClientConfig,
  service: ApiServiceName,
  resourcePath = '',
): string {
  const serviceRoot = resolveApiServiceRoot(config, service);

  if (isAbsoluteUrl(serviceRoot)) {
    return appendResourcePath(serviceRoot, resourcePath);
  }

  const gatewayBaseUrl = normalizeBaseUrl(config.gatewayBaseUrl);
  const routePath = appendResourcePath(serviceRoot, resourcePath);

  return gatewayBaseUrl ? `${gatewayBaseUrl}${routePath}` : routePath;
}

export function resolveApiServiceRoot(
  config: ApiClientConfig,
  service: ApiServiceName,
): string {
  const override = config.servicePathOverrides?.[service];

  if (hasText(override)) {
    const normalizedOverride = override.trim();

    if (isAbsoluteUrl(normalizedOverride)) {
      if (!config.allowDirectServiceUrls) {
        throw new Error(
          `Direct service URL override for ${service} is disabled. Route production frontend traffic through the gateway.`,
        );
      }

      return removeTrailingSlashes(normalizedOverride);
    }

    return ensureLeadingSlash(normalizedOverride);
  }

  return joinRouteParts(
    config.apiPrefix ?? DEFAULT_API_PREFIX,
    service,
    config.apiVersion ?? DEFAULT_API_VERSION,
  );
}

export function buildPaginationQuery(
  request: ApiPageRequest = {},
  extraParams: ApiQueryParams = {},
  options: PaginationQueryOptions = {},
): ApiQueryParams {
  const defaultPageSize = normalizePositiveInteger(
    options.defaultPageSize,
    DEFAULT_PAGE_SIZE,
  );
  const maxPageSize = normalizePositiveInteger(
    options.maxPageSize,
    MAX_PAGE_SIZE,
  );
  const page = Math.max(0, Math.trunc(request.page ?? 0));
  const size = Math.min(
    maxPageSize,
    Math.max(1, Math.trunc(request.size ?? defaultPageSize)),
  );
  const query: Record<string, ApiQueryValue> = {
    ...extraParams,
    page,
    size,
  };
  const sortValues = normalizeSort(request.sort);

  if (sortValues.length === 1) {
    query['sort'] = sortValues[0];
  } else if (sortValues.length > 1) {
    query['sort'] = sortValues;
  }

  return query;
}

export function createApiPageResult<T>(
  response: ApiPaginatedResponse<T>,
): ApiPageResult<T> {
  const content = Array.isArray(response.content) ? response.content : [];
  const page = Math.max(0, Math.trunc(response.page ?? 0));
  const size = Math.max(
    1,
    Math.trunc(response.size ?? (content.length || 1)),
  );
  const totalElements = Math.max(
    0,
    Math.trunc(response.totalElements ?? content.length),
  );
  const totalPages = Math.max(
    0,
    Math.trunc(response.totalPages ?? Math.ceil(totalElements / size)),
  );

  return {
    content,
    page,
    size,
    totalElements,
    totalPages,
    hasPrevious: page > 0,
    hasNext: page + 1 < totalPages,
    isEmpty: content.length === 0,
  };
}

export function isApiErrorEnvelope(value: unknown): value is ApiErrorEnvelope {
  if (!value || typeof value !== 'object') {
    return false;
  }

  const candidate = value as Record<string, unknown>;

  return (
    typeof candidate['code'] === 'string' &&
    typeof candidate['message'] === 'string' &&
    Array.isArray(candidate['validationErrors']) &&
    typeof candidate['correlationId'] === 'string' &&
    typeof candidate['timestamp'] === 'string'
  );
}

export function coerceApiValidationErrors(
  value: unknown,
): ApiValidationError[] {
  if (!Array.isArray(value)) {
    return [];
  }

  return value.flatMap((entry) => {
    if (!entry || typeof entry !== 'object') {
      return [];
    }

    const candidate = entry as Record<string, unknown>;
    const field = asOptionalString(candidate['field']);
    const message = asOptionalString(candidate['message']);

    if (!hasText(field) || !hasText(message)) {
      return [];
    }

    return [
      {
        field: field.trim(),
        message: message.trim(),
      },
    ];
  });
}

export function parseJwtPayload<T>(token: string): T | null {
  if (!hasText(token)) {
    return null;
  }

  const segments = token.split('.');

  if (segments.length < 2 || !hasText(segments[1])) {
    return null;
  }

  const decodedPayload = decodeBase64Url(segments[1]);

  if (!decodedPayload) {
    return null;
  }

  try {
    return JSON.parse(decodedPayload) as T;
  } catch {
    return null;
  }
}

export function extractTenantIdFromJwt(token: string): string | null {
  const payload = parseJwtPayload<Record<string, unknown>>(token);

  if (!payload) {
    return null;
  }

  return normalizeHeaderValue(payload['tenant_id'] ?? payload['tenantId']);
}

export function generateCorrelationId(now = Date.now()): string {
  return `${encodeTime(Math.max(now, 0))}${encodeRandomChars(16)}`;
}

function normalizeSort(sort: ApiPageRequest['sort']): readonly string[] {
  const descriptors = Array.isArray(sort)
    ? sort
    : sort
      ? [sort]
      : [];

  return descriptors.flatMap((descriptor) => serializeSort(descriptor));
}

function serializeSort(descriptor: ApiSortDescriptor): readonly string[] {
  const field = descriptor.field.trim();

  if (!field) {
    return [];
  }

  return [`${field},${descriptor.direction}`];
}

function normalizePositiveInteger(
  value: number | undefined,
  fallback: number,
): number {
  if (typeof value !== 'number' || Number.isNaN(value)) {
    return fallback;
  }

  return Math.max(1, Math.trunc(value));
}

function normalizeBaseUrl(baseUrl: string | undefined): string {
  if (!hasText(baseUrl)) {
    return '';
  }

  return removeTrailingSlashes(baseUrl.trim());
}

function appendResourcePath(basePath: string, resourcePath: string): string {
  if (!hasText(resourcePath)) {
    return removeTrailingSlashes(basePath);
  }

  return `${removeTrailingSlashes(basePath)}/${trimSlashes(resourcePath)}`;
}

function joinRouteParts(...parts: readonly string[]): string {
  const cleanedParts = parts.map(trimSlashes).filter(hasText);

  return cleanedParts.length === 0 ? '/' : `/${cleanedParts.join('/')}`;
}

function ensureLeadingSlash(path: string): string {
  const normalizedPath = trimSlashes(path);

  return normalizedPath ? `/${normalizedPath}` : '/';
}

function trimSlashes(value: string): string {
  return value.trim().replace(/^\/+|\/+$/g, '');
}

function removeTrailingSlashes(value: string): string {
  return value.replace(/\/+$/g, '');
}

function isAbsoluteUrl(value: string): boolean {
  return /^https?:\/\//.test(value);
}

function hasText(value: string | null | undefined): value is string {
  return typeof value === 'string' && value.trim().length > 0;
}

function asOptionalString(value: unknown): string | null {
  return typeof value === 'string' ? value : null;
}

function normalizeHeaderValue(value: unknown): string | null {
  const headerValue = asOptionalString(value);

  return hasText(headerValue) ? headerValue.trim() : null;
}

function decodeBase64Url(value: string): string | null {
  const normalizedValue = value.replace(/-/g, '+').replace(/_/g, '/');
  const paddedValue =
    normalizedValue + '='.repeat((4 - (normalizedValue.length % 4)) % 4);
  const globalBuffer = globalThis as {
    Buffer?: {
      from: (
        input: string,
        encoding: string,
      ) => { toString: (outputEncoding: string) => string };
    };
  };

  if (globalBuffer.Buffer) {
    return globalBuffer.Buffer.from(paddedValue, 'base64').toString('utf-8');
  }

  const atobFn = (globalThis as { atob?: (data: string) => string }).atob;

  if (typeof atobFn !== 'function') {
    return null;
  }

  try {
    const binaryValue = atobFn(paddedValue);

    return decodeURIComponent(
      Array.from(binaryValue)
        .map((character) =>
          `%${character.charCodeAt(0).toString(16).padStart(2, '0')}`,
        )
        .join(''),
    );
  } catch {
    return null;
  }
}

function createRandomBytes(length: number): Uint8Array {
  const bytes = new Uint8Array(length);
  const cryptoApi = globalThis as {
    crypto?: { getRandomValues: (array: Uint8Array) => Uint8Array };
  };

  if (cryptoApi.crypto?.getRandomValues) {
    return cryptoApi.crypto.getRandomValues(bytes);
  }

  for (let index = 0; index < bytes.length; index += 1) {
    bytes[index] = Math.floor(Math.random() * 256);
  }

  return bytes;
}

function encodeTime(value: number): string {
  let remainingValue = Math.floor(value);
  let encodedValue = '';

  for (let index = 0; index < 10; index += 1) {
    encodedValue = ULID_ALPHABET[remainingValue % 32] + encodedValue;
    remainingValue = Math.floor(remainingValue / 32);
  }

  return encodedValue;
}

function encodeRandomChars(length: number): string {
  const bytes = createRandomBytes(length);

  return Array.from(bytes, (byte) => ULID_ALPHABET[byte % ULID_ALPHABET.length]).join('');
}
