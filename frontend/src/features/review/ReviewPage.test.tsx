import { QueryClientProvider } from '@tanstack/react-query'
import { act, cleanup, fireEvent, render, screen, waitFor, within } from '@testing-library/react'
import { createMemoryRouter, RouterProvider } from 'react-router'
import { afterEach, expect, it, vi } from 'vitest'

import { createAppQueryClient } from '../../app/providers/queryClient'
import { appRoutes } from '../../app/router/routes'

const id = '11111111-1111-4111-8111-111111111111'
const visualId = '22222222-2222-4222-8222-222222222222'
const missionId = '33333333-3333-4333-8333-333333333333'
const date = '2026-12-01T10:00:00Z'
const due = {
  id, topicId: id, topicName: 'Circulation', subtopicId: null, subtopicName: null,
  conceptKey: 'Cardiac output', reason: 'RECENT_INCORRECT', priority: 'HIGH',
  eligibleAt: date, startUnavailableReason: null,
}
const visual = { ...due, id: visualId, topicName: 'Anatomy', conceptKey: 'Upper limb', startUnavailableReason: 'REVIEW_VISUAL_ASSESSMENT_UNSUPPORTED' }

afterEach(() => {
  cleanup()
  vi.unstubAllGlobals()
})

it('reconciles on entry and after returning from a review mission, preserving queue order and visual restrictions', async () => {
  let started = false
  const fetchMock = mockApi((path) => {
    if (path === '/api/reviews' || path === '/api/reviews/refresh') return Response.json(started ? [visual] : [due, visual])
    if (path === '/api/reviews/recovery') return Response.json([])
    if (path === '/api/reviews/' + id + '/start') {
      started = true
      return Response.json({ missionId })
    }
    if (path === '/api/study-missions/' + missionId) return Response.json({
      id: missionId, status: 'COMPLETED', stage: null, currentActivity: null,
      availableTimeMinutes: 30, startedAt: date, completedAt: date, stoppedAt: null,
      updatedAt: date, reviewMission: true,
    })
  })
  renderRoute()
  expect(await screen.findByText('Cardiac output')).toBeVisible()
  const refreshes = () => fetchMock.mock.calls.filter(([url]) => String(url).endsWith('/api/reviews/refresh'))
  expect(refreshes()).toHaveLength(1)
  expect(refreshes()[0][1]?.method).toBe('POST')
  expect(new Headers(refreshes()[0][1]?.headers).get('X-CSRF-TOKEN')).toBe('csrf')
  const queue = screen.getByRole('region', { name: 'Due reviews' })
  const cards = within(queue).getAllByRole('listitem')
  expect(cards[0]).toHaveTextContent('Cardiac output')
  expect(cards[0]).toHaveTextContent('A recent response was incorrect.')
  expect(cards[0]).toHaveTextContent('Available now')
  expect(cards[1]).toHaveTextContent('Visual assessment reviews are unavailable')
  expect(within(cards[1]).queryByRole('button')).toBeNull()

  const start = within(cards[0]).getByRole('button', { name: /start review/i })
  fireEvent.click(start)
  fireEvent.click(start)
  expect(await screen.findByRole('heading', { name: 'Review complete' })).toBeVisible()
  const starts = fetchMock.mock.calls.filter(([url]) => String(url).endsWith('/start'))
  expect(starts).toHaveLength(1)
  expect(new Headers(starts[0][1]?.headers).get('X-CSRF-TOKEN')).toBe('csrf')
  expect(refreshes()).toHaveLength(1)
  fireEvent.click(screen.getByRole('link', { name: 'Back to Review' }))
  expect(await screen.findByText('Upper limb')).toBeVisible()
  expect(screen.queryByText('Cardiac output')).toBeNull()
  expect(refreshes()).toHaveLength(2)
})

it('waits for successful reconciliation before showing the empty queue and allows retry on failure', async () => {
  let resolveInitial: (response: Response) => void = () => undefined
  const initial = new Promise<Response>((resolve) => { resolveInitial = resolve })
  let count = 0
  mockApi((path) => {
    if (path === '/api/reviews') return Response.json(count === 2 ? [] : [due])
    if (path === '/api/reviews/refresh') {
      count += 1
      if (count === 1) return initial
      return Response.json(count === 2 ? [] : [due])
    }
    if (path === '/api/reviews/recovery') return Response.json([])
  })
  renderRoute()
  const loading = await screen.findByRole('status', { name: 'Checking for due reviews' })
  expect(loading).toBeVisible()
  expect(screen.queryByRole('heading', { name: 'No reviews due' })).toBeNull()
  resolveInitial(new Response(null, { status: 503 }))
  expect(await screen.findByRole('heading', { name: 'Due reviews could not be checked' })).toBeVisible()
  expect(screen.queryByRole('heading', { name: 'No reviews due' })).toBeNull()
  const retry = screen.getByRole('button', { name: 'Try again' })
  fireEvent.click(retry)
  fireEvent.click(retry)
  expect(await screen.findByRole('heading', { name: 'No reviews due' })).toBeVisible()
  expect(count).toBe(2)
  fireEvent.click(screen.getByRole('button', { name: 'Check for reviews' }))
  expect(await screen.findByText('Cardiac output')).toBeVisible()
  expect(count).toBe(3)
})

it('ignores a late reconciliation response from a previous route entry', async () => {
  let resolveInitial: (response: Response) => void = () => undefined
  const initial = new Promise<Response>((resolve) => { resolveInitial = resolve })
  let count = 0
  const fetchMock = mockApi((path) => {
    if (path === '/api/reviews') return Response.json(count > 1 ? [due] : [])
    if (path === '/api/reviews/refresh') return ++count === 1 ? initial : Response.json([due])
    if (path === '/api/reviews/recovery') return Response.json([])
  })
  const router = renderRoute()
  await waitFor(() => expect(count).toBe(1))
  await act(async () => { await router.navigate('/home') })
  const firstRefresh = fetchMock.mock.calls.find(([url]) => String(url).endsWith('/api/reviews/refresh'))
  expect(firstRefresh?.[1]?.signal?.aborted).toBe(true)
  await act(async () => { await router.navigate('/review') })
  expect(await screen.findByText('Cardiac output')).toBeVisible()
  await act(async () => { resolveInitial(Response.json([])); await initial })
  expect(screen.getByText('Cardiac output')).toBeVisible()
  expect(screen.queryByRole('heading', { name: 'No reviews due' })).toBeNull()
  expect(count).toBe(2)
})

it('retries failed preparation using the same review ID', async () => {
  let failed = false
  const fetchMock = mockApi((path) => {
    if (path === '/api/reviews' || path === '/api/reviews/refresh') return Response.json(failed ? [] : [due])
    if (path === '/api/reviews/recovery') return Response.json(failed
      ? [{ reviewId: id, missionId, topicName: due.topicName, subtopicName: null, conceptKey: due.conceptKey }]
      : [])
    if (path === '/api/reviews/' + id + '/start') {
      if (failed) return Response.json({ missionId })
      failed = true
      return new Response(null, { status: 503 })
    }
    if (path === '/api/study-missions/' + missionId) return new Response(null, { status: 404 })
  })
  const router = renderRoute()
  fireEvent.click(await screen.findByRole('button', { name: /start review/i }))
  expect(await screen.findByRole('alert')).toHaveTextContent('could not be prepared')
  fireEvent.click(await screen.findByRole('button', { name: /retry preparation/i }))
  await waitFor(() => expect(router.state.location.pathname).toBe('/missions/' + missionId))
  expect(fetchMock.mock.calls.filter(([url]) => String(url).endsWith('/' + id + '/start'))).toHaveLength(2)
})

it('keeps a signed-out student outside the Review route without loading private data', async () => {
  const fetchMock = mockApi(() => undefined, false)
  renderRoute()
  expect(await screen.findByRole('heading', { name: 'Welcome back' })).toBeVisible()
  expect(fetchMock.mock.calls.some(([url]) => String(url).includes('/api/reviews'))).toBe(false)
})

it('allows the same start request to be retried when a prepared mission response was lost', async () => {
  let prepared = false
  mockApi((path) => {
    if (path === '/api/reviews' || path === '/api/reviews/refresh') return Response.json(prepared ? [] : [due])
    if (path === '/api/reviews/recovery') return Response.json([])
    if (path === '/api/reviews/' + id + '/start') {
      if (prepared) return Response.json({ missionId })
      prepared = true
      throw new TypeError('connection lost')
    }
  })
  const router = renderRoute()
  fireEvent.click(await screen.findByRole('button', { name: /start review/i }))
  fireEvent.click(await screen.findByRole('button', { name: 'Retry starting the same review' }))
  await waitFor(() => expect(router.state.location.pathname).toBe('/missions/' + missionId))
})

function mockApi(response: (path: string) => Response | Promise<Response> | undefined, signedIn = true) {
  const fetchMock = vi.fn<typeof fetch>(async (input) => {
    const path = new URL(String(input), 'http://localhost').pathname
    if (path === '/api/auth/me') return signedIn ? Response.json({ userId: id }) : Response.json(
      { status: 401, code: 'AUTHENTICATION_REQUIRED', message: 'Authentication required.' },
      { status: 401, headers: { 'Content-Type': 'application/problem+json' } },
    )
    if (path === '/api/auth/csrf') return Response.json({ token: 'csrf' })
    return (await response(path)) ?? new Response(null, { status: 404 })
  })
  vi.stubGlobal('fetch', fetchMock)
  return fetchMock
}

function renderRoute() {
  const router = createMemoryRouter(appRoutes, { initialEntries: ['/review'] })
  render(<QueryClientProvider client={createAppQueryClient()}><RouterProvider router={router} /></QueryClientProvider>)
  return router
}

it('uses the canonical GET after reconciliation and hides cached rows if the next check fails', async () => {
  let commands = 0
  mockApi(path => {
    if (path === '/api/reviews/recovery') return Response.json([])
    if (path === '/api/reviews/refresh') return ++commands === 1 ? Response.json([due]) : new Response(null, { status: 503 })
    if (path === '/api/reviews') return Response.json([visual])
  })
  renderRoute()
  expect(await screen.findByText('Upper limb')).toBeVisible()
  expect(screen.queryByText('Cardiac output')).toBeNull()
  fireEvent.click(screen.getByRole('button', { name: 'Check for reviews' }))
  expect(await screen.findByText('Due reviews could not be checked')).toBeVisible()
  expect(screen.queryByText('Upper limb')).toBeNull()
  expect(commands).toBe(2)
})
