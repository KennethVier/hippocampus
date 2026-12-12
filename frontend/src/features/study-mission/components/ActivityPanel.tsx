import { StudioArt, StudioIcon } from '../../../components/ui/StudioArt'
import type { StudyMissionActivity } from '../api/studyMissionContracts'

const panels = {
  EXPLANATION: ['Understanding', 'heart'],
  RETRIEVAL: ['Retrieval', 'bolt'],
  CONNECTION: ['Connection', 'link'],
  APPLICATION: ['Application', 'case'],
  VISUAL: ['Visual identification', 'eye'],
  REFLECTION: ['Reflection', 'spark'],
  FEEDBACK: ['Feedback', 'Review'],
} as const

interface PanelProps {
  type: StudyMissionActivity['type']
  outcome?: 'CORRECT' | 'INCORRECT'
  review: boolean
}

export function ActivityPanel({ type, outcome, review }: PanelProps) {
  const [label, symbol] = panels[type]
  return <div className="activity-panel" data-kind={type} data-review={review} aria-hidden="true">
    <span><StudioIcon name={review ? 'Review' : 'pulse'} /> {review ? 'Review' : 'Study mission'}</span>
    <strong>{outcome ? 'Feedback' : label}</strong>
    <StudioArt symbol={outcome ? (outcome === 'CORRECT' ? 'done' : 'Review') : symbol} />
  </div>
}
