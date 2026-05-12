import { HttpParams } from '@angular/common/http';
import {
  ApiQueryParams,
  ApiQueryPrimitive,
  ApiQueryValue,
} from '@frontend/shared-models';

export function buildHttpParams(params: ApiQueryParams = {}): HttpParams {
  let httpParams = new HttpParams();

  for (const [key, value] of Object.entries(params)) {
    if (value == null) {
      continue;
    }

    if (Array.isArray(value)) {
      for (const item of value) {
        httpParams = httpParams.append(key, serializeValue(item));
      }

      continue;
    }

    httpParams = httpParams.set(key, serializeValue(value));
  }

  return httpParams;
}

function serializeValue(value: ApiQueryValue | ApiQueryPrimitive): string {
  return String(value);
}
