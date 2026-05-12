import { ApiClientProviderOptions } from '@frontend/api-client';
import { createApiClientConfig } from '@frontend/shared-utils';

export const OPERATOR_WEB_API: ApiClientProviderOptions = {
  config: createApiClientConfig('operator'),
};
