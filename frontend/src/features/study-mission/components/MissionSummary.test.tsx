import { QueryClientProvider } from '@tanstack/react-query'
import { cleanup, fireEvent, render, screen, waitFor } from '@testing-library/react'
import { MemoryRouter } from 'react-router'
import { afterEach, expect, it, vi } from 'vitest'
import { apiClient } from '../../../api/apiClient'
import { createAppQueryClient } from '../../../app/providers/queryClient'
import { MissionSummary } from './MissionSummary'

vi.mock('../../../api/apiClient', async importOriginal => {
  const actual = await importOriginal<typeof import('../../../api/apiClient')>()
  return { ...actual, apiClient: { ...actual.apiClient, requestJson: vi.fn() } }
})

const id = '3f2504e0-4f89-41d3-9a0c-0305e82c3301'
afterEach(() => { cleanup(); vi.mocked(apiClient.requestJson).mockReset() })

it.each([
  [null, 'Insufficient evidence'],
  ['INCORRECT', 'Revisit'],
  ['PARTIAL', 'Partial evidence'],
  ['CORRECT', 'Strength shown'],
])('presents the recorded outcome %s without inventing a grade', async (outcome, expected) => {
  vi.mocked(apiClient.requestJson).mockImplementation(async url => url === '/api/reviews' ? [] : {
    topicId: id, practice: [{ objective: 'Trace flow', activity: 'APPLICATION_ATTEMPT', outcome }], reviews: [],
  })
  render(<QueryClientProvider client={createAppQueryClient()}><MemoryRouter><MissionSummary id={id} review={false} /></MemoryRouter></QueryClientProvider>)
  expect(await screen.findByText(new RegExp(String(expected)))).toBeVisible()
  expect(screen.getByRole('link', { name: 'Continue Studying' })).toHaveAttribute('href', '/topics/' + id)
  expect(document.body).not.toHaveTextContent(/mastered|%/i)
})

it('checks for reviews based on newly recorded evidence before declaring an empty schedule', async () => {
  let checked = false
  vi.mocked(apiClient.requestJson).mockImplementation(async url => {
    if (url === '/api/reviews/refresh') checked = true
    if (url === '/api/reviews' && !checked) return []
    if (url === '/api/study-workspace?topicId=' + id) return { topics: [], missions: [], upcoming: [] }
    if (url === '/api/reviews' || url === '/api/reviews/refresh') return [{ id, topicId: id, topicName: 'Flow', priority: 'HIGH',
      subtopicId: null, subtopicName: null, conceptKey: null, startUnavailableReason: null,
      reason: 'RECENT_INCORRECT', eligibleAt: '2026-12-01T00:00:00Z' }]
    return { topicId: id, practice: [{ objective: 'Trace flow', activity: 'APPLICATION_ATTEMPT', outcome: 'INCORRECT' }], reviews: [] }
  })
  render(<QueryClientProvider client={createAppQueryClient()}><MemoryRouter><MissionSummary id={id} review={false} /></MemoryRouter></QueryClientProvider>)
  const check = await screen.findByRole('button', { name: 'Check for reviews' })
  await waitFor(() => expect(check).toBeEnabled())
  fireEvent.click(check)
  expect(await screen.findByText(/Available now/)).toBeVisible()
  expect(screen.queryByText(/No reviews scheduled/)).toBeNull()
})
