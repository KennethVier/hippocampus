import { QueryClientProvider } from '@tanstack/react-query'
import { cleanup, render, screen } from '@testing-library/react'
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
  vi.mocked(apiClient.requestJson).mockResolvedValue({
    topicId: id, practice: [{ objective: 'Trace flow', activity: 'APPLICATION_ATTEMPT', outcome }], reviews: [],
  })
  render(<QueryClientProvider client={createAppQueryClient()}><MemoryRouter><MissionSummary id={id} review={false} /></MemoryRouter></QueryClientProvider>)
  expect(await screen.findByText(new RegExp(String(expected)))).toBeVisible()
  expect(screen.getByRole('link', { name: 'Continue Studying' })).toHaveAttribute('href', '/topics/' + id)
  expect(document.body).not.toHaveTextContent(/mastered|%/i)
})
