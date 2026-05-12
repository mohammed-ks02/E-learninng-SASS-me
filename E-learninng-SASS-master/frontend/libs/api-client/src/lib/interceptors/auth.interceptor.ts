import { HttpInterceptorFn } from '@angular/common/http';
import { inject } from '@angular/core';
import { ApiConfigService } from '../api-config.service';
import {
  API_ACCESS_TOKEN_RESOLVER,
  BYPASS_API_CLIENT,
} from '../api-client.tokens';

export const authInterceptor: HttpInterceptorFn = (request, next) => {
  const apiConfig = inject(ApiConfigService);

  if (
    request.context.get(BYPASS_API_CLIENT) ||
    !apiConfig.isApiRequest(request.url)
  ) {
    return next(request);
  }

  if (request.headers.has('Authorization')) {
    return next(request);
  }

  const resolveAccessToken = inject(API_ACCESS_TOKEN_RESOLVER);
  const accessToken = normalizeAccessToken(resolveAccessToken());

  if (!accessToken) {
    return next(request);
  }

  return next(
    request.clone({
      setHeaders: {
        Authorization: accessToken,
      },
    }),
  );
};

function normalizeAccessToken(token: string | null | undefined): string | null {
  if (typeof token !== 'string' || !token.trim()) {
    return null;
  }

  const trimmedToken = token.trim();

  return trimmedToken.startsWith('Bearer ')
    ? trimmedToken
    : `Bearer ${trimmedToken}`;
}
