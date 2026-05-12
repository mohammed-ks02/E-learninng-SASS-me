import { TestRequest } from '@angular/common/http/testing';
import {
  HttpTestingController,
  provideHttpClientTesting,
} from '@angular/common/http/testing';
import { TestBed } from '@angular/core/testing';
import { createApiClientConfig } from '@frontend/shared-utils';
import { provideApiClient } from './api-client.providers';
import { ApiClientService } from './api-client.service';

describe('ApiClientService', () => {
  let service: ApiClientService;
  let httpMock: HttpTestingController;

  beforeEach(() => {
    TestBed.configureTestingModule({
      providers: [
        provideApiClient({
          config: createApiClientConfig('school', {
            gatewayBaseUrl: 'http://localhost:8090',
          }),
          accessTokenResolver: () => 'tenant-admin-token',
          tenantIdResolver: () => '01ARZ3NDEKTSV4RRFFQ69G5FAV',
          correlationIdFactory: () => '01JQ9V8QG5M3F0C7K2W4Y6N8TP',
        }),
        provideHttpClientTesting(),
      ],
    });

    service = TestBed.inject(ApiClientService);
    httpMock = TestBed.inject(HttpTestingController);
  });

  afterEach(() => {
    httpMock.verify();
  });

  it('builds paginated list requests and maps the response metadata', () => {
    let receivedPage:
      | {
          content: readonly { id: string }[];
          hasNext: boolean;
          hasPrevious: boolean;
          isEmpty: boolean;
          page: number;
          size: number;
          totalElements: number;
          totalPages: number;
        }
      | undefined;

    service
      .getPage<{ id: string }>(
        'comm',
        'announcements',
        {
          page: 1,
          size: 250,
          sort: { field: 'createdAt', direction: 'desc' },
        },
        {
          params: {
            targetClassId: '01CLASSGROUP',
          },
        },
      )
      .subscribe((page) => {
        receivedPage = page;
      });

    const request = httpMock.expectOne(
      (pendingRequest: TestRequest['request']) =>
        pendingRequest.method === 'GET' &&
        pendingRequest.url === 'http://localhost:8090/api/comm/v1/announcements',
    );

    expect(request.request.params.get('page')).toBe('1');
    expect(request.request.params.get('size')).toBe('100');
    expect(request.request.params.get('sort')).toBe('createdAt,desc');
    expect(request.request.params.get('targetClassId')).toBe('01CLASSGROUP');
    expect(request.request.headers.get('Authorization')).toBe(
      'Bearer tenant-admin-token',
    );
    expect(request.request.headers.get('X-Tenant-Id')).toBe(
      '01ARZ3NDEKTSV4RRFFQ69G5FAV',
    );
    expect(request.request.headers.get('X-Correlation-Id')).toBe(
      '01JQ9V8QG5M3F0C7K2W4Y6N8TP',
    );

    request.flush({
      content: [{ id: '01ITEM' }],
      page: 1,
      size: 100,
      totalElements: 145,
      totalPages: 2,
    });

    expect(receivedPage).toEqual({
      content: [{ id: '01ITEM' }],
      page: 1,
      size: 100,
      totalElements: 145,
      totalPages: 2,
      hasPrevious: true,
      hasNext: false,
      isEmpty: false,
    });
  });
});
