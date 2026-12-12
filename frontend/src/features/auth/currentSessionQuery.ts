import { clearPrivateResources } from "./clearPrivateClientState"
import { queryOptions } from '@tanstack/react-query'

import { ApiError } from '../../api/apiClient'
import { getCurrentSession } from './authApi'

export const currentSessionQueryKey = ['auth', 'current-session'] as const

export const currentSessionQueryOptions = queryOptions({
  queryKey: currentSessionQueryKey,
  queryFn: async ({ signal, client }) => {
    const session = await readSession(signal)
    const previous = client.getQueryData<{ userId: string }>(currentSessionQueryKey)
    if (!signal.aborted && previous && previous.userId !== session.userId) {
      clearPrivateResources()
      client.removeQueries({ predicate: query => query.queryKey[0] !== "auth" })
      client.getMutationCache().clear()
    }
    return session
  },
  staleTime: 0,
  refetchOnMount: 'always',
  refetchOnWindowFocus: true,
  retry: false,
})

// Document 23 allows about a minute for spin-up. Bound the entire sequence,
// including each fetch and each backoff, and never replay an unsafe request.
const delays = [1000, 3000, 7000, 12000, 18000, 24000]

async function readSession(signal: AbortSignal) {
  const deadline = new AbortController()
  const timer = setTimeout(() => deadline.abort(), 80_000)
  const combined = AbortSignal.any([signal, deadline.signal])
  try {
    for (let attempt = 0; ; attempt++) {
      try {
        return await getCurrentSession(combined)
      } catch (error) {
        if (combined.aborted || !(error instanceof ApiError) || attempt >= delays.length) throw error
        if (error.kind !== 'network' && ![502, 503, 504].includes(error.status ?? 0)) throw error
        if (!navigator.onLine) throw error
        await new Promise<void>((resolve, reject) => {
          const delay = setTimeout(() => {
            combined.removeEventListener('abort', cancel)
            resolve()
          }, delays[attempt])
          function cancel() {
            clearTimeout(delay)
            reject(combined.reason)
          }
          combined.addEventListener('abort', cancel, { once: true })
        })
      }
    }
  } catch (error) {
    if (signal.aborted) throw signal.reason
    if (deadline.signal.aborted) throw new ApiError({
      kind: 'aborted', status: null, code: 'SESSION_TIMEOUT', message: 'The session check timed out.',
    })
    throw error
  } finally {
    clearTimeout(timer)
  }
}

export function isAuthenticationRequired(error: unknown): boolean {
  return error instanceof ApiError
    && error.status === 401
    && error.code === 'AUTHENTICATION_REQUIRED'
}
