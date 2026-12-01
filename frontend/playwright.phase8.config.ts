import { defineConfig, devices } from '@playwright/test'

export default defineConfig({
  testDir: './e2e/gates',
  testMatch: 'adaptive-mvp.spec.ts',
  forbidOnly: true,
  retries: 0,
  reporter: 'list',
  timeout: 90_000,
  use: {
    ...devices['Desktop Chrome'],
    baseURL: 'http://127.0.0.1:4173',
    trace: 'off',
  },
  webServer: {
    command: 'npm run dev -- --host 127.0.0.1 --port 4173 --strictPort',
    url: 'http://127.0.0.1:4173',
    reuseExistingServer: false,
  },
})
