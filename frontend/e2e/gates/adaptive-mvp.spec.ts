import { expect, test, type Page } from '@playwright/test'

function required(name: string) {
  const value = process.env[name]
  if (!value) throw new Error(name + ' is required for the PostgreSQL-backed Phase 8 gate.')
  return value
}

const api = required('VITE_API_BASE_URL')
const reviewId = required('PHASE8_REVIEW_ID')
const student = { email: required('PHASE8_STUDENT_EMAIL'), password: required('PHASE8_STUDENT_PASSWORD') }
const other = { email: required('PHASE8_OTHER_EMAIL'), password: required('PHASE8_OTHER_PASSWORD') }
const topic = 'Private application practice'

test('corrects a real persisted application miss and clears private evidence on account change', async ({ page }) => {
  await page.goto('/progress')
  await signIn(page, student)
  await expect(page.getByRole('heading', { name: topic })).toBeVisible()
  await expect(evidence(page, 'Application')).toContainText('Insufficient Evidence')
  await expect(evidence(page, 'Review Retention')).toContainText('Insufficient Evidence')

  await page.getByRole('navigation').getByRole('link', { name: 'Review' }).click()
  await expect(page.getByText('A recent response was incorrect.')).toBeVisible()
  await expect(page.getByText('Available now')).toBeVisible()
  await page.getByRole('button', { name: /start review/i }).click()
  const retry = page.getByRole('button', { name: /retry preparation/i })
  await expect(retry).toBeEnabled()
  const recovered = await page.request.get(api + '/api/reviews/recovery')
  expect(recovered.status()).toBe(200)
  const recovery = await recovered.json()
  expect(recovery).toHaveLength(1)
  expect(recovery[0].reviewId).toBe(reviewId)
  const missionId = recovery[0].missionId

  await retry.click()
  await expect(page).toHaveURL('/missions/' + missionId)
  await expect(page.getByText('Review source', { exact: true })).toBeVisible()
  await page.getByRole('button', { name: 'Pause', exact: true }).click()
  await page.getByRole('button', { name: 'Resume', exact: true }).click()
  await expect(page.getByRole('button', { name: 'Pause', exact: true })).toBeVisible()

  await answerAndContinue(page)
  await expect(page.getByRole('heading', { name: 'Explanation', exact: true })).toBeVisible()
  await page.getByRole('button', { name: 'Continue', exact: true }).click()
  await answerAndContinue(page)
  await answerAndContinue(page)
  await answerAndContinue(page)
  await expect(page.getByRole('heading', { name: 'Feedback', exact: true })).toBeVisible()
  await page.getByRole('button', { name: 'Continue', exact: true }).click()
  await expect(page.getByRole('heading', { name: 'Reflection', exact: true })).toBeVisible()
  await page.getByRole('button', { name: 'Continue', exact: true }).click()
  await expect(page.getByRole('heading', { name: 'Review complete' })).toBeVisible()
  await page.getByRole('link', { name: 'Back to Review' }).click()
  await expect(page.getByRole('heading', { name: 'No reviews due' })).toBeVisible()

  await page.getByRole('navigation').getByRole('link', { name: 'Progress' }).click()
  await expect(evidence(page, 'Application')).toContainText('Developing')
  await expect(evidence(page, 'Application')).toContainText('2 supporting observations')
  await expect(evidence(page, 'Review Retention')).toContainText('Insufficient Evidence')

  await page.getByRole('button', { name: 'Sign out' }).click()
  await expect(page.getByRole('heading', { name: 'Welcome back' })).toBeVisible()
  await expect(page.getByText(topic)).toHaveCount(0)
  expect((await page.request.get(api + '/api/progress')).status()).toBe(401)
  await signIn(page, other)
  await page.getByRole('navigation').getByRole('link', { name: 'Progress' }).click()
  await expect(page.getByRole('heading', { name: 'Insufficient Evidence' })).toBeVisible()
  await expect(page.getByText(topic)).toHaveCount(0)
  await page.getByRole('navigation').getByRole('link', { name: 'Review' }).click()
  await expect(page.getByRole('heading', { name: 'No reviews due' })).toBeVisible()
  await expect(page.getByText(topic)).toHaveCount(0)
  expect((await page.request.get(api + '/api/study-missions/' + missionId)).status()).toBe(404)
  const csrf = await page.request.get(api + '/api/auth/csrf')
  expect(csrf.status()).toBe(200)
  const foreignReview = await page.request.post(api + '/api/reviews/' + reviewId + '/start', {
    headers: { 'X-CSRF-TOKEN': (await csrf.json()).token },
  })
  expect(foreignReview.status()).toBe(404)
})

async function signIn(page: Page, account: { email: string; password: string }) {
  await page.getByLabel('Email').fill(account.email)
  await page.getByLabel('Password').fill(account.password)
  await page.getByRole('button', { name: 'Sign in' }).click()
  await expect(page.getByRole('navigation', { name: 'Primary navigation' })).toBeVisible()
}

async function answerAndContinue(page: Page) {
  const answer = page.getByRole('radio', { name: 'First' })
  await expect(answer).not.toBeChecked()
  await answer.check()
  await page.getByRole('button', { name: 'Submit response' }).click()
  await expect(page.getByText('Correct', { exact: true })).toBeVisible()
  await page.getByRole('button', { name: 'Continue', exact: true }).click()
}

function evidence(page: Page, dimension: string) {
  return page.getByText(dimension, { exact: true }).locator('..')
}
