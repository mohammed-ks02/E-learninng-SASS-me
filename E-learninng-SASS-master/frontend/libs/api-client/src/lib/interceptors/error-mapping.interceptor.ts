import { HttpInterceptorFn } from '@angular/common/http';
import { inject } from '@angular/core';
import { catchError, throwError } from 'rxjs';
import { ApiConfigService } from '../api-config.service';
import { BYPASS_API_CLIENT } from '../api-client.tokens';
import { mapUnknownError } from '../error-mapper';

export const errorMappingInterceptor: HttpInterceptorFn = (request, next) => {
  const apiConfig = inject(ApiConfigService);

  if (
    request.context.get(BYPASS_API_CLIENT) ||
    !apiConfig.isApiRequest(request.url)
  ) {
    return next(request);
  }

  return next(request).pipe(
    catchError((error: unknown) => throwError(() => mapUnknownError(error))),
  );
};
