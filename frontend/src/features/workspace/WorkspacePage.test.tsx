import { QueryClientProvider } from '@tanstack/react-query'
import { act, cleanup, fireEvent, render, screen, waitFor } from '@testing-library/react'
import { MemoryRouter, Route, Routes } from 'react-router'
import { afterEach, expect, it, vi } from 'vitest'
import { createAppQueryClient } from '../../app/providers/queryClient'
import { apiClient } from '../../api/apiClient'
import { WorkspacePage } from './WorkspacePage'

vi.mock('../../api/apiClient', async importOriginal => {
  const actual = await importOriginal<typeof import('../../api/apiClient')>()
  return { ...actual, apiClient: { ...actual.apiClient, requestJson: vi.fn() } }
})

const id = '3f2504e0-4f89-41d3-9a0c-0305e82c3301'
const missionId = 'bb4998fd-158f-4744-b50a-58ef3db0ffa3'
const topic = { id, name: 'Physiology', subjectId: id, subjectName: 'Medicine', description: null, studiedAt: null }
const source = { materialId: id, versionId: id, title: 'Notes', status: 'READY', documentNodeId: id, section: 'Vessels', available: true }
const due = { id, topicId: id, topicName: topic.name, reason: 'RECENT_INCORRECT', eligibleAt: '2026-12-01T00:00:00Z',
  priority: 'HIGH', subtopicId: null, subtopicName: null, conceptKey: null, startUnavailableReason: null }

function show(path: string, active = false, pending = false, client = createAppQueryClient()) {
  let reconciled = false
  const request = vi.mocked(apiClient.requestJson).mockImplementation(async url => {
    if (url === '/api/reviews/refresh') {
      pending = false
      reconciled = true
      return [due]
    }
    if (url.startsWith('/api/study-workspace')) return {
      topics: [topic], upcoming: pending ? [due] : [], missions: active ? [{ id, topicId: id, name: topic.name, status: 'PAUSED', review: false }] : [],
    }
    if (url.endsWith('/study-mission')) return { missionId }
    if (url.endsWith('/materials')) return { items: [source] }
    if (url.startsWith('/api/materials?')) throw new Error('private')
    if (url === '/api/reviews') return reconciled ? [due] : []
    if (url === '/api/progress') return []
    throw new Error('Unexpected request: ' + url)
  })
  render(<QueryClientProvider client={client}><MemoryRouter initialEntries={[path]}>
    <Routes><Route path="/topics/:topicId" element={<WorkspacePage />} />
      <Route path="/home" element={<WorkspacePage />} />
      <Route path={'/missions/' + (active ? id : missionId)} element={<h1>Activity</h1>} /></Routes>
  </MemoryRouter></QueryClientProvider>)
  return request
}
afterEach(() => { cleanup(); vi.mocked(apiClient.requestJson).mockReset() })

it('resumes an existing mission without treating failed materials as empty', async () => {
  const request = show('/home', true)
  expect(await screen.findByText(/Materials unavailable/)).toBeVisible()
  expect(screen.getByRole('complementary', { name: 'Daily Inspiration' })).toBeVisible()
  expect(screen.queryByText(/Add your first/)).toBeNull()
  fireEvent.click(screen.getByRole('link', { name: /Resume Study Mission/ }))
  expect(await screen.findByRole('heading', { name: 'Activity' })).toBeVisible()
  expect(request.mock.calls.some(([, options]) => options?.method === 'POST')).toBe(false)
})

it('launches the mapped section with the entered objective and server-selected mission id', async () => {
  const request = show('/topics/' + id)
  fireEvent.change(await screen.findByLabelText('Learning objective'), { target: { value: 'Explain flow' } })
  fireEvent.click(screen.getByRole('button', { name: 'Start Study Mission' }))
  await waitFor(() => expect(request).toHaveBeenCalledWith('/api/topics/' + id + '/study-mission', {
    method: 'POST', body: { objective: 'Explain flow', minutes: 30, materialId: id, versionId: id, documentNodeId: id },
  }))
  expect(await screen.findByRole('heading', { name: 'Activity' })).toBeVisible()
})

it('offers one contextual resume link in the topic header for a paused mission', async () => {
  show('/topics/' + id, true)
  const resume = await screen.findByRole('link', { name: 'Resume Study Mission · Physiology (paused)' })
  expect(resume).toHaveAttribute('href', '/missions/' + id)
  expect(screen.getAllByRole('link', { name: /Resume Study Mission/ })).toHaveLength(1)
  expect(screen.queryByRole('button', { name: 'Start Study Mission' })).toBeNull()
})

it.each(['/home', '/topics/' + id])('checks pending availability explicitly on %s', async path => {
  const request = show(path, false, true)
  expect(await screen.findByText(/Expected from/)).toBeVisible()
  expect(request.mock.calls.some(([url]) => url === '/api/reviews/refresh')).toBe(false)
  fireEvent.click(screen.getByRole('button', { name: 'Check for reviews' }))
  expect(await screen.findByText(/Available now/)).toBeVisible()
  expect(screen.queryByText(/Expected from/)).toBeNull()
})

it('reports failed reconciliation and keeps unavailable visual reviews distinct from empty results', async () => {
  const request = show('/home')
  await screen.findByText(/Materials unavailable/)
  const check = await screen.findByRole('button', { name: 'Check for reviews' })
  await waitFor(() => expect(check).toBeEnabled())
  request.mockRejectedValueOnce(new Error('private failure'))
  fireEvent.click(check)
  expect(await screen.findByText(/availability could not be confirmed/)).toBeVisible()
  expect(screen.queryByText(/private failure|No reviews scheduled/)).toBeNull()
  const original = request.getMockImplementation()!
  request.mockImplementation(async (url, options) => url === '/api/reviews'
    ? [{ ...due, startUnavailableReason: 'REVIEW_VISUAL_ASSESSMENT_UNSUPPORTED' }]
    : original(url, options))
  fireEvent.click(screen.getByRole('button', { name: 'Retry review check' }))
  expect(await screen.findByText(/Visual review is unavailable/)).toBeVisible()
})

it('replaces checked opportunities with later queue and workspace reads without replaying the command', async () => {
  const client = createAppQueryClient()
  const request = show('/home', false, true, client)
  await screen.findByText(/Expected from/)
  fireEvent.click(screen.getByRole('button', { name: 'Check for reviews' }))
  expect(await screen.findByText(/Available now/)).toBeVisible()
  request.mockImplementation(async url => {
    if (url === '/api/reviews') return []
    if (url === '/api/study-workspace') return { topics: [topic], missions: [], upcoming: [{ ...due, topicName: 'New pending topic' }] }
    throw new Error('Unexpected request')
  })
  await act(async () => {
    await client.invalidateQueries({ queryKey: ['reviews'] })
    await client.invalidateQueries({ queryKey: ['learning-organization', 'workspace'] })
  })
  expect(await screen.findByText('New pending topic')).toBeVisible()
  expect(screen.queryByText(/Available now/)).toBeNull()
  expect(screen.getByText(/Expected from/)).toBeVisible()
  expect(request.mock.calls.filter(([url]) => url === '/api/reviews/refresh')).toHaveLength(1)
})
