import { StudioIcon } from '../../../components/ui/StudioArt'
import { useState, type FormEvent } from 'react'
import { Button, Textarea } from '../../../components/ui'
import type { ActivitySubmission, StudyMissionActivity } from '../api/studyMissionContracts'
import type { ActivityResponseInput } from '../api/studyMissionApi'

interface MissionInteractionProps {
  activity: StudyMissionActivity
  missionStatus: string
  submission: ActivitySubmission | null
  confirmedSubmission: boolean
  confirmedContinue: boolean
  isSubmitting: boolean
  isContinuing: boolean
  interactionBlocked: boolean
  error: string | null
  onSubmit: (input: ActivityResponseInput) => void
  onContinue: () => void
  onRetryState: () => void
}

export function MissionInteraction(props: MissionInteractionProps) {
  const { activity } = props
  const [responseText, setResponseText] = useState('')
  const [selectedOption, setSelectedOption] = useState('')

  const completed = activity.status === 'COMPLETED'
  const recorded = completed ? activity.recordedAnswer : undefined
  const live = props.submission?.activityId === activity.id ? props.submission : null
  const feedback = live ?? (recorded && { ...recorded, misconceptions: [] })
  const optionId = recorded?.optionId ?? selectedOption
  const answer = optionId && activity.content && 'options' in activity.content
    ? activity.content.options.find(option => option.id === optionId)?.text
    : responseText.trim()
  const canContinue = completed
    || activity.type === 'FEEDBACK' || activity.type === 'REFLECTION'
    || (activity.type === 'EXPLANATION' && activity.content !== null)
    || (activity.type === 'CONNECTION' && activity.content !== null && activity.content.question === null)
    || (props.confirmedSubmission && props.submission?.continuationAvailable === true)
  const responseKind = !completed && !props.confirmedSubmission ? responseKindFor(activity) : null
  const interactionDisabled = props.missionStatus !== 'ACTIVE' || props.interactionBlocked

  function submit(event: FormEvent) {
    event.preventDefault()
    if (responseKind === 'choice' && selectedOption) props.onSubmit({ selectedOption })
    if (responseKind === 'text' && responseText.trim()) props.onSubmit({ responseText: responseText.trim() })
  }

  return (
    <section aria-labelledby={`interaction-${activity.id}`} className="mission-interaction">
      <h2 className="sr-only" id={`interaction-${activity.id}`}>Your response</h2>
      {feedback ? <SubmissionFeedback submission={feedback} answer={answer} /> : null}
      {props.error ? <p className="mission-action-error" role="alert">{props.error}</p> : null}

      {responseKind ? (
        <form onSubmit={submit}>
          {responseKind === 'choice' && (activity.type === 'RETRIEVAL' || activity.type === 'VISUAL') && activity.content && 'options' in activity.content ? (
            <fieldset disabled={props.isSubmitting || interactionDisabled}>
              <legend>Select one answer</legend>
              <div className="mission-choice-list">
                {activity.content.options.map((option, index) => (
                  <label key={option.id}>
                    <input
                      checked={selectedOption === option.id}
                      maxLength={256}
                      name={`answer-${activity.id}`}
                      onChange={() => setSelectedOption(option.id)}
                      type="radio"
                      value={option.id}
                    />
                    <span className="choice-letter" aria-hidden="true">{index < 26 ? String.fromCharCode(65 + index) : index + 1}</span>
                    <span>{option.text}</span>
                    <StudioIcon name="done" />
                  </label>
                ))}
              </div>
            </fieldset>
          ) : (
            <Textarea
              disabled={props.isSubmitting || interactionDisabled}
              label="Response"
              maxLength={8000}
              onChange={(event) => setResponseText(event.target.value)}
              rows={4}
              value={responseText}
            />
          )}
          <Button
            disabled={props.isSubmitting || interactionDisabled || (responseKind === 'choice' ? !selectedOption : !responseText.trim())}
            type="submit"
          >
            {props.isSubmitting ? 'Submitting…' : 'Submit response'} <StudioIcon name="next" />
          </Button>
        </form>
      ) : null}

      {canContinue ? (
        props.confirmedContinue ? (
          <div className="mission-reload-state">
            <p>The interaction was saved. Reload the latest mission state to continue.</p>
            <Button onClick={props.onRetryState} variant="secondary">Reload mission state</Button>
          </div>
        ) : (
          <Button disabled={props.isContinuing || interactionDisabled} onClick={props.onContinue}>
            {props.isContinuing ? 'Continuing…' : 'Continue'} <StudioIcon name="next" />
          </Button>
        )
      ) : null}
    </section>
  )
}

function responseKindFor(activity: StudyMissionActivity): 'choice' | 'text' | null {
  if (activity.type === 'CONNECTION' && activity.content?.question) return 'text'
  if (activity.type === 'APPLICATION' && activity.content !== null) return 'text'
  if (activity.type === 'VISUAL' && activity.content && 'options' in activity.content) return 'choice'
  if (activity.type !== 'RETRIEVAL' || activity.content === null) return null
  return activity.content.subtype === 'MCQ' && activity.content.options.length > 0 ? 'choice' : 'text'
}

function focusFeedback(node: HTMLDivElement | null) {
  node?.focus()
}

function SubmissionFeedback({ submission, answer }: {
  submission: Pick<ActivitySubmission, 'outcome' | 'feedback' | 'correctConcepts' | 'missingConcepts' | 'misconceptions'>
  answer?: string
}) {
  return (
    <div role="status" tabIndex={-1} ref={focusFeedback} data-outcome={submission.outcome} className="mission-feedback">
      <p className="mission-feedback-outcome">{displayLabel(submission.outcome)}</p>
      {answer && <p>Your answer: <strong>{answer}</strong></p>}
      <p>{submission.feedback}</p>
      <FeedbackList heading="Correct concepts" items={submission.correctConcepts} />
      <FeedbackList heading="Concepts to revisit" items={submission.missingConcepts} />
      <FeedbackList heading="Misconceptions" items={submission.misconceptions} />
    </div>
  )
}

function FeedbackList({ heading, items }: { heading: string; items: string[] }) {
  if (items.length === 0) return null
  return <div className="feedback-detail"><h3>{heading}</h3><ul>{items.map((item) => <li key={item}>{item}</li>)}</ul></div>
}

function displayLabel(value: string) {
  return value.toLowerCase().split('_').map((part) => part.charAt(0).toUpperCase() + part.slice(1)).join(' ')
}
