import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query'
import { useCallback, useEffect, useRef } from 'react'
import { registerPrivateClientCleanup } from '../auth/clearPrivateClientState'
import { dueReviewsQuery, refreshReviews, reviewKeys } from './reviewApi'

export function useReviewQueue(checkOnEntry = false) {
  const client = useQueryClient()
  const active = useRef<AbortController | null>(null)
  const { mutate, isIdle, isPending, isSuccess, error } = useMutation({
    mutationKey: ['reviews', 'reconcile'],
    retry: false,
    networkMode: 'always',
    mutationFn: async (signal: AbortSignal) => {
      if (signal.aborted) return
      await refreshReviews(signal)
      if (signal.aborted) return
      // Discard pre-command reads, including an initial fetch without cached data.
      await client.cancelQueries({ queryKey: reviewKeys.due })
      if (signal.aborted) return
      await Promise.all([
        client.fetchQuery(dueReviewsQuery),
        client.invalidateQueries({ queryKey: ['learning-organization', 'workspace'] }, { throwOnError: true }),
        client.invalidateQueries({ predicate: ({ queryKey }) =>
          queryKey[0] === 'study-mission' && queryKey[2] === 'summary' }, { throwOnError: true }),
      ])
    },
    onSettled: (_result, _error, signal) => {
      if (active.current?.signal === signal) active.current = null
    },
  })
  const due = useQuery({ ...dueReviewsQuery, enabled: !checkOnEntry || isSuccess, staleTime: checkOnEntry ? Infinity : 0 })
  const check = useCallback(() => {
    if (active.current) return
    active.current = new AbortController()
    mutate(active.current.signal)
  }, [mutate])

  useEffect(() => {
    let mounted = true
    const abort = () => { active.current?.abort(); active.current = null }
    const unregister = registerPrivateClientCleanup(abort)
    // Ignore Strict Mode's discarded mount. Only Review entry or a click initiates a command.
    if (checkOnEntry) queueMicrotask(() => { if (mounted) check() })
    return () => { mounted = false; unregister(); abort() }
  }, [check, checkOnEntry])

  const checking = isPending || (checkOnEntry && isIdle) || due.isFetching
  const failure = error ?? due.error
  return { check, checking, checked: isSuccess, error: failure, queue: checking || failure ? undefined : due.data }
}
