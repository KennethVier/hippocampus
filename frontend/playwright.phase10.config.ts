import { defineConfig } from '@playwright/test'
import base from './playwright.phase8.config'

export default defineConfig({ ...base, testMatch: 'student-journey.spec.ts', workers: 1 })
