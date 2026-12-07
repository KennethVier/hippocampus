import { defineConfig } from '@playwright/test'
import phase8 from './playwright.phase8.config'

export default defineConfig({
  ...phase8,
  testMatch: 'visual-identification.spec.ts',
  use: {
    ...phase8.use,
    hasTouch: true,
    viewport: { width: 390, height: 844 },
    launchOptions: { executablePath: process.env.PLAYWRIGHT_CHROMIUM_EXECUTABLE_PATH },
  },
})
