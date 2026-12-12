import { useReviewQueue } from './useReviewQueue'
import { Button } from '../../components/ui'
import { studentMessage } from '../../api/studentMessage'
import { reviewReason } from './reviewApi'

type Pending = { topicName?: string, reason: string, eligibleAt: string }

export function ReviewOpportunities({ topicId, upcoming }: { topicId?: string, upcoming: Pending[] }) {
  const { check, checking, checked, error, queue } = useReviewQueue()
  const due = (queue ?? []).filter(item => !topicId || item.topicId === topicId)
  return <>
    <div role="status">
      {checking ? 'Checking review opportunities…' : error
        ? studentMessage(error, 'Review availability could not be confirmed.')
        : checked ? (!due.length && !upcoming.length ? 'No reviews scheduled at the last check.' : 'Review queue updated.')
          : 'Check for changes since your last practice.'}
    </div>
    {!error && !checking && <>
      {due.slice(0, 4).map(item => <p key={item.id}><strong>{item.subtopicName ?? item.topicName}</strong> {reviewReason(item.reason)}
        <small>{item.startUnavailableReason === 'REVIEW_VISUAL_ASSESSMENT_UNSUPPORTED' ? 'Visual review is unavailable.' : item.startUnavailableReason ? 'Review unavailable.' : 'Available now · Eligible from ' + new Date(item.eligibleAt).toLocaleString()}</small></p>)}
      {upcoming.map((item, index) => <p key={index}>{item.topicName && <strong>{item.topicName}</strong>} {reviewReason(item.reason)} <small>Expected from {new Date(item.eligibleAt).toLocaleString()}</small></p>)}
    </>}
    <Button variant="secondary" disabled={checking} onClick={check}>
      {error ? 'Retry review check' : 'Check for reviews'}
    </Button>
  </>
}
