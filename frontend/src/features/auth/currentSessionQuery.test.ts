import { afterEach, expect, it, vi } from 'vitest'
import { createAppQueryClient } from '../../app/providers/queryClient'
import { currentSessionQueryOptions } from './currentSessionQuery'

const session = { userId: '3f2504e0-4f89-41d3-9a0c-0305e82c3301' }
function start(fetch: typeof globalThis.fetch) {
  vi.useFakeTimers()
  vi.stubGlobal('fetch', fetch)
  const client = createAppQueryClient()
  const result = client.fetchQuery(currentSessionQueryOptions)
  return { client, result }
}
afterEach(() => { vi.unstubAllGlobals(); vi.useRealTimers() })

it('allows a delayed cold start to succeed without another request', async () => {
  const fetch = vi.fn<typeof globalThis.fetch>(() => new Promise(resolve =>
    setTimeout(() => resolve(Response.json(session)), 65_000)))
  const { result } = start(fetch)
  await vi.advanceTimersByTimeAsync(65_000)
  await expect(result).resolves.toEqual(session)
  expect(fetch).toHaveBeenCalledTimes(1)
})

it.each([true, false])('bounds repeated 503s across the startup window, recovery %s', async recover => {
  const fetch = vi.fn<typeof globalThis.fetch>(async () => new Response(null, { status: 503 }))
  const { result } = start(fetch)
  const check = recover ? expect(result).resolves.toEqual(session) : expect(result).rejects.toMatchObject({ status: 503 })
  await vi.advanceTimersByTimeAsync(60_000)
  if (recover) fetch.mockResolvedValueOnce(Response.json(session))
  await vi.advanceTimersByTimeAsync(20_000)
  await check
  expect(fetch).toHaveBeenCalledTimes(7)
})

it('reports timeout separately from cancellation', async () => {
  const { result } = start((_url, init) => new Promise((_resolve, reject) => {
    init?.signal?.addEventListener('abort', () => reject(new DOMException('Stopped', 'AbortError')))
  }))
  const check = expect(result).rejects.toMatchObject({ code: 'SESSION_TIMEOUT' })
  await vi.advanceTimersByTimeAsync(80_000)
  await check
})

it('cancels during backoff without replaying a request', async () => {
  const fetch = vi.fn<typeof globalThis.fetch>(async () => new Response(null, { status: 503 }))
  const { client, result } = start(fetch)
  const check = expect(result).rejects.toThrow()
  await vi.advanceTimersByTimeAsync(100)
  await client.cancelQueries()
  await vi.advanceTimersByTimeAsync(90_000)
  await check
  expect(fetch).toHaveBeenCalledTimes(1)
})
