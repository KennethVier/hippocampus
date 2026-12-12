import { StudioArt } from '../../../components/ui/StudioArt'
import { studyMissionKeys } from '../queries/studyMissionQueries'
import { useQuery } from '@tanstack/react-query'
import { Link } from 'react-router'
import { z } from 'zod'
import { apiClient } from '../../../api/apiClient'
import { ReadState } from '../../../components/ui/ReadState'
import { reviewReason } from '../../review/reviewApi'
import '../../workspace/workspace.css'

const summary = z.object({
  topicId: z.uuid(),
  practice: z.array(z.object({ objective: z.string(), activity: z.string(), outcome: z.string().nullable() })),
  reviews: z.array(z.object({ reason: z.string(), eligibleAt: z.iso.datetime({ offset: true }) })),
})
const labels: Record<string, string> = {
  UNDERSTANDING_ATTEMPT: 'Understanding', RETRIEVAL_ATTEMPT: 'Retrieval', VISUAL_IDENTIFICATION: 'Identification',
  CONNECTION_ATTEMPT: 'Connection', APPLICATION_ATTEMPT: 'Application',
}

export function MissionSummary({ id, review }: { id: string, review: boolean }) {
  const recap = useQuery({
    gcTime: 0,
    queryKey: [...studyMissionKeys.detail(id), 'summary'],
    queryFn: async ({ signal }) => summary.parse(await apiClient.requestJson('/api/study-missions/' + id + '/summary', { signal })),
  })
  return <section className="recap" aria-labelledby="summary-title">
    <header><StudioArt symbol="done" />
    <h2 tabIndex={-1} id="summary-title" aria-live="polite">{review ? 'Review complete' : 'Mission complete'}</h2>
    <p>Practice is complete. A single session cannot establish mastery.</p></header>
    <ReadState label="Mission summary" query={recap}>{data => {
      const objectives = [...new Set(data.practice.map(row => row.objective))]
      return <>
        <div className="practice-objectives"><h3>Practiced objectives</h3>
        {!objectives.length && <p>No practiced objectives were recorded.</p>}
        {objectives.map(objective => <p key={objective}>{objective}</p>)}
        </div><section><h3>Evidence from this mission</h3>
        <div className="recap-evidence">
        {data.practice.filter(item => item.outcome !== null).map((row, index) =>
          <p key={index} data-outcome={row.outcome} data-evidence={row.outcome === 'INCORRECT' ? 'WEAK' : undefined}>
            <strong>{row.outcome === 'CORRECT' ? 'Strength shown' : row.outcome === 'INCORRECT' ? 'Revisit' :
              row.outcome === 'PARTIAL' ? 'Partial evidence' : 'Insufficient evidence'}</strong> {labels[row.activity] ?? 'Practice'} · {row.objective}
          </p>)}
        {!data.practice.some(item => item.outcome) && <p>Insufficient evidence to identify strengths or weak areas.</p>}
        {objectives.filter(objective => data.practice.some(row => row.outcome) && !data.practice.some(row => row.objective === objective && row.outcome))
          .map(objective => <p key={objective}>Insufficient evidence · {objective}</p>)}
        </div></section><section><h3>Expected reviews for this topic</h3>
        {data.reviews.map((item, index) => <p key={index}>{reviewReason(item.reason)} Eligible from {new Date(item.eligibleAt).toLocaleString()}</p>)}
        {!data.reviews.length && <p>No upcoming review recorded. Check Review for new opportunities.</p>}
        </section><Link className="study-link" to={'/topics/' + data.topicId}>Continue Studying</Link>
      </>
    }}</ReadState>
    <nav aria-label="After practice"><Link to="/progress">View Progress</Link>
    <Link to="/review">Back to Review</Link>
    <Link to="/home">Finish</Link></nav>
  </section>
}
