import { StudioArt, StudioIcon } from '../../components/ui/StudioArt'
import { DailyInspiration } from './DailyInspiration'
import { studentMessage } from "../../api/studentMessage"
import { useMutation, useQuery } from '@tanstack/react-query'
import { useState } from 'react'
import { Link, useNavigate, useParams } from 'react-router'
import { z } from 'zod'
import { Button, Input, Select } from '../../components/ui'
import { ReadState } from '../../components/ui/ReadState'
import { listMaterials, MATERIALS_PAGE_SIZE } from '../materials/api/materialsApi'
import { materialKeys } from '../materials/queries/materialQueries'
import { displayMaterialStatus } from '../materials/materialPresentation'
import { dimensionLabels, getProgress, progressKey } from '../progress/progressApi'
import { listDueReviews, reviewKeys, reviewReason } from '../review/reviewApi'
import { launch, readSources, readWorkspace, type Sources, type Workspace } from './workspaceApi'
import './workspace.css'

export function WorkspacePage() {
  const { topicId } = useParams()
  const valid = !topicId || z.uuid().safeParse(topicId).success
  const workspace = useQuery({
    queryKey: ['learning-organization', 'workspace', topicId ?? 'home'],
    queryFn: ({ signal }) => readWorkspace(signal, topicId), enabled: valid, refetchOnMount: 'always',
  })
  if (!valid) return <><h1>Topic</h1><p role="alert">Topic unavailable.</p><Link to="/subjects">Back to Subjects</Link></>
  return <div className={topicId ? 'workspace topic-workspace' : 'workspace home-workspace'} key={topicId}>
    {!topicId && <header className="welcome">
      <h1 aria-label="Home">Learning <em>studio.</em></h1>
      <Link to="/subjects" aria-label="Quick Start Topic"><span>Quick Start Topic</span><StudioIcon name="add" /></Link>
    </header>}
    {topicId && !workspace.isSuccess && <h1>Topic</h1>}
    <div className={topicId ? 'topic-grid' : 'studio-grid'}>
      <ReadState query={workspace} label={topicId ? 'Topic' : 'Study history'}>{data => {
        const topic = data.topics[0]
        const recent = data.topics.filter(item => item.studiedAt)
        return <>
          {topicId && topic && <header className="workspace-focus topic-hero">
            <StudioArt symbol="heart" />
            <Link to={'/subjects/' + topic.subjectId}>{topic.subjectName}</Link>
            <h1>{topic.name}</h1>
            {topic.description && <p>{topic.description}</p>}
            <ResumeLinks missions={data.missions} />
          </header>}
          {data.missions.length > 0 ? (!topicId || !topic) && <Current missions={data.missions} /> : !topicId &&
            <section className="workspace-focus"><StudioArt symbol="book" /><h2>Quick Start Topic</h2>
              {topic ? <><p>Choose a topic to set your objective and study time.</p>
                {data.topics.map(item => <Link key={item.id} to={'/topics/' + item.id}>{item.subjectName} · {item.name}</Link>)}</>
                : <><p>Start with a subject, then add the topic you want to study.</p><Link className="study-link" to="/subjects">Set up Subjects</Link></>}
            </section>}
          {topicId && <TopicSources topicId={topicId} canStart={!workspace.isFetching && !data.missions.length} />}
          {!topicId && <Reviews upcoming={data.upcoming} />}
          {!topicId &&
            <section className="workspace-list recent-topics">
              <div className="list-heading"><h2>Recently Studied Topics</h2><Link to="/subjects">All subjects <StudioIcon name="next" /></Link></div>
              {recent.length === 0 && <p>Your topics will appear here after you practice.</p>}
              {recent.map(item => <Link key={item.id} to={'/topics/' + item.id}><small>{item.subjectName}</small><strong>{item.name}</strong><StudioIcon name="next" /></Link>)}
            </section>}
        </>
      }}</ReadState>
      {topicId && workspace.isError && <Link to="/subjects">Back to Subjects</Link>}
      {topicId ? <Evidence topicId={topicId} /> : <DailyInspiration />}
      {(topicId || workspace.isError) && <Reviews topicId={topicId} upcoming={workspace.data?.upcoming ?? []} />}
    </div>
    {!topicId && <RecentMaterials />}
  </div>
}

function Current({ missions }: { missions: Workspace['missions'] }) {
  return <section className="workspace-focus"><h2><StudioIcon name="bolt" />Continue Current Mission</h2>
    <StudioArt symbol="heart" />
    <p className="current-topic" data-long={missions[0].name.length > 14}>{missions[0].name}</p>
    <span>{missions[0].status === 'PAUSED' ? 'Paused' : 'In progress'} · Pick up where you left off</span>
    <ResumeLinks missions={missions} />
  </section>
}

function ResumeLinks({ missions }: { missions: Workspace['missions'] }) {
  return missions.map((item, index) => {
    const label = item.review ? 'Resume Review' : 'Resume Study Mission'
    const context = item.name + (item.status === 'PAUSED' ? ' (paused)' : '')
    return <Link key={item.id} to={'/missions/' + item.id} className={index === 0 ? 'study-link' : undefined}
      aria-label={label + ' · ' + context}>
      {label}{index > 0 && ' · ' + context} <StudioIcon name="next" />
    </Link>
  })
}

function RecentMaterials() {
  const materials = useQuery({ queryKey: materialKeys.list(0, MATERIALS_PAGE_SIZE), queryFn: ({ signal }) => listMaterials(0, MATERIALS_PAGE_SIZE, signal) })
  return <section className="workspace-list recent-materials"><h2>Recently Added Materials</h2>
    <ReadState query={materials} label="Materials">{page => page.items.length ? page.items.slice(0, 4).map(item =>
      <Link key={item.id} to={'/materials/' + item.id}>{item.title} <small>{displayMaterialStatus(item.status)}</small></Link>)
      : <Link to="/materials">Add your first material</Link>}</ReadState>
  </section>
}

function Reviews({ topicId, upcoming }: { topicId?: string, upcoming: Workspace['upcoming'] }) {
  const reviews = useQuery({ queryKey: reviewKeys.due, queryFn: ({ signal }) => listDueReviews(signal) })
  return <section className="upcoming"><h2><StudioIcon name="Review" />Upcoming Reviews</h2>
    <ReadState query={reviews} label="Reviews">{items => {
      const due = items.filter(item => !topicId || item.topicId === topicId)
      return due.length ? due.slice(0, 4).map(item => <p key={item.id}><strong>{item.subtopicName ?? item.topicName}</strong> {reviewReason(item.reason)}
        <small>{item.startUnavailableReason === 'REVIEW_VISUAL_ASSESSMENT_UNSUPPORTED' ? 'Visual review is unavailable.' : item.startUnavailableReason ? 'Review unavailable.' : 'Eligible from ' + new Date(item.eligibleAt).toLocaleString()}</small></p>)
        : <p>No reviews due in the current queue. Open Review to check for new opportunities.</p>
    }}</ReadState>
    {upcoming.map((item, index) => <p key={index}><strong>{item.topicName}</strong> {reviewReason(item.reason)} <small>Expected from {new Date(item.eligibleAt).toLocaleString()}</small></p>)}
    <Link to="/review">Open Review <StudioIcon name="next" /></Link>
  </section>
}

function Evidence({ topicId }: { topicId: string }) {
  const progress = useQuery({ queryKey: progressKey, queryFn: ({ signal }) => getProgress(signal) })
  return <section className="evidence"><h2><StudioIcon name="Progress" />Recent learning evidence</h2>
    <ReadState query={progress} label="Evidence">{items => {
      const rows = items.filter(item => item.topicId === topicId)
        .sort((a, b) => (b.lastObservedAt ? Date.parse(b.lastObservedAt) : 0) - (a.lastObservedAt ? Date.parse(a.lastObservedAt) : 0))
      return rows.length ? rows.slice(0, 5).map((row, index) => <details key={JSON.stringify([row.dimension,row.subtopicId,row.conceptKey,index])} data-evidence={row.state}>
        <summary>
        <strong>{dimensionLabels[row.dimension]}</strong>
        <span>{row.state.toLowerCase().replaceAll('_', ' ')}</span>
        </summary>
        <small>{row.subtopicName ?? row.topicName}{row.lastObservedAt && ' · ' + new Date(row.lastObservedAt).toLocaleDateString()} · {row.supportingEventCount} supporting {row.supportingEventCount === 1 ? 'event' : 'events'}</small></details>) : <p>Insufficient evidence so far.</p>
    }}</ReadState>
    <Link to="/progress">See Progress</Link>
  </section>
}

function TopicSources({ topicId, canStart }: { topicId: string, canStart: boolean }) {
  const [offset, setOffset] = useState(0)
  const sources = useQuery({ queryKey: ['materials', 'topic', topicId], queryFn: ({ signal }) => readSources(topicId, signal) })
  return <section className="topic-sources"><h2><StudioIcon name="Materials" />Study materials</h2>
    <ReadState query={sources} label="Topic materials">{items => <>
      {!items.length && <p>Open a material and link the document or a section to this topic.</p>}
      {items.slice(offset, offset + 20).map(item => <Link className="source-row" aria-label={labelFor(item) + ' · ' + displayMaterialStatus(item.status) + (!item.available ? ' · unavailable for study' : '')} key={keyFor(item)} to={'/materials/' + item.materialId + '?topic=' + topicId}>
        {labelFor(item)} <small>{displayMaterialStatus(item.status)}{!item.available && ' · unavailable for study'}</small>
      </Link>)}
      {(items.length > 20 || offset > 0) && <div>
        <Button variant="secondary" disabled={!offset} onClick={() => setOffset(offset - 20)}>Previous sources</Button>
        <span role="status"> Page {offset / 20 + 1} </span>
        <Button variant="secondary" disabled={offset + 20 >= items.length} onClick={() => setOffset(offset + 20)}>Next sources</Button>
      </div>}
      {canStart && <Launch topicId={topicId} sources={items.slice(offset, offset + 20).filter(item => item.available)} />}
    </>}</ReadState>
    <Link to={'/materials?topic=' + topicId}>Browse materials</Link>
  </section>
}

const keyFor = (item: Sources[number]) => item.materialId + '/' + (item.documentNodeId ?? '')
const labelFor = (item: Sources[number]) => item.title + (item.section ? ' · ' + item.section : '')

function Launch({ topicId, sources }: { topicId: string, sources: Sources }) {
  const navigate = useNavigate()
  const start = useMutation({
    mutationFn: ({ source, objective, minutes }: { source: Sources[number], objective: string, minutes: number }) =>
      launch(topicId, source, objective, minutes),
    retry: false,
  })
  if (!sources.length) return <p>Choose a ready source with usable text to start a grounded mission.</p>
  return <form className="workspace-focus" onSubmit={event => {
    event.preventDefault()
    const data = new FormData(event.currentTarget)
    const source = sources.find(item => keyFor(item) === data.get('source'))
    if (!source || start.isPending) return
    start.mutate({ source, objective: String(data.get('objective')).trim(), minutes: Number(data.get('minutes')) },
      { onSuccess: result => navigate('/missions/' + result.missionId) })
  }}>
    <h3>Plan your mission</h3>
    <Select name="source" label="Study source" required>{sources.map(item => <option key={keyFor(item)} value={keyFor(item)}>{labelFor(item)}</option>)}</Select>
    <Input label="Learning objective" name="objective" required maxLength={2000} pattern=".*\S.*" />
    <Input label="Available minutes" name="minutes" required type="number" min={1} max={1440} defaultValue={30} />
    <Button type="submit" disabled={start.isPending}>{start.isPending ? 'Checking mission…' : 'Start Study Mission'}</Button>
    {start.isError && <p role="alert">{studentMessage(start.error, "Could not confirm the mission. Check the source and try again. Existing missions will reopen.")}</p>}
  </form>
}
