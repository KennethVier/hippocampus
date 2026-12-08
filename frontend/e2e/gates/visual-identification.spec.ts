import { expect, test, type Page } from '@playwright/test'

function required(name: string) {
  const value = process.env[name]
  if (!value) throw new Error(name + ' is required for the PostgreSQL visual gate.')
  return value
}
const api = required('VITE_API_BASE_URL')

async function signIn(page: Page, email: string, password: string) {
  await page.getByLabel('Email').fill(email)
  await page.getByLabel('Password').fill(password)
  await page.getByRole('button', { name: 'Sign in' }).click()
  await expect(page.getByRole('navigation', { name: 'Primary navigation' })).toBeVisible()
}

test('inspects and answers the same private figure across reload, pause and corrective retry', async ({ page }) => {
  await page.goto('/progress')
  await signIn(page, required('PHASE9_STUDENT'), required('PHASE9_PASSWORD'))
  const csrf = await page.request.get(api + '/api/auth/csrf')
  const started = await page.request.post(api + '/api/study-missions', {
    headers: { 'X-CSRF-TOKEN': (await csrf.json()).token },
    data: { topicId: required('PHASE9_TOPIC'), learningObjectiveText: 'Identify the atrioventricular valve from its leaflet pattern.',
      availableTimeMinutes: 30, groundingMode: 'STRICT_SOURCE', visualIdentificationRequired: true, identificationTarget: 'Tricuspid valve',
      sourceScopes: [{ materialId: required('PHASE9_MATERIAL') }] },
  })
  expect(started.status()).toBe(201)
  const { missionId } = await started.json()
  await page.goto('/missions/' + missionId)
  await page.getByRole('button', { name: 'Prepare activity' }).click()
  const next = page.getByRole('button', { name: 'Continue', exact: true })
  await next.click()
  await page.getByRole('radio', { name: 'A valve', exact: true }).check()
  const submit = page.getByRole('button', { name: 'Submit response' })
  await submit.click()
  await next.click()
  const opener = page.getByRole('button', { name: 'Enlarge figure' })
  await expect(opener).toBeVisible()
  const image = page.getByRole('img', { name: /Original source figure/ })
  await expect.poll(() => image.evaluate(el => (el as HTMLImageElement).naturalWidth)).toBe(320)
  const original = await image.getAttribute('src')
  await page.reload()
  await expect(image).toHaveAttribute('src', original!)
  await opener.tap()
  const dialog = page.getByRole('dialog')
  await expect(dialog).toBeVisible()
  await dialog.getByRole('button', { name: 'Zoom in' }).tap()
  await expect(dialog.getByLabel('Zoom level')).toHaveText('150%')
  const viewport = dialog.getByRole('region', { name: /arrow keys to pan/ })
  await viewport.focus()
  await page.keyboard.press('ArrowRight')
  await expect.poll(() => viewport.evaluate(el => el.scrollLeft)).toBeGreaterThan(0)
  await page.keyboard.press('0')
  await expect(dialog.getByLabel('Zoom level')).toHaveText('100%')
  await expect.poll(() => viewport.evaluate(el => el.scrollLeft)).toBe(0)
  for (let i = 0; i < 8; i++) {
    await page.keyboard.press('Tab')
    await expect.poll(() => dialog.evaluate(el => el.contains(document.activeElement))).toBe(true)
  }
  await dialog.getByRole('button', { name: 'Close figure' }).focus()
  await page.keyboard.press('Shift+Tab')
  await expect(dialog.getByRole('button', { name: 'Reset view' })).toBeFocused()
  await page.keyboard.press('Escape')
  await expect(dialog).toHaveCount(0)
  await expect(opener).toBeFocused()
  await page.getByRole('button', { name: 'Pause', exact: true }).click()
  await page.getByRole('button', { name: 'Resume' }).click()
  await page.getByRole('radio', { name: 'Mitral valve', exact: true }).check()
  await submit.click()
  await expect(page.getByText('Three leaflets distinguish this valve from the two-leaflet mitral valve.')).toBeVisible()
  await next.click()
  await page.getByRole('radio', { name: 'Tricuspid valve', exact: true }).check()
  await submit.click()
  await expect(page.getByText('Correct', { exact: true })).toBeVisible()
  const figure = await image.getAttribute('src')
  await page.getByRole('button', { name: 'Sign out' }).click()
  await expect(image).toHaveCount(0)
  expect((await page.request.get(figure!)).status()).toBe(401)
  await signIn(page,required('PHASE9_OTHER'),required('PHASE9_OTHER_PASSWORD'))
  expect((await page.request.get(figure!)).status()).toBe(404)
  expect((await page.request.get(api + '/api/study-missions/' + missionId)).status()).toBe(404)
})
