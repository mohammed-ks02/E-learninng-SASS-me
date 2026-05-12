import { defineConfig, devices } from '@playwright/test';

const schoolBaseUrl =
  process.env['PLAYWRIGHT_SCHOOL_BASE_URL'] ?? 'http://127.0.0.1:4200';
const operatorBaseUrl =
  process.env['PLAYWRIGHT_OPERATOR_BASE_URL'] ?? 'http://127.0.0.1:4300';

export default defineConfig({
  testDir: './e2e',
  forbidOnly: !!process.env['CI'],
  fullyParallel: false,
  retries: process.env['CI'] ? 2 : 0,
  workers: process.env['CI'] ? 1 : undefined,
  timeout: 90_000,
  expect: {
    timeout: 10_000,
  },
  reporter: [
    ['list'],
    ['html', { open: 'never', outputFolder: 'playwright-report' }],
    ['junit', { outputFile: 'test-results/junit/e2e.xml' }],
  ],
  outputDir: 'test-results/artifacts',
  use: {
    actionTimeout: 15_000,
    navigationTimeout: 30_000,
    trace: 'retain-on-failure',
    screenshot: 'only-on-failure',
    video: 'retain-on-failure',
    headless: true,
  },
  projects: [
    {
      name: 'chromium',
      use: {
        ...devices['Desktop Chrome'],
      },
    },
  ],
  webServer: [
    {
      command: 'npx nx run school-web:serve-static',
      url: schoolBaseUrl,
      reuseExistingServer: !process.env['CI'],
      timeout: 300_000,
    },
    {
      command: 'npx nx run operator-web:serve-static',
      url: operatorBaseUrl,
      reuseExistingServer: !process.env['CI'],
      timeout: 300_000,
    },
  ],
});
