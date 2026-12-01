import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query'
import { useEffect, useRef } from 'react'
import { useNavigate } from 'react-router'
import { z } from 'zod'

import { ApiError } from '../../api/apiClient'
import { Button, EmptyState, ErrorState, Skeleton } from '../../components/ui'
import { registerPrivateClientCleanup } from '../auth/clearPrivateClientState'
import { currentSessionQueryKey, isAuthenticationRequired } from '../auth/currentSessionQuery'
import { listRecoverableReviews, refreshReviews, reviewKeys, startReview } from './reviewApi'
import './review.css'

function reviewReason(code: string) {
  switch (code) {
    case 'RECENT_INCORRECT': return 'A recent response was incorrect.'
    case 'WEAK_EVIDENCE': return 'Your learning evidence for this area is weak.'
    case 'DEVELOPING_EVIDENCE': return 'Your learning evidence for this area is still developing.'
    case 'SPACED_RETENTION': return 'It is time to check what you remember.'
    default: return 'The review reason is unavailable.'
  }
}

const priorityLabel = { HIGH: 'High', MEDIUM: 'Medium', LOW: 'Low' }
const dateTime = new Intl.DateTimeFormat(undefined, { dateStyle: 'medium', timeStyle: 'short' })

export function ReviewPage() {
  const client = useQueryClient()
  const navigate = useNavigate()
  const inFlight = useRef<AbortController | null>(null)
  const due = useQuery({
    queryKey: reviewKeys.due,
    queryFn: ({ signal }) => refreshReviews(signal),
    refetchOnMount: 'always',
    refetchOnWindowFocus: false,
    refetchOnReconnect: false,
    networkMode: 'always',
  })
  const recovery = useQuery({ queryKey: reviewKeys.recovery, queryFn: ({ signal }) => listRecoverableReviews(signal) })

  useEffect(() => {
    const abort = () => inFlight.current?.abort()
    const unregister = registerPrivateClientCleanup(abort)
    return () => { unregister(); abort() }
  }, [])

  const sessionExpired = isAuthenticationRequired(due.error)
  useEffect(() => {
    if (sessionExpired) void client.invalidateQueries({ queryKey: currentSessionQueryKey })
  }, [client, sessionExpired])

  const action = useMutation({
    retry: false,
    mutationFn: ({ id, signal }: { id: string; signal: AbortSignal }) => startReview(id, signal),
    onSuccess: async (result, { signal }) => {
      if (signal.aborted) return
      await client.invalidateQueries({ queryKey: reviewKeys.all, refetchType: 'none' })
      if (!signal.aborted) navigate('/missions/' + result.missionId)
    },
    onError: async (error, { signal }) => {
      if (signal.aborted) return
      if (isAuthenticationRequired(error)) {
        await client.invalidateQueries({ queryKey: currentSessionQueryKey })
        return
      }
      // Preparation can fail after the server has linked a mission to this review.
      await client.invalidateQueries({ queryKey: reviewKeys.all })
    },
    onSettled: (_result, _error, { signal }) => {
      if (inFlight.current?.signal === signal) inFlight.current = null
    },
  })

  const checking = due.isFetching || !due.isFetchedAfterMount
  const queue = due.isSuccess && !checking ? due.data : undefined
  const busy = checking || action.isPending
  const failedReviewId = action.isError ? action.variables.id : undefined
  const canRetryUnconfirmedStart = queue && recovery.isSuccess
    && !reviewUnavailable(action.error) && !isAuthenticationRequired(action.error)
    && !queue.some((review) => review.id === failedReviewId)
    && !recovery.data.some((review) => review.reviewId === failedReviewId)

  function checkForReviews() {
    if (!inFlight.current) void due.refetch({ cancelRefetch: false })
  }

  function start(id: string) {
    if (busy || inFlight.current) return
    const controller = new AbortController()
    inFlight.current = controller
    action.mutate({ id, signal: controller.signal })
  }

  return (
    <section className="review-page" aria-labelledby="review-title">
      <header className="review-header">
        <div><h1 id="review-title">Review</h1><p>See what to revisit and why.</p></div>
        <Button variant="secondary" disabled={busy} onClick={checkForReviews}>
          {checking ? 'Checking…' : 'Check for reviews'}
        </Button>
      </header>
      {action.isError ? <p role="alert">{reviewActionError(action.error)}</p> : null}
      {failedReviewId && canRetryUnconfirmedStart ? <Button onClick={() => start(failedReviewId)}>Retry starting the same review</Button> : null}
      {recovery.isPending ? <Skeleton label="Checking for reviews that need preparation" /> : null}
      {recovery.isError ? <ErrorState title="Review preparation status could not be loaded" description="Try again to check for reviews awaiting preparation." action={<Button onClick={() => void recovery.refetch()}>Try again</Button>} /> : null}
      {!recovery.isError && recovery.data?.length ? (
        <section aria-labelledby="review-recovery-title">
          <h2 id="review-recovery-title">Reviews awaiting preparation</h2>
          <ul className="review-list">
            {recovery.data.map((review) => (
              <li className="review-card" key={review.reviewId}>
                <ReviewTarget {...review} />
                <p>Preparation did not finish. Retry to continue with the same mission.</p>
                <Button aria-label={'Retry preparation for ' + (namedConcept(review.conceptKey) ?? review.subtopicName ?? review.topicName)} disabled={busy} onClick={() => start(review.reviewId)}>
                  {action.isPending && action.variables.id === review.reviewId ? 'Preparing…' : 'Retry preparation'}
                </Button>
              </li>
            ))}
          </ul>
        </section>
      ) : null}
      <section aria-labelledby="due-reviews-title">
        <h2 id="due-reviews-title">Due reviews</h2>
        {checking ? <Skeleton label="Checking for due reviews" /> : null}
        {!checking && due.isError ? <ErrorState title="Due reviews could not be checked" description="Try again to reconcile your review queue." action={<Button disabled={busy} onClick={checkForReviews}>Try again</Button>} /> : null}
        {queue?.length === 0 ? <EmptyState title="No reviews due" description="Check again when you are ready to review." /> : null}
        {queue?.length ? (
          <ul className="review-list">
            {queue.map((review) => (
              <li className="review-card" key={review.id}>
                <ReviewTarget {...review} />
                <p>{reviewReason(review.reason)}</p>
                <dl className="review-details">
                  <div><dt>Priority</dt><dd>{priorityLabel[review.priority]}</dd></div>
                  <div>
                    <dt>Availability</dt>
                    <dd>{review.startUnavailableReason ? 'Unavailable' : 'Available now'} · <time dateTime={review.eligibleAt}>{dateTime.format(new Date(review.eligibleAt))}</time></dd>
                  </div>
                </dl>
                {review.startUnavailableReason
                  ? <p>{review.startUnavailableReason === 'REVIEW_VISUAL_ASSESSMENT_UNSUPPORTED'
                    ? 'Visual assessment reviews are unavailable in this version.'
                    : 'This review cannot be started right now.'}</p>
                  : <Button aria-label={'Start review for ' + (namedConcept(review.conceptKey) ?? review.subtopicName ?? review.topicName)} disabled={busy} onClick={() => start(review.id)}>
                      {action.isPending && action.variables.id === review.id ? 'Preparing…' : 'Start review'}
                    </Button>}
              </li>
            ))}
          </ul>
        ) : null}
      </section>
    </section>
  )
}

function ReviewTarget({ topicName, subtopicName, conceptKey }: {
  topicName: string
  subtopicName: string | null
  conceptKey: string | null
}) {
  return (
    <div>
      <h3>{topicName}</h3>
      {subtopicName ? <p>{subtopicName}</p> : null}
      {namedConcept(conceptKey) ? <p>{conceptKey}</p> : null}
    </div>
  )
}

function namedConcept(concept: string | null) {
  const canonicalKey = concept?.match(/^(?:topic|subtopic):(.+)$/)
  return canonicalKey && z.uuid().safeParse(canonicalKey[1]).success ? null : concept
}

function reviewActionError(error: unknown) {
  if (reviewUnavailable(error)) {
    return 'This review is no longer available.'
  }
  return 'The review could not be prepared. Check the queue to retry.'
}

function reviewUnavailable(error: unknown) {
  return error instanceof ApiError && (error.status === 404
    || error.code === 'REVIEW_NOT_AVAILABLE'
    || error.code === 'REVIEW_VISUAL_ASSESSMENT_UNSUPPORTED')
}
