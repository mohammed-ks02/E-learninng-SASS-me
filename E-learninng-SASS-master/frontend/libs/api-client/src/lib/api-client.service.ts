import {
  HttpClient,
  HttpContext,
  HttpHeaders,
  HttpParams,
} from '@angular/common/http';
import { Injectable, inject } from '@angular/core';
import {
  ApiPageRequest,
  ApiPageResult,
  ApiPaginatedResponse,
  ApiQueryParams,
  ApiServiceName,
} from '@frontend/shared-models';
import {
  buildPaginationQuery,
  createApiPageResult,
} from '@frontend/shared-utils';
import { Observable, map } from 'rxjs';
import { ApiConfigService } from './api-config.service';
import { buildHttpParams } from './http-params.util';

export interface ApiRequestOptions {
  params?: ApiQueryParams;
  headers?: HttpHeaders | Record<string, string | string[]>;
  context?: HttpContext;
  withCredentials?: boolean;
}

@Injectable({
  providedIn: 'root',
})
export class ApiClientService {
  private readonly http = inject(HttpClient);
  private readonly apiConfig = inject(ApiConfigService);

  url(service: ApiServiceName, resourcePath = ''): string {
    return this.apiConfig.resolveUrl(service, resourcePath);
  }

  get<T>(
    service: ApiServiceName,
    resourcePath = '',
    options: ApiRequestOptions = {},
  ): Observable<T> {
    return this.http.get<T>(
      this.url(service, resourcePath),
      this.createOptions(options),
    );
  }

  post<T, TBody>(
    service: ApiServiceName,
    resourcePath = '',
    body: TBody,
    options: ApiRequestOptions = {},
  ): Observable<T> {
    return this.http.post<T>(
      this.url(service, resourcePath),
      body,
      this.createOptions(options),
    );
  }

  put<T, TBody>(
    service: ApiServiceName,
    resourcePath = '',
    body: TBody,
    options: ApiRequestOptions = {},
  ): Observable<T> {
    return this.http.put<T>(
      this.url(service, resourcePath),
      body,
      this.createOptions(options),
    );
  }

  patch<T, TBody>(
    service: ApiServiceName,
    resourcePath = '',
    body: TBody,
    options: ApiRequestOptions = {},
  ): Observable<T> {
    return this.http.patch<T>(
      this.url(service, resourcePath),
      body,
      this.createOptions(options),
    );
  }

  delete<T>(
    service: ApiServiceName,
    resourcePath = '',
    options: ApiRequestOptions = {},
  ): Observable<T> {
    return this.http.delete<T>(
      this.url(service, resourcePath),
      this.createOptions(options),
    );
  }

  getPage<T>(
    service: ApiServiceName,
    resourcePath = '',
    request: ApiPageRequest = {},
    options: ApiRequestOptions = {},
  ): Observable<ApiPageResult<T>> {
    const params = buildPaginationQuery(request, options.params, {
      defaultPageSize: this.apiConfig.defaultPageSize,
      maxPageSize: this.apiConfig.maxPageSize,
    });

    return this.http
      .get<ApiPaginatedResponse<T>>(
        this.url(service, resourcePath),
        this.createOptions({
          ...options,
          params,
        }),
      )
      .pipe(map((response) => createApiPageResult(response)));
  }

  private createOptions(
    options: ApiRequestOptions,
  ): {
    context?: HttpContext;
    headers?: HttpHeaders | Record<string, string | string[]>;
    observe: 'body';
    params: HttpParams;
    withCredentials?: boolean;
  } {
    return {
      context: options.context,
      headers: options.headers,
      observe: 'body',
      params: buildHttpParams(options.params),
      withCredentials: options.withCredentials,
    };
  }
}
