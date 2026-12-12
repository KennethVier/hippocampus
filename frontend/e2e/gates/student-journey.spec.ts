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
  await expect(first).toBeVisible()
  const contrast = await first.evaluate(input => {
    const label = input.closest('label')!
    const luminance = (color: string) => {
      const channels = color.match(/\d+/g)!.slice(0, 3).map(value => {
        const c = Number(value) / 255
        return c <= 0.04045 ? c / 12.92 : ((c + 0.055) / 1.055) ** 2.4
      })
      return channels[0] * 0.2126 + channels[1] * 0.7152 + channels[2] * 0.0722
    }
    let panel: Element = label
    while (getComputedStyle(panel).backgroundColor === 'rgba(0, 0, 0, 0)' && panel.parentElement) panel = panel.parentElement
    const edge = luminance(getComputedStyle(label).borderTopColor)
    const fill = luminance(getComputedStyle(panel).backgroundColor)
    return (Math.max(edge, fill) + 0.05) / (Math.min(edge, fill) + 0.05)
  })
  expect(contrast).toBeGreaterThanOrEqual(3)
  await first.focus()
  await first.press('Space')
  await expect(first).toBeFocused()
  await expect(first).toBeChecked()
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

  // Use a fresh topic and the ordinary launch path, independent of the adaptive review fixture.
  await page.unroute('**/activities/*/responses')
  await nav.getByText('Materials').click()
  await page.locator('.material-card').filter({ hasText: 'Section atlas' }).getByRole('link', { name: 'Open material' }).click()
  await button('Choose a topic').click()
  await page.getByRole('combobox', { name: 'Subject' }).selectOption({ label: 'Ordinary practice' })
  await page.getByRole('combobox', { name: 'Topic' }).selectOption({ label: 'Ordinary practice' })
  await expect(link('Ordinary practice')).toBeVisible()
  await expect(button('Select Atrial filling (1-1)')).toBeVisible()
  await button('Select Ventricular ejection (2-2)').click()
  await expect(button('Use whole document')).toBeVisible()
  await button('Link to topic').click()
  await link('Return to topic').click()
  await page.getByLabel('Study source').selectOption({ label: 'Section atlas · Ventricular ejection' })
  await expect(page.getByLabel('Study source').locator('option:checked')).toHaveText('Section atlas · Ventricular ejection')
  await page.getByLabel('Learning objective').fill('Explain the recorded observation')
  await page.getByLabel('Available minutes').fill('35')
  await button('Start Study Mission').click()
  await expect(page.getByText('35 min')).toBeVisible()
  await button('Prepare activity').click()
  await expect(page.getByRole('heading', { name: 'Explanation', exact: true })).toBeVisible()
  await button('Continue').click()

  let ordinaryWrites = 0
  await page.route('**/activities/*/responses', async route => {
    if (route.request().method() !== 'POST' || ++ordinaryWrites !== 1) return route.continue()
    const committed = await route.fetch()
    expect(committed.status()).toBe(200)
    await committed.dispose()
    await route.abort('connectionreset')
  })
  for (let step = 0; step < 4; step++) {
    await first.check()
    await button('Submit response').click()
    if (step === 0) {
      await expect(page.getByText(/action was interrupted/i)).toBeVisible()
      await expect(page.getByText('Correct', { exact: true })).toBeVisible()
      await page.reload()
    }
    await expect(page.getByText('Correct', { exact: true })).toBeVisible()
    await expect(page.locator('.mission-feedback')).toContainText('Your answer: First')
    await expect(button('Submit response')).toHaveCount(0)
    await button('Continue').click()
  }
  expect(ordinaryWrites).toBe(4)
  for (const name of ['Feedback', 'Reflection']) {
    await expect(page.getByRole('heading', { name, exact: true })).toBeVisible()
    await button('Continue').click()
  }
  await expect(page.getByRole('heading', { name: 'Mission complete' })).toBeVisible()
  await expect(page.getByText('Strength shown')).toHaveCount(4)
  await button('Check for reviews').click()
  await expect(page.getByText(/Review queue updated|No reviews scheduled/)).toBeVisible()
  await link('View Progress').click()
  await expect(page.getByText(/Ordinary practice/).first()).toBeVisible()
  await nav.getByText('Review').click()
  await expect(page.getByRole('heading', { name: 'Due reviews' })).toBeVisible()
})
