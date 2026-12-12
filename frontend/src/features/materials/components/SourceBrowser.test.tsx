import { QueryClientProvider } from '@tanstack/react-query'
import { MemoryRouter } from 'react-router'
import { createAppQueryClient } from '../../../app/providers/queryClient'
import { fireEvent, render, screen } from '@testing-library/react'
import { expect, it, vi } from 'vitest'
import { SourceBrowser, Structure } from './SourceBrowser'

it('bounds wide document rendering and pages without changing section identity', () => {
  const children = Array.from({ length: 600 }, (_, i) => ({
    id: String(i), title: 'Section ' + i, nodeType: 'SECTION', startPage: i + 1, endPage: null, children: [],
  }))
  const select = vi.fn()
  render(<Structure root={{ ...children[0], id: 'root', title: 'Atlas', children }} pdf="/protected" selectable={["29"]} onSelect={select} />)
  expect(screen.getAllByRole('listitem')).toHaveLength(30)
  expect(screen.queryByRole('button', { name: 'Select Section 0' })).toBeNull()
  expect(screen.queryByText('Section 599')).toBeNull()
  fireEvent.click(screen.getByRole('button', { name: 'Next sections' }))
  fireEvent.click(screen.getByRole('button', { name: 'Select Section 29' }))
  expect(select).toHaveBeenCalledWith(children[29])
  expect(screen.getByRole('link', { name: 'Page 30' })).toHaveAttribute('href', '/protected#page=30')
  fireEvent.click(screen.getByRole('button', { name: 'Previous sections' }))
  fireEvent.click(screen.getByRole('button', { name: 'Atlas' }))
  expect(screen.getAllByRole('listitem')).toHaveLength(1)
})

it('sanitizes association failures and leaves the selected scope retryable', async () => {
  const id = '3f2504e0-4f89-41d3-9a0c-0305e82c3301'
  const request = vi.spyOn(globalThis, 'fetch').mockImplementation(async url => {
    const path = String(url)
    if (path.endsWith('/auth/csrf')) return Response.json({ token: 'test' })
    if (path.includes('/study-workspace')) return Response.json({
      topics: [{ id, name: 'Flow', subjectId: id, subjectName: 'Heart', description: null, studiedAt: null }],
      upcoming: [], missions: [],
    })
    if (path.endsWith('/topics/' + id)) return new Response('private key', {
      status: 500, headers: { 'X-Correlation-ID': id },
    })
    return Response.json({ id, number: 1, text: true, figures: false, selectable: [], mediaType: null })
  })
  try {
    render(<QueryClientProvider client={createAppQueryClient()}><MemoryRouter initialEntries={['/?topic=' + id]}>
      <SourceBrowser material={id} version={id} />
    </MemoryRouter></QueryClientProvider>)
    fireEvent.click(await screen.findByRole('button', { name: 'Link to topic' }))
    const error = await screen.findByRole('alert')
    expect(error).toHaveTextContent(id)
    expect(error).not.toHaveTextContent('private key')
    expect(screen.getByRole('button', { name: 'Link to topic' })).toBeEnabled()
  } finally {
    request.mockRestore()
  }
})
