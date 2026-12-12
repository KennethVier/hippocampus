import { expect, test, type Page } from '@playwright/test'

const width = Number(process.env.PHASE10_WIDTH)
const topic = 'Private application practice'
test.use({ viewport: { width, height: 800 }, hasTouch: width === 320, reducedMotion: 'reduce' })

async function checkPage(page: Page) {
  await expect(page.getByRole('main')).toHaveCount(1)
  await expect(page.getByRole('heading', { level: 1 })).toHaveCount(1)
  await expect(page.locator('html')).toHaveAttribute('lang', /^en/)
  for (const element of await page.locator('button:visible, a:visible, input:visible, textarea:visible, select:visible, dialog[open]').all()) {
    await expect(element).toHaveAccessibleName(/\S/)
  }
  expect(await page.evaluate(() => {
    const ids = [...document.querySelectorAll('[id]')].map(node => node.id)
    return {
      overflow: document.documentElement.scrollWidth > window.innerWidth,
      duplicates: ids.length !== new Set(ids).size,
      missingAlt: document.querySelectorAll('img:not([alt])').length,
      missingLabel: [...document.querySelectorAll('[aria-labelledby]')].some(node =>
        node.getAttribute('aria-labelledby')?.split(/\s+/).some(id => !document.getElementById(id))),
    }
  })).toEqual({ overflow: false, duplicates: false, missingAlt: 0, missingLabel: false })
}

async function login(page: Page, who: 'OTHER' | 'STUDENT') {
  const email = process.env['PHASE8_' + who + '_EMAIL']
  const password = process.env['PHASE8_' + who + '_PASSWORD']
  if (!email || !password) throw new Error('Missing synthetic account')
  await page.getByLabel('Email').fill(email)
  await page.getByLabel('Password').fill(password)
  await page.getByRole('button', { name: 'Sign in' }).click()
  await expect(page.getByRole('heading', { name: 'Home' })).toBeVisible()
}

test('authenticated learning journey, recovery and private evidence', async ({ page }) => {
  const nav = page.getByRole('navigation', { name: 'Primary navigation' })
  const link = (name: string) => page.getByRole('link', { name, exact: true })
  const button = (name: string) => page.getByRole('button', { name, exact: true })
  let release: () => void = () => undefined
  const sleeping = new Promise<void>(resolve => { release = resolve })
  await page.route('**/api/auth/me', async route => {
    await sleeping
    await route.continue()
  })
  await page.goto('/login')
  await expect(page.getByText('Connecting to Hippocampus…')).toBeVisible()
  release()
  await expect(page.getByText('Connecting to Hippocampus…')).toHaveCount(0)
  await page.unroute('**/api/auth/me')
  await expect(button('Sign in')).toBeVisible()
  await checkPage(page)
  await login(page, 'OTHER')
  await expect(link('Set up Subjects')).toBeVisible()
  const inspiration = page.getByRole('complementary', { name: 'Daily Inspiration' })
  await expect(inspiration.locator('p')).toHaveText(/\S/)
  await page.context().setOffline(true)
  await expect(page.getByText(/You are offline/).first()).toBeVisible()
  await expect(inspiration).toBeVisible()
  await page.context().setOffline(false)
  await expect(page.getByText(/Connected to Hippocampus/)).toBeVisible()
  await expect(link('Add your first material')).toBeVisible()
  await expect(page.getByText(topic)).toHaveCount(0)
  await button('Sign out').click()
  await login(page, 'STUDENT')
  await expect(page.getByText(/A recent response was incorrect/)).toBeVisible()
  await expect(page.getByRole('heading', { name: 'Continue Current Mission' })).toBeVisible()
  await checkPage(page)
  await page.getByRole('link', { name: /Incomplete atlas/ }).click()
  await expect(page.getByText('Ready with limitations')).toBeVisible()
  await checkPage(page)
  await nav.getByText('Subjects').click()
  await page.locator('.organization-card').filter({ hasText: topic }).getByRole('link', { name: 'Open Subject' }).click()
  await expect(link('Open Topic')).toBeVisible()
  await checkPage(page)
  await link('Open Topic').press('Enter')
  await expect(link('Review source · Ready')).toBeVisible()
  await checkPage(page)
  await link('Review source · Ready').click()
  await expect(page.getByText(/Grounded text available/)).toBeVisible()
  await checkPage(page)
  await link(topic).click()
  await link('Open Review').click()
  await page.getByRole('button', { name: /Start review/i }).click()
  await button('Pause').click()
  await expect(button('Resume')).toBeEnabled()
  const mission = page.url()
  await nav.getByText('Home').click()
  await page.getByRole('link', { name: /Resume Review.*paused/ }).click()
  await expect(page).toHaveURL(mission)
  await button('Resume').click()
  await expect(button('Pause')).toBeEnabled()
  await checkPage(page)
  if (width === 320) {
    await button('View sources').press('Enter')
    const dialog = page.getByRole('dialog', { name: 'Sources' })
    await expect(dialog).toContainText('Review source')
    await page.keyboard.press('Shift+Tab')
    await expect(dialog.locator(':focus')).toHaveCount(1)
    await page.keyboard.press('Escape')
    await expect(button('View sources')).toBeFocused()
  }
  const first = page.getByRole('radio', { name: 'First' })
  await expect(page.getByText('First', { exact: true })).toHaveCount(1)
  await first.check()
  await page.setViewportSize({ width: 768, height: 1024 })
  await checkPage(page)
  await expect(first).toBeChecked()
  await page.setViewportSize({ width: 390, height: 844 })
  await checkPage(page)
  await expect(first).toBeChecked()
  await page.setViewportSize({ width, height: 800 })
  await expect(first).toBeChecked()
  let writes = 0
  await page.route('**/activities/*/responses', route => {
    if (route.request().method() !== 'POST') return route.continue()
    writes++
    return writes === 1 ? route.abort('connectionreset') : route.continue()
  })
  await button('Submit response').click()
  await expect(page.getByText(/action was interrupted/i)).toBeVisible()
  await expect(first).toBeChecked()
  expect(writes).toBe(1)
  for (let step = 0; step < 4; step++) {
    if (step > 0) await first.check()
    await button('Submit response').click()
    await expect(page.getByText('Correct', { exact: true })).toBeVisible()
    await button('Continue').click()
    if (step === 0) {
      await expect(page.getByRole('heading', { name: 'Explanation', exact: true })).toBeVisible()
      await expect(first).toHaveCount(0)
      await expect(page.getByRole('article')).toHaveCount(1)
      await button('Continue').click()
    }
  }
  expect(writes).toBe(5)
  for (const name of ['Feedback', 'Reflection']) {
    await expect(page.getByRole('heading', { name, exact: true })).toBeVisible()
    await button('Continue').click()
  }
  await expect(page.getByRole('heading', { name: 'Review complete' })).toBeVisible()
  await expect(page.getByText(/Strength shown/).first()).toBeVisible()
  await expect(link('Continue Studying')).toBeVisible()
  await checkPage(page)
  await link('View Progress').click()
  await expect(page.getByText('Application', { exact: true }).locator('..')).toContainText('Developing')
  await checkPage(page)
  await nav.getByText('Review').click()
  await expect(page.getByRole('heading', { name: 'No reviews due' })).toBeVisible()
  await checkPage(page)
})
