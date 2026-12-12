import { expect, test, type Page } from '@playwright/test'

const userA = {
  email: process.env.HIPPOCAMPUS_E2E_USER_A_EMAIL,
  password: process.env.HIPPOCAMPUS_E2E_USER_A_PASSWORD,
  userId: process.env.HIPPOCAMPUS_E2E_USER_A_ID,
}
const userB = {
  email: process.env.HIPPOCAMPUS_E2E_USER_B_EMAIL,
  password: process.env.HIPPOCAMPUS_E2E_USER_B_PASSWORD,
  userId: process.env.HIPPOCAMPUS_E2E_USER_B_ID,
}

test.skip(
  [...Object.values(userA), ...Object.values(userB)].some((value) => !value),
  'Requires two isolated, runtime-provisioned E2E accounts.',
)

test('shared browser isolates two authoritative server sessions', async ({ page }) => {
  await page.goto('/subjects/example-subject?view=recent#notes')
  await expect(page.getByRole('heading', { name: 'Welcome back' })).toBeVisible()
  await expect(page.getByRole('navigation', { name: 'Primary navigation' })).toHaveCount(0)

  await page.getByLabel('Email').fill(userA.email ?? '')
  await page.getByLabel('Password').fill('intentionally incorrect')
  await page.getByRole('button', { name: 'Sign in' }).click()
  await expect(page.getByRole('alert')).toContainText('Email or password is incorrect.')

  await page.getByLabel('Password').fill(userA.password ?? '')
  await page.getByRole('button', { name: 'Sign in' }).click()
  await expect(page).toHaveURL(/\/subjects\/example-subject\?view=recent#notes$/)
  const unavailable = page.getByRole('heading', { name: 'Subject unavailable', exact: true })
  await expect(unavailable).toBeVisible()
  expect(await page.evaluate(() => localStorage.length + sessionStorage.length)).toBe(0)

  const userAMe = await currentUser(page)
  expect(userAMe.userId).toBe(userA.userId)

  // Push a real A-owned detail entry before Review. Logout and login replace Review.
  const nav = page.getByRole('navigation', { name: 'Primary navigation' })
  await nav.getByText('Subjects', { exact: true }).click()
  const privateName = `Private A anatomy ${Date.now()}`
  await page.getByRole('button', { name: 'Create Subject' }).first().click()
  await page.getByLabel('Name').fill(privateName)
  await page.getByRole('button', { name: 'Save Subject' }).click()
  await page.locator('.organization-card').filter({ hasText: privateName }).getByRole('link', { name: 'Open Subject' }).click()
  await expect(page.getByRole('heading', { level: 1, name: privateName, exact: true })).toBeVisible()
  const privateUrl = page.url()
  const privatePath = '/api' + new URL(privateUrl).pathname

  // Keep authentication and logout real. Delay only the private review command.
  let release!: () => void
  const hold = new Promise<void>(resolve => { release = resolve })
  const refresh = '**/api/reviews/refresh'
  let intercepted!: () => void
  const started = new Promise<void>(resolve => { intercepted = resolve })
  let replies = 0
  await page.route(refresh, async route => {
    expect(route.request().method()).toBe('POST')
    intercepted()
    await hold
    await route.fulfill({ json: [{
      id: userA.userId, topicId: userA.userId, topicName: 'Private A review',
      subtopicId: null, subtopicName: null, conceptKey: null, reason: 'RECENT_INCORRECT',
      priority: 'HIGH', eligibleAt: '2026-12-01T00:00:00Z', startUnavailableReason: null,
    }] })
    replies++
  })
  await nav.getByText('Review', { exact: true }).click()
  await started
  await expect(page.getByRole('button', { name: 'Checking…' })).toBeDisabled()
  await page.getByRole('button', { name: 'Sign out' }).click()
  await expect(page.getByRole('heading', { name: 'Welcome back' })).toBeVisible()

  const loggedOutMe = await page.request.get('http://127.0.0.1:8080/api/auth/me')
  expect(loggedOutMe.status()).toBe(401)

  await page.getByLabel('Email').fill(userB.email ?? '')
  await page.getByLabel('Password').fill(userB.password ?? '')
  await page.getByRole('button', { name: 'Sign in' }).click()
  await expect(page.getByRole('heading', { name: 'Home' })).toBeVisible()

  const userBMe = await currentUser(page)
  expect(userBMe.userId).toBe(userB.userId)
  expect(userBMe.userId).not.toBe(userAMe.userId)
  expect(await page.evaluate(() => localStorage.length + sessionStorage.length)).toBe(0)

  const deniedRead = () => page.waitForResponse(response =>
    new URL(response.url()).pathname === privatePath && response.request().method() === 'GET')
  const assertIsolated = async () => {
    await expect(page).toHaveURL(privateUrl)
    await expect(unavailable).toBeVisible()
    await expect(page.getByText(privateName)).toHaveCount(0)
    await expect(page.getByText('Private A review')).toHaveCount(0)
    expect((await currentUser(page)).userId).toBe(userB.userId)
  }
  const restored = deniedRead()
  await page.goBack()
  expect((await restored).status()).toBe(404)
  await assertIsolated()

  let lateReads = 0
  page.on('request', request => {
    if (new URL(request.url()).pathname === '/api/reviews') lateReads++
  })
  release()
  await page.unrouteAll({ behavior: 'wait' })
  expect(replies).toBe(1)
  await assertIsolated()
  expect(lateReads).toBe(0)

  const reloaded = deniedRead()
  await page.reload()
  expect((await reloaded).status()).toBe(404)
  await assertIsolated()
  expect(lateReads).toBe(0)
  await invalidateSession(page)
  await page.reload()
  await expect(page.getByRole('heading', { name: 'Welcome back' })).toBeVisible()
  await expect(page.getByRole('navigation', { name: 'Primary navigation' })).toHaveCount(0)
  await page.goto('/home')
  await expect(page.getByRole('heading', { name: 'Welcome back' })).toBeVisible()
})

async function currentUser(page: Page): Promise<{ userId: string }> {
  const response = await page.request.get('http://127.0.0.1:8080/api/auth/me')
  expect(response.status()).toBe(200)
  return response.json() as Promise<{ userId: string }>
}

async function invalidateSession(page: Page) {
  await page.evaluate(async () => {
    const csrf = await fetch('http://127.0.0.1:8080/api/auth/csrf', { credentials: 'include' })
      .then((response) => response.json()) as { token: string }
    const response = await fetch('http://127.0.0.1:8080/api/auth/logout', {
      method: 'POST', credentials: 'include', headers: { 'X-CSRF-TOKEN': csrf.token },
    })
    if (!response.ok) throw new Error('Session invalidation failed')
  })
}
