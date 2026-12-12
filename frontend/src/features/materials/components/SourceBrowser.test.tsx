import { fireEvent, render, screen } from '@testing-library/react'
import { expect, it, vi } from 'vitest'
import { Structure } from './SourceBrowser'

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
