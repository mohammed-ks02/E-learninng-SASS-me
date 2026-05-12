import type { Page, Request, Route } from '@playwright/test';

export interface PaginatedEnvelopeOptions {
  page?: number;
  size?: number;
  totalElements?: number;
  totalPages?: number;
}

export interface ApiMockResponse {
  status?: number;
  body?: unknown;
  headers?: Record<string, string>;
}

export interface ApiMockRequestContext {
  readonly route: Route;
  readonly request: Request;
  readonly url: URL;
  readonly pathname: string;
  json<T>(): T | null;
  fulfillJson(body: unknown, status?: number): Promise<void>;
}

type ApiMockHandler = (
  context: ApiMockRequestContext,
) => Promise<ApiMockResponse | void> | ApiMockResponse | void;

type PathMatcher = string | RegExp;

interface RegisteredApiMock {
  method: string;
  path: PathMatcher;
  handler: ApiMockHandler;
}

export class ApiMockServer {
  private readonly routes: RegisteredApiMock[] = [];
  readonly unhandledRequests: string[] = [];

  private constructor(private readonly page: Page) {}

  static async install(page: Page): Promise<ApiMockServer> {
    const server = new ApiMockServer(page);
    await page.route('**/api/**', (route) => server.handleRoute(route));
    return server;
  }

  get(path: PathMatcher, handler: ApiMockHandler): void {
    this.routes.push({
      method: 'GET',
      path,
      handler,
    });
  }

  post(path: PathMatcher, handler: ApiMockHandler): void {
    this.routes.push({
      method: 'POST',
      path,
      handler,
    });
  }

  patch(path: PathMatcher, handler: ApiMockHandler): void {
    this.routes.push({
      method: 'PATCH',
      path,
      handler,
    });
  }

  describeUnhandledRequests(): string {
    return this.unhandledRequests.join('\n');
  }

  private async handleRoute(route: Route): Promise<void> {
    const request = route.request();
    const url = new URL(request.url());
    const pathname = url.pathname;
    const method = request.method().toUpperCase();
    const match = this.routes.find(
      (candidate) =>
        candidate.method === method && matchesPath(candidate.path, pathname),
    );

    if (!match) {
      const description = `${method} ${pathname}${url.search}`;
      this.unhandledRequests.push(description);
      await route.fulfill({
        status: 501,
        contentType: 'application/json',
        body: JSON.stringify({
          code: 'E2E_UNHANDLED_API_REQUEST',
          message: `No Playwright mock was registered for ${description}.`,
        }),
      });
      return;
    }

    let fulfilled = false;
    const context: ApiMockRequestContext = {
      route,
      request,
      url,
      pathname,
      json: <T>(): T | null => parseJsonPayload<T>(request.postData()),
      fulfillJson: async (body: unknown, status = 200): Promise<void> => {
        fulfilled = true;
        await route.fulfill({
          status,
          contentType: 'application/json',
          body: JSON.stringify(body),
        });
      },
    };
    const response = await match.handler(context);

    if (fulfilled) {
      return;
    }

    await route.fulfill({
      status: response?.status ?? 200,
      contentType: 'application/json',
      headers: response?.headers,
      body: JSON.stringify(response?.body ?? null),
    });
  }
}

export function createPaginatedEnvelope<T>(
  content: readonly T[],
  options: PaginatedEnvelopeOptions = {},
): {
  content: readonly T[];
  page: number;
  size: number;
  totalElements: number;
  totalPages: number;
} {
  const page = Math.max(0, Math.trunc(options.page ?? 0));
  const size = Math.max(1, Math.trunc(options.size ?? Math.max(content.length, 1)));
  const totalElements = Math.max(
    0,
    Math.trunc(options.totalElements ?? content.length),
  );
  const totalPages = Math.max(
    0,
    Math.trunc(
      options.totalPages ??
        (totalElements === 0 ? 0 : Math.ceil(totalElements / size)),
    ),
  );

  return {
    content,
    page,
    size,
    totalElements,
    totalPages,
  };
}

export function assertApiHeaders(
  request: Request,
  options: {
    tenantId?: string | null;
  } = {},
): void {
  const headers = request.headers();
  const authorization = headers['authorization'];
  const correlationId = headers['x-correlation-id'];
  const tenantHeader = headers['x-tenant-id'];

  if (!authorization || !authorization.startsWith('Bearer ')) {
    throw new Error(
      `Expected Authorization header on ${request.method()} ${request.url()}.`,
    );
  }

  if (!correlationId || !correlationId.trim()) {
    throw new Error(
      `Expected X-Correlation-Id header on ${request.method()} ${request.url()}.`,
    );
  }

  if (options.tenantId === undefined) {
    return;
  }

  if (options.tenantId === null) {
    if (tenantHeader) {
      throw new Error(
        `Did not expect X-Tenant-Id on ${request.method()} ${request.url()}, received ${tenantHeader}.`,
      );
    }

    return;
  }

  if (tenantHeader !== options.tenantId) {
    throw new Error(
      `Expected X-Tenant-Id ${options.tenantId} on ${request.method()} ${request.url()}, received ${tenantHeader ?? 'missing'}.`,
    );
  }
}

function matchesPath(path: PathMatcher, pathname: string): boolean {
  if (typeof path === 'string') {
    return path === pathname;
  }

  return path.test(pathname);
}

function parseJsonPayload<T>(payload: string | null): T | null {
  if (!payload) {
    return null;
  }

  return JSON.parse(payload) as T;
}
