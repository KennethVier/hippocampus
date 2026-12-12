import { ActivityPanel } from '../components/ActivityPanel'
import { useEffect, useRef } from 'react'
import { studentMessage } from '../../../api/studentMessage'
import { MissionSummary } from "../components/MissionSummary"
import { Link, useParams } from 'react-router'
import { z } from 'zod'
import { ApiError } from '../../../api/apiClient'
import { Button, ErrorState, Skeleton } from '../../../components/ui'
import { ActivityRenderer } from '../components/ActivityRenderer'
import { MissionInteraction } from '../components/MissionInteraction'
import { MissionTimer } from '../components/MissionTimer'
import { SourcePanel } from '../components/SourcePanel'
import { useStudyMission } from '../hooks/useStudyMission'
import '../studyMission.css'

export function StudyMissionPage() {
  const rawMissionId = useParams().missionId
  const missionId = rawMissionId && z.uuid().safeParse(rawMissionId).success ? rawMissionId : null
  return missionId ? <Mission key={missionId} missionId={missionId} /> : <UnavailableMission />
}

function Mission({ missionId }: { missionId: string }) {
  const studyMission = useStudyMission(missionId)
  const { mission } = studyMission

  const currentId = mission.data?.currentActivity?.id
  const previousId = useRef<string | undefined>(undefined)
  const region = useRef<HTMLElement>(null)
  useEffect(() => {
    if (previousId.current && currentId !== previousId.current) {
      region.current?.querySelector<HTMLElement>('.mission-activity h2, #summary-title')?.focus()
    }
    previousId.current = currentId
  }, [currentId, mission.data?.status])

  if (mission.isPending) return <MissionLoading />
  if (mission.data === undefined) {
    if (isMissingMission(mission.error)) return <UnavailableMission />
    return <ErrorState title="Study mission could not be loaded" description={studentMessage(mission.error, 'Try again when you are ready.')} action={<Button onClick={() => void mission.refetch()}>Try again</Button>} />
  }

  const current = mission.data
  const activity = current.currentActivity
  const identifying = activity?.type === 'VISUAL' && activity.status !== 'COMPLETED'
  return (
    <section ref={region} aria-labelledby="study-mission-title" className="study-mission-page">
      <header className="mission-header">
        <div>
          <p className="mission-eyebrow">Focused study</p>
          <h1 id="study-mission-title">Study Mission</h1>
        </div>
        <div className="mission-header-actions">
          <dl className="mission-context">
            {current.stage !== null ? <div><dt>Stage</dt><dd>{displayLabel(current.stage)}</dd></div> : null}
            <div><dt>Status</dt><dd>{displayLabel(current.status)}</dd></div>
          </dl>
          <MissionTimer availableTimeMinutes={current.availableTimeMinutes} status={current.status} />
          {current.status === 'ACTIVE' ? <Button disabled={studyMission.busy || studyMission.conflictStale} onClick={studyMission.pause} variant="secondary">{studyMission.isPausing ? 'Pausing…' : 'Pause'}</Button> : null}
          {current.status === 'PAUSED' ? <Button disabled={studyMission.busy || studyMission.conflictStale} onClick={studyMission.resume}>{studyMission.isResuming ? 'Resuming…' : 'Resume'}</Button> : null}
        </div>
      </header>

      {studyMission.notice ? <div className="mission-conflict" role="status"><span>{studyMission.notice}</span><Button onClick={studyMission.dismissNotice} variant="tertiary">Dismiss</Button></div> : null}
      {studyMission.conflictReloadFailed ? <div className="mission-refetch-error" role="alert"><span>{studyMission.conflictReloadMessage}</span><Button disabled={studyMission.isReloadingConflict} onClick={() => void studyMission.reloadMissionState()} variant="secondary">{studyMission.isReloadingConflict ? 'Reloading…' : 'Reload mission state'}</Button></div> : null}
      {mission.isError && mission.data !== undefined && !studyMission.conflictStale ? <div className="mission-refetch-error" role="alert"><span>{studentMessage(mission.error, 'The latest mission state could not be loaded.')}</span><Button onClick={() => void mission.refetch()} variant="secondary">Try again</Button></div> : null}

      {current.status === "COMPLETED" ? <MissionSummary id={current.id} review={!!current.reviewMission} />
        : current.status === "STOPPED" ? <section><h2>Mission stopped</h2><Link to="/home">Return home</Link></section>
        : current.currentActivity === null ? (
        <section className="mission-empty" aria-labelledby="mission-empty-heading">
          <p className="mission-eyebrow">Current learning activity</p>
          <h2 id="mission-empty-heading">No activity is available right now</h2>
          <p>This mission has no current activity to present.</p>
          {current.status === 'ACTIVE' && !current.reviewMission &&
            <Button disabled={studyMission.busy || studyMission.conflictStale} onClick={() => studyMission.prepare()}>Prepare activity</Button>}
          {current.reviewMission && <Link to="/review">Check review preparation</Link>}
          {studyMission.interactionError && <p role="alert">{studyMission.interactionError}</p>}
        </section>
      ) : (
        <div className="mission-learning-layout">
          <div className="mission-stage" key={current.currentActivity.id}>
            <ActivityPanel type={current.currentActivity.type} review={!!current.reviewMission}
              outcome={studyMission.submission?.activityId === current.currentActivity.id ? studyMission.submission.outcome : current.currentActivity.recordedAnswer?.outcome} />
            <div className="mission-main-column">
              <ActivityRenderer interactive={current.currentActivity.type === "RETRIEVAL" && current.currentActivity.content?.subtype === "MCQ"} activity={current.currentActivity} />
              <MissionInteraction
                activity={current.currentActivity}
                confirmedContinue={studyMission.confirmedContinueId === current.currentActivity.id}
                confirmedSubmission={studyMission.confirmedSubmissionId === current.currentActivity.id}
                error={studyMission.interactionError}
                isContinuing={studyMission.isContinuing}
                isSubmitting={studyMission.isSubmitting}
                interactionBlocked={studyMission.busy || studyMission.conflictStale}
                missionStatus={current.status}
                onContinue={() => studyMission.continueMission(current.currentActivity!.id)}
                onRetryState={() => void mission.refetch()}
                onSubmit={(input) => studyMission.submitResponse(current.currentActivity!.id, input)}
                submission={studyMission.submission}
              />
            </div>
          </div>
          <SourcePanel
            citationPath={identifying ? undefined : `/api/study-missions/${current.id}/activities/${current.currentActivity.id}/citations/`}
            sources={identifying ? current.currentActivity.sources.map(source => ({ ...source, displayLabel: null })) : current.currentActivity.sources}
          />
        </div>
      )}
    </section>
  )
}

function MissionLoading() {
  return <section aria-label="Loading Study Mission" className="study-mission-page"><Skeleton label="Loading Study Mission" /><div className="mission-loading-layout"><Skeleton /><Skeleton /></div></section>
}

function UnavailableMission() {
  return <ErrorState title="Study mission unavailable" description="This study mission could not be found or is not available to you." />
}

function isMissingMission(error: unknown): boolean {
  return error instanceof ApiError && (error.code === 'STUDY_MISSION_NOT_FOUND' || error.status === 404)
}

function displayLabel(value: string): string {
  return value.toLowerCase().split('_').map((part) => part.charAt(0).toUpperCase() + part.slice(1)).join(' ')
}
