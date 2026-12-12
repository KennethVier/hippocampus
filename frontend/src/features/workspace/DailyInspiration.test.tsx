import { act, cleanup, fireEvent, render, screen } from '@testing-library/react'
import { afterEach, expect, it, vi } from 'vitest'
import { DailyInspiration } from './DailyInspiration'
import { dailyMessages, inspirationFor } from './dailyMessages'

afterEach(() => {
  cleanup()
  vi.useRealTimers()
})

it('cycles through the entire collection before repeating, including leap day and year end', () => {
  expect(dailyMessages.length).toBeGreaterThanOrEqual(365)
  const rotation = dailyMessages.map((_, day) => inspirationFor(new Date(2023, 11, 31 + day)))
  expect(rotation.every(message => message.trim().length > 0)).toBe(true)
  expect(new Set(rotation).size).toBe(dailyMessages.length)
  expect(inspirationFor(new Date(2023, 11, 31 + rotation.length))).toBe(rotation[0])
  expect(rotation.at(-1)).not.toBe(rotation[0])
})

it.each([[2023, 11, 31], [2024, 1, 28], [2024, 1, 29], [2025, 1, 28], [2026, 2, 8], [2026, 10, 1]])(
  'uses the same message from local midnight through the last millisecond of %i/%i/%i',
  (year, month, day) => {
    const today = inspirationFor(new Date(year, month, day))
    expect(inspirationFor(new Date(year, month, day, 23, 59, 59, 999))).toBe(today)
    expect(inspirationFor(new Date(year, month, day + 1))).not.toBe(today)
  },
)

it('renders an accessible nonblocking message on its own, reschedules at midnight and cleans up', () => {
  vi.useFakeTimers()
  vi.setSystemTime(new Date(2024, 1, 28, 23, 59, 59))
  const { unmount } = render(<DailyInspiration />)
  const region = screen.getByRole('complementary', { name: 'Daily Inspiration' })
  expect(region).toHaveTextContent(inspirationFor(new Date(2024, 1, 28)))
  expect(screen.queryByRole('dialog')).toBeNull()
  act(() => vi.advanceTimersByTime(1000))
  expect(region).toHaveTextContent(inspirationFor(new Date(2024, 1, 29)))
  act(() => vi.advanceTimersByTime(86_400_000))
  expect(region).toHaveTextContent(inspirationFor(new Date(2024, 2, 1)))
  unmount()
  expect(vi.getTimerCount()).toBe(0)
})

it('retains the same message on remount and catches up on focus and restored visibility', () => {
  vi.useFakeTimers()
  vi.setSystemTime(new Date(2025, 11, 31, 8))
  const first = render(<DailyInspiration />)
  const message = inspirationFor(new Date())
  expect(screen.getByText(message)).toBeVisible()
  first.unmount()
  render(<DailyInspiration />)
  expect(screen.getByText(message)).toBeVisible()
  vi.setSystemTime(new Date(2026, 0, 2))
  fireEvent(window, new Event('focus'))
  expect(screen.getByText(inspirationFor(new Date()))).toBeVisible()
  vi.setSystemTime(new Date(2026, 0, 3))
  fireEvent(document, new Event('visibilitychange'))
  expect(screen.getByText(inspirationFor(new Date()))).toBeVisible()
})
