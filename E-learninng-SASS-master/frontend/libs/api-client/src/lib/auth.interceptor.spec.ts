import {
  HttpClient,
  HttpContext,
  provideHttpClient,
  withInterceptors,
} from '@angular/common/http';
import {
  HttpTestingController,
  provideHttpClientTesting,
} from '@angular/common/http/testing';
import { TestBed } from '@angular/core/testing';
import { createApiClientConfig } from '@frontend/shared-utils';
import {
  API_ACCESS_TOKEN_RESOLVER,
  API_CLIENT_CONFIG,
  BYPASS_API_CLIENT,
} from './api-client.tokens';
import { ApiConfigService } from './api-config.service';
import { authInterceptor } from './interceptors/auth.interceptor';

describe('authInterceptor', () => {
  let http: HttpClient;
  let httpMock: HttpTestingController;

  beforeEach(() => {
    TestBed.configureTestingModule({
      providers: [
        ApiConfigService,
        {
          provide: API_CLIENT_CONFIG,
          useValue: createApiClientConfig('school', {
            gatewayBaseUrl: 'http://localhost:8090',
          }),
        },
        {
          provide: API_ACCESS_TOKEN_RESOLVER,
          useValue: () => 'tenant-admin-token',
        },
        provideHttpClient(withInterceptors([authInterceptor])),
        provideHttpClientTesting(),
      ],
    });

    http = TestBed.inject(HttpClient);
    httpMock = TestBed.inject(HttpTestingController);
  });

  afterEach(() => {
    httpMock.verify();
  });

  it('adds the bearer token to api requests', () => {
    http.get('http://localhost:8090/api/tenant/v1/tenants').subscribe();

    const request = httpMock.expectOne(
      'http://localhost:8090/api/tenant/v1/tenants',
    );

    expect(request.request.headers.get('Authorization')).toBe(
      'Bearer tenant-admin-token',
    );

    request.flush({});
  });

  it('ignores non-api requests', () => {
    http.get('/assets/app-config.json').subscribe();

    const request = httpMock.expectOne('/assets/app-config.json');

    expect(request.request.headers.has('Authorization')).toBe(false);

    request.flush({});
  });

  it('keeps an existing authorization header untouched', () => {
    http
      .get('http://localhost:8090/api/tenant/v1/tenants', {
        headers: {
          Authorization: 'Bearer upstream-token',
        },
      })
      .subscribe();

    const request = httpMock.expectOne(
      'http://localhost:8090/api/tenant/v1/tenants',
    );

    expect(request.request.headers.get('Authorization')).toBe(
      'Bearer upstream-token',
    );

    request.flush({});
  });

  it('skips authorization when the request explicitly bypasses the api client', () => {
    http
      .get('http://localhost:8090/api/tenant/v1/tenants', {
        context: new HttpContext().set(BYPASS_API_CLIENT, true),
      })
      .subscribe();

    const request = httpMock.expectOne(
      'http://localhost:8090/api/tenant/v1/tenants',
    );

    expect(request.request.headers.has('Authorization')).toBe(false);

    request.flush({});
  });
});
