import { expect, test as base } from '@playwright/test';
import { ApiMockServer } from '../utilities/api-mock';

interface AppFixtures {
  apiMock: ApiMockServer;
}

export const test = base.extend<AppFixtures>({
  apiMock: async ({ page }, use) => {
    const apiMock = await ApiMockServer.install(page);

    await use(apiMock);

    expect(
      apiMock.unhandledRequests,
      apiMock.describeUnhandledRequests() || 'Unhandled API requests were captured.',
    ).toEqual([]);
  },
});

export { expect } from '@playwright/test';
