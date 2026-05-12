import { HttpErrorResponse, HttpHeaders } from '@angular/common/http';
import { mapHttpErrorResponse, mapUnknownError } from './error-mapper';

describe('error-mapper', () => {
  it('maps the standard backend error envelope', () => {
    const mappedError = mapHttpErrorResponse(
      new HttpErrorResponse({
        status: 400,
        statusText: 'Bad Request',
        headers: new HttpHeaders({
          'X-Correlation-Id': '01ARZ3NDEKTSV4RRFFQ69G5FAV',
        }),
        error: {
          code: 'VALIDATION_ERROR',
          message: 'Validation failed',
          validationErrors: [
            {
              field: 'email',
              message: 'must be a well-formed email address',
            },
          ],
          correlationId: '01ARZ3NDEKTSV4RRFFQ69G5FAV',
          timestamp: '2026-03-28T00:00:00Z',
        },
      }),
    );

    expect(mappedError.code).toBe('VALIDATION_ERROR');
    expect(mappedError.status).toBe(400);
    expect(mappedError.validationErrors[0]?.field).toBe('email');
    expect(mappedError.correlationId).toBe('01ARZ3NDEKTSV4RRFFQ69G5FAV');
  });

  it('normalizes network errors as retryable failures', () => {
    const mappedError = mapHttpErrorResponse(
      new HttpErrorResponse({
        status: 0,
        statusText: 'Unknown Error',
        error: new ProgressEvent('error'),
      }),
    );

    expect(mappedError.code).toBe('NETWORK_ERROR');
    expect(mappedError.isNetworkError).toBe(true);
    expect(mappedError.isRetryable).toBe(true);
  });

  it('wraps unexpected non-http errors', () => {
    const mappedError = mapUnknownError(new Error('boom'));

    expect(mappedError.code).toBe('UNEXPECTED_ERROR');
    expect(mappedError.message).toBe('boom');
  });
});
