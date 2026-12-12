import { useQuery } from '@tanstack/react-query'
import { useState } from 'react'
import { Link } from 'react-router'
import { Select } from '../../../components/ui'
import { ReadState } from '../../../components/ui/ReadState'
import { listSubjects, listTopics } from '../../learning-organization/api/learningOrganizationApi'
import { OrganizationPagination } from '../../learning-organization/components/OrganizationPagination'
import { organizationKeys } from '../../learning-organization/queries/learningOrganizationQueries'

export function ChooseTopic({ onSelect }: { onSelect: (topic: string) => void }) {
  const [subject, setSubject] = useState('')
  const [page, setPage] = useState(1)
  const subjects = useQuery({
    queryKey: organizationKeys.subjects(page - 1, 12),
    queryFn: ({ signal }) => listSubjects(page - 1, 12, signal),
  })
  return <ReadState query={subjects} label="Subjects">{result => result.items.length ? <>
    <Select label="Subject" value={subject} onChange={event => setSubject(event.target.value)}>
      <option value="">Choose a subject</option>
      {result.items.map(item => <option key={item.id} value={item.id}>{item.name}</option>)}
    </Select>
    <OrganizationPagination page={page} totalPages={result.totalPages} onPage={value => { setSubject(''); setPage(value) }} />
    {subject && <Topics key={subject} subject={subject} onSelect={onSelect} />}
  </> : <Link to="/subjects">Create a subject and topic</Link>}</ReadState>
}

function Topics({ subject, onSelect }: { subject: string, onSelect: (topic: string) => void }) {
  const [page, setPage] = useState(1)
  const topics = useQuery({
    queryKey: organizationKeys.topics(subject, page - 1, 12),
    queryFn: ({ signal }) => listTopics(subject, page - 1, 12, signal),
  })
  return <ReadState query={topics} label="Topics">{result => result.items.length ? <>
    <Select label="Topic" defaultValue="" onChange={event => onSelect(event.target.value)}>
      <option value="">Choose a topic</option>
      {result.items.map(item => <option key={item.id} value={item.id}>{item.name}</option>)}
    </Select>
    <OrganizationPagination page={page} totalPages={result.totalPages} onPage={setPage} />
  </> : <Link to={'/subjects/' + subject}>Create a topic</Link>}</ReadState>
}
