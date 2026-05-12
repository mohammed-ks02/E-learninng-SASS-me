import {
  HttpClient,
  HttpContext,
  HttpHeaders,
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
  API_CLIENT_CONFIG,
  API_CORRELATION_ID_FACTORY,
  API_TENANT_ID_RESOLVER,
  BYPASS_API_CLIENT,
} from './api-client.tokens';
import { ApiConfigService } from './api-config.service';
import { requestContextInterceptor } from './interceptors/request-context.interceptor';

describe('requestContextInterceptor', () => {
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
          provide: API_TENANT_ID_RESOLVER,
          useValue: () => '01ARZ3NDEKTSV4RRFFQ69G5FAV',
        },
        {
          provide: API_CORRELATION_ID_FACTORY,
          useValue: () => '01JQ9V8QG5M3F0C7K2W4Y6N8TP',
        },
        provideHttpClient(withInterceptors([requestContextInterceptor])),
        provideHttpClientTesting(),
      ],
    });

    http = TestBed.inject(HttpClient);
    httpMock = TestBed.inject(HttpTestingController);
  });

  afterEach(() => {
    httpMock.verify();
  });

  it('adds tenant and correlation headers to api requests', () => {
    http.get('http://localhost:8090/api/people/v1/profiles').subscribe();

    const request = httpMock.expectOne(
      'http://localhost:8090/api/people/v1/profiles',
    );

    expect(request.request.headers.get('X-Tenant-Id')).toBe(
      '01ARZ3NDEKTSV4RRFFQ69G5FAV',
    );
    expect(request.request.headers.get('X-Correlation-Id')).toBe(
      '01JQ9V8QG5M3F0C7K2W4Y6N8TP',
    );

    request.flush({});
  });

  it('keeps an existing correlation id header untouched', () => {
    http
      .get('http://localhost:8090/api/audit/v1/logs', {
        headers: new HttpHeaders({
          'X-Correlation-Id': '01EXISTINGCORRELATIONID0000',
        }),
      })
      .subscribe();

    const request = httpMock.expectOne('http://localhost:8090/api/audit/v1/logs');

    expect(request.request.headers.get('X-Correlation-Id')).toBe(
      '01EXISTINGCORRELATIONID0000',
    );

    request.flush({});
  });

  it('adds only a correlation id when the tenant resolver returns no active tenant', () => {
    TestBed.resetTestingModule();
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
          provide: API_TENANT_ID_RESOLVER,
          useValue: () => null,
        },
        {
          provide: API_CORRELATION_ID_FACTORY,
          useValue: () => '01JQ9V8QG5M3F0C7K2W4Y6N8TP',
        },
        provideHttpClient(withInterceptors([requestContextInterceptor])),
        provideHttpClientTesting(),
      ],
    });

    http = TestBed.inject(HttpClient);
    httpMock = TestBed.inject(HttpTestingController);

    http.get('http://localhost:8090/api/people/v1/profiles').subscribe();

    const request = httpMock.expectOne(
      'http://localhost:8090/api/people/v1/profiles',
    );

    expect(request.request.headers.has('X-Tenant-Id')).toBe(false);
    expect(request.request.headers.get('X-Correlation-Id')).toBe(
      '01JQ9V8QG5M3F0C7K2W4Y6N8TP',
    );

    request.flush({});
  });

  it('skips request context injection when the request bypasses the api client', () => {
    http
      .get('http://localhost:8090/api/audit/v1/logs', {
        context: new HttpContext().set(BYPASS_API_CLIENT, true),
      })
      .subscribe();

    const request = httpMock.expectOne('http://localhost:8090/api/audit/v1/logs');

    expect(request.request.headers.has('X-Tenant-Id')).toBe(false);
    expect(request.request.headers.has('X-Correlation-Id')).toBe(false);

    request.flush({});
  });
});
