import { QueryClientProvider } from '@tanstack/react-query'
import { cleanup, render, screen, within } from '@testing-library/react'
import { afterEach, expect, it, vi } from 'vitest'

import { createAppQueryClient } from '../../app/providers/queryClient'
import { ProgressPage } from './ProgressPage'
import type { ProgressObservation } from './progressApi'

const base = {
  topicId: '11111111-1111-4111-8111-111111111111',
  topicName: 'Cardiovascular physiology',
  subtopicId: null,
  subtopicName: null,
  conceptKey: 'Stroke volume',
  lastObservedAt: '2026-12-01T10:20:00Z',
  supportingEventCount: 2,
}

afterEach(() => {
  cleanup()
  vi.unstubAllGlobals()
})

it('labels separate evidence dimensions and keeps concepts and nullable subtopics distinct', async () => {
  renderProgress([
    { ...base, dimension: 'RETRIEVAL', state: 'STRONG' },
    { ...base, dimension: 'APPLICATION', state: 'WEAK' },
    { ...base, conceptKey: 'Cardiac output', dimension: 'APPLICATION', state: 'DEVELOPING' },
    { ...base, subtopicId: '22222222-2222-4222-8222-222222222222', subtopicName: 'Preload',
      dimension: 'UNDERSTANDING', state: 'DEVELOPING' },
  ])

  expect(screen.getByRole('region', { name: 'Progress' })).toBeVisible()
  const [strokeVolume, cardiacOutput, preload] = await screen.findAllByRole('article')
  expect(strokeVolume).toHaveTextContent('Stroke volume')
  expect(strokeVolume).toHaveAccessibleName('Cardiovascular physiology · Stroke volume')
  expect(cardiacOutput).toHaveTextContent('Cardiac output')
  expect(preload).toHaveTextContent('Preload')
  expect(term(strokeVolume, 'Retrieval')).toHaveTextContent('Strong')
  expect(term(strokeVolume, 'Application')).toHaveTextContent('Weak')
  expect(term(strokeVolume, 'Understanding')).toHaveTextContent('Insufficient Evidence')
  expect(term(strokeVolume, 'Connection')).toHaveTextContent('Insufficient Evidence')
  expect(term(strokeVolume, 'Review Retention')).toHaveTextContent('Insufficient Evidence')
  expect(term(strokeVolume, 'Application')).toHaveTextContent('2 supporting observations')
  expect(term(strokeVolume, 'Application')?.querySelector('time')).toHaveAttribute('datetime', base.lastObservedAt)
  expect(term(cardiacOutput, 'Application')).toHaveTextContent('Developing')
  expect(term(cardiacOutput, 'Retrieval')).toHaveTextContent('Insufficient Evidence')
  expect(term(preload, 'Application')).toHaveTextContent('Insufficient Evidence')
})

it('communicates missing evidence when the owner has no projections', async () => {
  renderProgress([])
  expect(await screen.findByRole('heading', { name: 'Insufficient Evidence' })).toBeVisible()
  expect(screen.queryByRole('article')).toBeNull()
})

function term(article: HTMLElement, name: string) {
  return within(article).getByText(name, { selector: 'dt' }).nextElementSibling
}

function renderProgress(observations: ProgressObservation[]) {
  vi.stubGlobal('fetch', vi.fn<typeof fetch>().mockImplementation(async () => Response.json(observations)))
  render(<QueryClientProvider client={createAppQueryClient()}><ProgressPage /></QueryClientProvider>)
}
