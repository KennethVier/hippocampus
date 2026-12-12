import { QueryClientProvider } from '@tanstack/react-query'
import { cleanup, fireEvent, render, screen, waitFor } from '@testing-library/react'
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
function show(path: string, active = false) {
  const request = vi.mocked(apiClient.requestJson).mockImplementation(async url => {
    if (url.startsWith('/api/study-workspace')) return {
      topics: [topic], upcoming: [], missions: active ? [{ id, topicId: id, name: topic.name, status: 'PAUSED', review: false }] : [],
    }
    if (url.endsWith('/study-mission')) return { missionId }
    if (url.endsWith('/materials')) return { items: [source] }
    if (url.startsWith('/api/materials?')) throw new Error('private')
    if (url === '/api/reviews' || url === '/api/progress') return []
    throw new Error('Unexpected request: ' + url)
  })
  render(<QueryClientProvider client={createAppQueryClient()}><MemoryRouter initialEntries={[path]}>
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
