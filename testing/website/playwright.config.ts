import { defineConfig, devices } from '@playwright/test';
import fs from 'node:fs';
import path from 'node:path';

const baseUrl = process.env.MOTOBUDDY_WEB_URL || 'http://localhost:5173';
const hasSystemChrome =
  process.platform === 'win32' &&
  (fs.existsSync('C:\\Program Files\\Google\\Chrome\\Application\\chrome.exe') ||
    fs.existsSync('C:\\Program Files (x86)\\Google\\Chrome\\Application\\chrome.exe'));
const requestedChannel = process.env.PW_CHANNEL || (hasSystemChrome ? 'chrome' : undefined);

export default defineConfig({
  testDir: './tests',
  fullyParallel: false,
  forbidOnly: !!process.env.CI,
  retries: process.env.CI ? 1 : 0,
  workers: 1,
  timeout: 35_000,
  expect: {
    timeout: 10_000,
  },
  reporter: [
    ['list'],
    ['html', { outputFolder: 'reports/html', open: 'never' }],
    ['json', { outputFile: 'reports/playwright-results.json' }],
    ['junit', { outputFile: 'reports/website-junit.xml' }],
  ],
  outputDir: 'reports/artifacts',
  use: {
    baseURL: baseUrl,
    ...(requestedChannel ? { channel: requestedChannel } : {}),
    headless: true,
    screenshot: 'only-on-failure',
    trace: 'retain-on-failure',
    video: 'off',
    viewport: { width: 1366, height: 860 },
  },
  projects: [
    {
      name: 'desktop-chromium',
      use: { ...devices['Desktop Chrome'] },
    },
  ],
  webServer: process.env.PW_SKIP_WEBSERVER === '1'
    ? undefined
    : {
        command: 'npm run dev:web-only -- --port 5173',
        cwd: path.resolve(__dirname, '../../web-app'),
        url: baseUrl,
        reuseExistingServer: true,
        timeout: 60_000,
      },
});
