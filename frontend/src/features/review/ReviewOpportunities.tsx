import { useQuery } from '@tanstack/react-query'
import { Button } from '../../components/ui'
import { studentMessage } from '../../api/studentMessage'
import { readWorkspace } from '../workspace/workspaceApi'
import { listDueReviews, refreshReviews, reviewKeys, reviewReason } from './reviewApi'

type Pending = { topicName?: string, reason: string, eligibleAt: string }

export function ReviewOpportunities({ topicId, upcoming }: { topicId?: string, upcoming: Pending[] }) {
  const queue = useQuery({ queryKey: reviewKeys.due, queryFn: ({ signal }) => listDueReviews(signal) })
  // Only a deliberate click reconciles evidence. Never replay the POST on mount or reconnect.
  const check = useQuery({
    queryKey: [...reviewKeys.all, 'check', topicId ?? 'home'],
    enabled: false, retry: false, gcTime: 0, networkMode: 'always',
    queryFn: async ({ signal }) => {
      const due = await refreshReviews(signal)
      const snapshot = await readWorkspace(signal, topicId)
      return { due, pending: snapshot.upcoming }
    },
  })
  const due = (check.data?.due ?? queue.data ?? []).filter(item => !topicId || item.topicId === topicId)
  const pending = check.data?.pending ?? upcoming
  const error = check.error ?? (!check.data && queue.error)
  return <>
    <div role="status">
      {check.isFetching ? 'Checking review opportunities…' : error
        ? studentMessage(error, 'Review availability could not be confirmed.')
        : check.data ? (!due.length && !pending.length ? 'No reviews scheduled at the last check.' : 'Review queue updated.')
          : 'Check for changes since your last practice.'}
    </div>
    {!error && !check.isFetching && <>
      {due.slice(0, 4).map(item => <p key={item.id}><strong>{item.subtopicName ?? item.topicName}</strong> {reviewReason(item.reason)}
        <small>{item.startUnavailableReason === 'REVIEW_VISUAL_ASSESSMENT_UNSUPPORTED' ? 'Visual review is unavailable.' : item.startUnavailableReason ? 'Review unavailable.' : 'Available now · Eligible from ' + new Date(item.eligibleAt).toLocaleString()}</small></p>)}
      {pending.map((item, index) => <p key={index}>{item.topicName && <strong>{item.topicName}</strong>} {reviewReason(item.reason)} <small>Expected from {new Date(item.eligibleAt).toLocaleString()}</small></p>)}
    </>}
    <Button variant="secondary" disabled={check.isFetching} onClick={() => void check.refetch({ cancelRefetch: false })}>
      {error ? 'Retry review check' : 'Check for reviews'}
    </Button>
  </>
}
