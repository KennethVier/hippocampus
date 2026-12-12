import { expect, test, type Page } from '@playwright/test'

const id = '11111111-1111-4111-8111-111111111111'
const visualId = '22222222-2222-4222-8222-222222222222'
const missionId = '33333333-3333-4333-8333-333333333333'
const date = '2026-12-01T03:00:00Z'
const due = {
  id, topicId: id, topicName: 'Cardiovascular physiology', subtopicId: null, subtopicName: null,
  conceptKey: 'Cardiac output', reason: 'RECENT_INCORRECT', priority: 'HIGH',
  eligibleAt: date, startUnavailableReason: null,
}
const visual = {
  ...due, id: visualId, topicId: visualId, topicName: 'Upper limb anatomy',
  conceptKey: 'Visual identification', reason: 'WEAK_EVIDENCE',
  startUnavailableReason: 'REVIEW_VISUAL_ASSESSMENT_UNSUPPORTED',
}

test('reconciles on entry, blocks visual reviews and retries preparation of the same mission', async ({ page }) => {
  await mockSession(page)
  let refreshes = 0
  let reads = 0
  let starts = 0
  await page.route('**/api/reviews/refresh', (route) => {
    expect(route.request().method()).toBe('POST')
    expect(route.request().headers()['x-csrf-token']).toBe('review-fixture')
    refreshes += 1
    // The command snapshot alone must never populate the displayed queue.
    return route.fulfill({ json: starts ? [visual] : [due] })
  })
  await page.route('**/api/reviews', (route) => {
    expect(route.request().method()).toBe('GET')
    reads += 1
    return route.fulfill({ json: starts ? [visual] : [due, visual] })
  })
  await page.route('**/api/reviews/recovery', (route) => route.fulfill({ json: starts === 1 ? [
    { reviewId: id, missionId, topicName: due.topicName, subtopicName: null, conceptKey: due.conceptKey },
  ] : [] }))
  await page.route('**/api/reviews/' + id + '/start', (route) => {
    expect(route.request().method()).toBe('POST')
    expect(route.request().headers()['x-csrf-token']).toBe('review-fixture')
    starts += 1
    return route.fulfill(starts === 1 ? { status: 503 } : { json: { missionId } })
  })
  await page.route('**/api/study-missions/' + missionId + '/summary', (route) =>
    route.fulfill({ json: { topicId: due.topicId, practice: [], reviews: [] } }))
  await page.route('**/api/study-missions/' + missionId, (route) => route.fulfill({ json: {
    id: missionId, status: 'COMPLETED', stage: null, currentActivity: null,
    availableTimeMinutes: 30, startedAt: date, completedAt: date, stoppedAt: null,
    updatedAt: date, reviewMission: true,
  } }))

  await page.goto('/review')
  await expect(page.getByRole('heading', { name: 'Cardiovascular physiology' })).toBeVisible()
  expect(refreshes).toBe(1)
  expect(reads).toBe(1)
  const visualReview = page.getByRole('listitem').filter({ hasText: 'Upper limb anatomy' })
  await expect(visualReview).toContainText('Visual assessment reviews are unavailable in this version.')
  await expect(visualReview.getByRole('button')).toHaveCount(0)

  await page.getByRole('button', { name: 'Start review for Cardiac output' }).click()
  await expect(page.getByRole('alert')).toContainText('could not be prepared')
  const retry = page.getByRole('button', { name: 'Retry preparation for Cardiac output' })
  await expect(retry).toBeEnabled()
  await expect(visualReview).toBeVisible()
  await expect(page.getByRole('button', { name: 'Start review for Cardiac output' })).toHaveCount(0)
  expect(reads).toBe(2)
  expect(refreshes).toBe(1)
  await retry.click()
  await expect(page).toHaveURL('/missions/' + missionId)
  await expect(page.getByRole('heading', { name: 'Review complete' })).toBeVisible()
  await expect(page.getByRole('button', { name: 'Check for reviews' })).toBeEnabled()
  expect(starts).toBe(2)
  // Strict Mode may cancel and restart the summary read on mount.
  const readsAfterSummary = reads
  expect(readsAfterSummary).toBeGreaterThan(2)
  expect(refreshes).toBe(1)
  await page.getByRole('link', { name: 'Back to Review' }).click()
  await expect(visualReview).toBeVisible()
  await expect(page.getByText('Cardiac output')).toHaveCount(0)
  await expect(page.getByRole('heading', { name: 'Reviews awaiting preparation' })).toHaveCount(0)
  expect(reads).toBe(readsAfterSummary + 1)
  expect(refreshes).toBe(2)
})

test('shows an empty queue only after successful reconciliation and allows a failed check to be retried', async ({ page }) => {
  await mockSession(page)
  await page.route('**/api/reviews/recovery', (route) => route.fulfill({ json: [] }))
  let refreshes = 0
  let reads = 0
  await page.route('**/api/reviews/refresh', (route) => {
    expect(route.request().method()).toBe('POST')
    expect(route.request().headers()['x-csrf-token']).toBe('review-fixture')
    refreshes += 1
    return route.fulfill(refreshes === 1 ? { status: 503 } : { json: [due] })
  })
  await page.route('**/api/reviews', (route) => {
    expect(route.request().method()).toBe('GET')
    reads += 1
    return route.fulfill({ json: [] })
  })

  await page.goto('/review')
  await expect(page.getByRole('heading', { name: 'Due reviews could not be checked' })).toBeVisible()
  await expect(page.getByRole('heading', { name: 'No reviews due' })).toHaveCount(0)
  expect(refreshes).toBe(1)
  expect(reads).toBe(0)
  await page.getByRole('button', { name: 'Try again' }).click()
  await expect(page.getByRole('heading', { name: 'No reviews due' })).toBeVisible()
  expect(refreshes).toBe(2)
  expect(reads).toBe(1)
  await expect(page.getByText('Cardiac output')).toHaveCount(0)
})

test('does not reconcile the queue for a signed-out student', async ({ page }) => {
  await mockSession(page, false)
  const privateRequests: string[] = []
  page.on('request', (request) => {
    if (new URL(request.url()).pathname.startsWith('/api/reviews')) privateRequests.push(request.url())
  })
  await page.goto('/review')
  await expect(page.getByRole('heading', { name: 'Welcome back' })).toBeVisible()
  expect(privateRequests).toEqual([])
})

async function mockSession(page: Page, signedIn = true) {
  await page.route('**/api/auth/me', (route) => route.fulfill(signedIn
    ? { json: { userId: id } }
    : { status: 401, contentType: 'application/problem+json', json: {
        status: 401, code: 'AUTHENTICATION_REQUIRED', message: 'Authentication required.',
      } }))
  await page.route('**/api/auth/csrf', (route) => route.fulfill({ json: { token: 'review-fixture' } }))
}
