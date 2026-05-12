import { HttpErrorResponse, HttpHeaders } from '@angular/common/http';
import { ApiUiError } from '@frontend/shared-models';
import {
  coerceApiValidationErrors,
  isApiErrorEnvelope,
} from '@frontend/shared-utils';

const UNKNOWN_CORRELATION_ID = 'UNKNOWN';
const CORRELATION_ID_HEADER = 'X-Correlation-Id';

export class ApiRequestError extends Error {
  override readonly name = 'ApiRequestError';
  readonly status: number;
  readonly code: string;
  readonly validationErrors: ApiUiError['validationErrors'];
  readonly correlationId: string;
  readonly timestamp: string;
  readonly isNetworkError: boolean;
  readonly isRetryable: boolean;

  constructor(readonly details: ApiUiError) {
    super(details.message);
    Object.setPrototypeOf(this, new.target.prototype);
    this.status = details.status;
    this.code = details.code;
    this.validationErrors = details.validationErrors;
    this.correlationId = details.correlationId;
    this.timestamp = details.timestamp;
    this.isNetworkError = details.isNetworkError;
    this.isRetryable = details.isRetryable;
  }
}

export function mapHttpErrorResponse(error: HttpErrorResponse): ApiRequestError {
  const normalizedError = toApiUiError(error);

  return new ApiRequestError(normalizedError);
}

export function mapUnknownError(error: unknown): ApiRequestError {
  if (error instanceof ApiRequestError) {
    return error;
  }

  if (error instanceof HttpErrorResponse) {
    return mapHttpErrorResponse(error);
  }

  return new ApiRequestError({
    status: 0,
    code: 'UNEXPECTED_ERROR',
    message: error instanceof Error ? error.message : 'Unexpected error',
    validationErrors: [],
    correlationId: UNKNOWN_CORRELATION_ID,
    timestamp: new Date().toISOString(),
    isNetworkError: false,
    isRetryable: false,
  });
}

function toApiUiError(error: HttpErrorResponse): ApiUiError {
  const envelope = isApiErrorEnvelope(error.error) ? error.error : null;
  const status = error.status ?? 0;
  const errorBody =
    error.error && typeof error.error === 'object'
      ? (error.error as Record<string, unknown>)
      : null;
  const correlationId =
    envelope?.correlationId ??
    readCorrelationId(error.headers) ??
    UNKNOWN_CORRELATION_ID;
  const message =
    envelope?.message ??
    extractMessage(error.error) ??
    error.message ??
    defaultMessageForStatus(status);
  const code = envelope?.code ?? defaultCodeForStatus(status);

  return {
    status,
    code,
    message,
    validationErrors:
      envelope?.validationErrors ??
      coerceApiValidationErrors(errorBody?.['validationErrors']),
    correlationId,
    timestamp: envelope?.timestamp ?? new Date().toISOString(),
    isNetworkError: status === 0,
    isRetryable: status === 0 || status === 429 || status >= 500,
  };
}

function readCorrelationId(headers?: HttpHeaders | null): string | null {
  if (!headers) {
    return null;
  }

  const correlationId = headers.get(CORRELATION_ID_HEADER);

  return typeof correlationId === 'string' && correlationId.trim()
    ? correlationId.trim()
    : null;
}

function extractMessage(errorBody: unknown): string | null {
  if (typeof errorBody === 'string' && errorBody.trim()) {
    return errorBody.trim();
  }

  if (!errorBody || typeof errorBody !== 'object') {
    return null;
  }

  const candidate = errorBody as Record<string, unknown>;

  return typeof candidate['message'] === 'string' && candidate['message'].trim()
    ? candidate['message'].trim()
    : null;
}

function defaultCodeForStatus(status: number): string {
  switch (status) {
    case 0:
      return 'NETWORK_ERROR';
    case 400:
      return 'BAD_REQUEST';
    case 401:
      return 'UNAUTHORIZED';
    case 403:
      return 'FORBIDDEN';
    case 404:
      return 'NOT_FOUND';
    case 409:
      return 'CONFLICT';
    case 429:
      return 'TOO_MANY_REQUESTS';
    default:
      return status >= 500 ? 'SERVER_ERROR' : 'HTTP_ERROR';
  }
}

function defaultMessageForStatus(status: number): string {
  switch (status) {
    case 0:
      return 'Network error';
    case 400:
      return 'Request validation failed';
    case 401:
      return 'Authentication required';
    case 403:
      return 'Access denied';
    case 404:
      return 'Resource not found';
    case 409:
      return 'Resource conflict';
    case 429:
      return 'Too many requests';
    default:
      return status >= 500 ? 'Server error' : 'Request failed';
  }
}
