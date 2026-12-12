import type {
  ApplicationActivity,
  ConnectionActivity,
  ExplanationActivity,
  RetrievalActivity,
  StudyMissionActivity,
} from '../api/studyMissionContracts'
import { useParams } from 'react-router'
import { resolveApiUrl } from '../../../api/apiConfig'
import { lazy, Suspense } from 'react'
import type { ReactNode } from 'react'

const MedicalImageViewer = lazy(() => import('./MedicalImageViewer').then(module => ({ default: module.MedicalImageViewer })))

export interface ActivityRendererProps {
  activity: StudyMissionActivity
  interactive?: boolean
}

export function ActivityRenderer({ activity, interactive = false }: ActivityRendererProps) {
  const { missionId } = useParams()
  switch (activity.type) {
    case 'EXPLANATION':
      return <ActivityShell activity={activity}><ExplanationPresentation activity={activity} /></ActivityShell>
    case 'RETRIEVAL':
      return <ActivityShell activity={activity}><RetrievalPresentation activity={activity} interactive={interactive} /></ActivityShell>
    case 'CONNECTION':
      return <ActivityShell activity={activity}><ConnectionPresentation activity={activity} /></ActivityShell>
    case 'APPLICATION':
      return <ActivityShell activity={activity}><ApplicationPresentation activity={activity} /></ActivityShell>
    case 'VISUAL': {
      const figure = activity.content
      if (figure && 'limitation' in figure) {
        return <ActivityShell activity={activity}><NeutralActivityState>{figure.limitation}</NeutralActivityState></ActivityShell>
      }
      const source = activity.sources.find(item => item.sourceReferenceId === figure?.sourceReferenceId)
      if (figure && source && missionId) {
        const url = resolveApiUrl(`/api/study-missions/${missionId}/activities/${activity.id}/figures/${source.sourceReferenceId}`)
        return <ActivityShell activity={activity}>
          <p className="mission-question">{figure.question}</p>
          <Suspense fallback={<p role="status">Loading figure…</p>}><MedicalImageViewer key={url} imageUrl={url} source={source.materialTitle} page={source.pageNumber} caption={activity.status === "COMPLETED" ? figure.caption : null} /></Suspense>
          {figure.limitations.length > 0 && <ContentList heading="Keep in mind" items={figure.limitations} />}
        </ActivityShell>
      }
      return <ActivityShell activity={activity}><NeutralActivityState>Visual learning content is not available for this activity yet.</NeutralActivityState></ActivityShell>
    }
    case 'FEEDBACK':
      return <ActivityShell activity={activity}><NeutralActivityState>Consider the explanation from your last response before continuing.</NeutralActivityState></ActivityShell>
    case 'REFLECTION':
      return <ActivityShell activity={activity}><NeutralActivityState>Recall one idea you can now explain and one you want to revisit.</NeutralActivityState></ActivityShell>
  }

  return assertNever(activity)
}

function ActivityShell({ activity, children }: { activity: StudyMissionActivity; children: ReactNode }) {
  return (
    <article aria-labelledby={`activity-${activity.id}`} className="mission-activity" data-activity={activity.type}>
      <header className="mission-activity-heading">
        <div>
          <p className="mission-eyebrow sr-only">Current learning activity</p>
          <h2 tabIndex={-1} aria-live="polite" id={`activity-${activity.id}`}>{activityTitle(activity.type)}</h2>
        </div>
        {activity.classification === 'SUPPLEMENTAL_GENERATED' ? (
          <span className="mission-context-label">Additional medical context</span>
        ) : null}
      </header>
      {children}
    </article>
  )
}

function ExplanationPresentation({ activity }: { activity: ExplanationActivity }) {
  if (activity.content === null) return <NeutralActivityState>Content is not available for this activity yet.</NeutralActivityState>
  const { concept, explanation, keyPoints, limitations } = activity.content
  return <div className="mission-reading"><p className="mission-concept">{concept}</p><p className="mission-explanation">{explanation}</p>{keyPoints.length > 0 && <details className="mission-points" open>
    <summary>Key points</summary>
    <ul>{keyPoints.map((point, index) => <li key={index}>{point}</li>)}</ul>
  </details>}{limitations.length > 0 ? <ContentList heading="Keep in mind" items={limitations} /> : null}</div>
}

function RetrievalPresentation({ activity, interactive }: { activity: RetrievalActivity; interactive: boolean }) {
  if (activity.content === null) return <NeutralActivityState>Content is not available for this activity yet.</NeutralActivityState>
  const { concept, question, options, limitations } = activity.content
  return <div><p className="mission-concept">{concept}</p><p className="mission-question">{question}</p>{!interactive && options.length > 0 && <ol className="mission-options" aria-label="Answer options">{options.map((option) => <li key={option.id}>{option.text}</li>)}</ol>}{limitations.length > 0 ? <ContentList heading="Keep in mind" items={limitations} /> : null}</div>
}

function ConnectionPresentation({ activity }: { activity: ConnectionActivity }) {
  if (activity.content === null) return <NeutralActivityState>Content is not available for this activity yet.</NeutralActivityState>
  const { fromConcept, toConcept, relationshipType, relationship, whyItMatters, question, limitations } = activity.content
  return <div><div className="mission-connection"><p><span>{fromConcept}</span><span aria-hidden="true">→</span><span>{toConcept}</span></p><p className="mission-relationship-type">{relationshipType}</p></div><p className="mission-explanation">{relationship}</p><section><h3>Why it matters</h3><p>{whyItMatters}</p></section>{question ? <p className="mission-question">{question}</p> : null}{limitations.length > 0 ? <ContentList heading="Keep in mind" items={limitations} /> : null}</div>
}

function ApplicationPresentation({ activity }: { activity: ApplicationActivity }) {
  if (activity.content === null) return <NeutralActivityState>Content is not available for this activity yet.</NeutralActivityState>
  const { scenario, question, targetConcept, limitations } = activity.content
  return <div><p className="mission-concept">Apply: {targetConcept}</p><section className="mission-scenario" aria-labelledby={`scenario-${activity.id}`}><h3 id={`scenario-${activity.id}`}>Scenario</h3><p>{scenario}</p></section><h3 className="case-task">Your task</h3><p className="mission-question">{question}</p>{limitations.length > 0 ? <ContentList heading="Keep in mind" items={limitations} /> : null}</div>
}

function ContentList({ heading, items }: { heading: string; items: string[] }) {
  return <section className="mission-content-section"><h3>{heading}</h3><ul>{items.map((item, index) => <li key={`${heading}-${index}`}>{item}</li>)}</ul></section>
}

function NeutralActivityState({ children }: { children: ReactNode }) {
  return <p className="mission-neutral-state">{children}</p>
}

function activityTitle(type: StudyMissionActivity['type']): string {
  switch (type) {
    case 'EXPLANATION': return 'Explanation'
    case 'RETRIEVAL': return 'Retrieval practice'
    case 'CONNECTION': return 'Learning connection'
    case 'APPLICATION': return 'Application'
    case 'VISUAL': return 'Visual activity'
    case 'FEEDBACK': return 'Feedback'
    case 'REFLECTION': return 'Reflection'
  }
  return assertNever(type)
}

function assertNever(value: never): never {
  throw new Error(`Unhandled activity type: ${String(value)}`)
}
