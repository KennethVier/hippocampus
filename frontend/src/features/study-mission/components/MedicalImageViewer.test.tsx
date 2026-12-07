import { fireEvent, render, screen } from '@testing-library/react'
import { expect, it } from 'vitest'
import { MedicalImageViewer } from './MedicalImageViewer'

it('provides keyboard zoom, safe alternative text, provenance, and retry', () => {
  render(<MedicalImageViewer imageUrl="/private/figure" source="Atlas" page={2} caption={null} />)
  const image = screen.getByRole('img')
  expect(image).toHaveAttribute('crossorigin', 'use-credentials')
  expect(screen.getByText('Atlas · Page 2')).toBeVisible()
  fireEvent.load(image)
  fireEvent.keyDown(screen.getByRole('region'), { key: '+' })
  expect(screen.getByLabelText('Zoom level')).toHaveTextContent('150%')
  fireEvent.error(image)
  expect(screen.getByRole('alert')).toHaveTextContent('Source figure unavailable')
  fireEvent.click(screen.getByRole('button', { name: 'Retry image' }))
  expect(screen.getByText('Loading source figure…')).toBeVisible()
})
