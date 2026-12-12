import { studentMessage } from '../../api/studentMessage'
import { useQuery } from '@tanstack/react-query'

import { Button, EmptyState, ErrorState, Skeleton } from '../../components/ui'
import { dimensionLabels, getProgress, progressKey, type ProgressObservation } from './progressApi'
import './progress.css'

const stateLabel = {
  STRONG: 'Strong',
  DEVELOPING: 'Developing',
  WEAK: 'Weak',
  INSUFFICIENT_EVIDENCE: 'Insufficient Evidence',
}
const dateTime = new Intl.DateTimeFormat(undefined, { dateStyle: 'medium', timeStyle: 'short' })

export function ProgressPage() {
  const progress = useQuery({ queryKey: progressKey, queryFn: ({ signal }) => getProgress(signal) })
  const byTarget = new Map<string, ProgressObservation[]>()
  for (const observation of progress.data ?? []) {
    const key = JSON.stringify([observation.topicId, observation.subtopicId, observation.conceptKey])
    const rows = byTarget.get(key)
    if (rows) rows.push(observation)
    else byTarget.set(key, [observation])
  }

  return (
    <section className="progress-page" aria-labelledby="progress-title">
      <header><h1 id="progress-title">Progress</h1><p>See the evidence recorded from your learning activities.</p></header>
      {progress.isPending ? <Skeleton label="Loading progress evidence" /> : null}
      {progress.isError ? <ErrorState title="Progress could not be loaded" description={studentMessage(progress.error, 'Try again to see your learning evidence.')} action={<Button onClick={() => void progress.refetch()}>Try again</Button>} /> : null}
      {!progress.isError && progress.data?.length === 0
        ? <EmptyState title="Insufficient Evidence" description="Evidence will appear here as you complete assessed learning activities." />
        : null}
      {!progress.isError && [...byTarget].map(([key, observations]) => (
        <EvidenceCard key={key} observations={observations} />
      ))}
    </section>
  )
}

function EvidenceCard({ observations }: { observations: ProgressObservation[] }) {
  const { topicId, topicName, subtopicId, subtopicName, conceptKey } = observations[0]
  const namedConcept = conceptKey !== (subtopicId === null ? 'topic:' + topicId : 'subtopic:' + subtopicId)
    ? conceptKey : null
  const byDimension = new Map(observations.map((observation) => [observation.dimension, observation]))

  return (
    <article aria-label={[topicName, subtopicName, namedConcept].filter(Boolean).join(' · ')} className="progress-evidence">
      <h2>{topicName}</h2>
      {subtopicName ? <p>{subtopicName}</p> : null}
      {namedConcept ? <p>{namedConcept}</p> : null}
      <dl>
        {(Object.keys(dimensionLabels) as ProgressObservation['dimension'][]).map((dimension) => {
          const observation = byDimension.get(dimension)
          const state = observation?.state ?? 'INSUFFICIENT_EVIDENCE'
          return (
            <div key={dimension}>
              <dt>{dimensionLabels[dimension]}</dt>
              <dd>
                <span className="progress-state" data-state={state}>{stateLabel[state]}</span>
                {observation?.lastObservedAt ? (
                  <span className="progress-observed">
                    Last observed <time dateTime={observation.lastObservedAt}>{dateTime.format(new Date(observation.lastObservedAt))}</time>
                    {' · '}{observation.supportingEventCount} supporting {observation.supportingEventCount === 1 ? 'observation' : 'observations'}
                  </span>
                ) : null}
              </dd>
            </div>
          )
        })}
      </dl>
    </article>
  )
}
