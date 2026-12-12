import { studentMessage } from '../../../api/studentMessage'
import { ChooseTopic } from './ChooseTopic'
import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query'
import { useMemo, useState } from 'react'
import { Link, useSearchParams } from 'react-router'
import { z } from 'zod'
import { apiClient } from '../../../api/apiClient'
import { resolveApiUrl } from '../../../api/apiConfig'
import { Button } from '../../../components/ui'
import { ReadState } from '../../../components/ui/ReadState'
import { readWorkspace } from '../../workspace/workspaceApi'
import type { MaterialStructureNode as Node } from '../api/materialContracts'

const versionSchema = z.object({
  id: z.uuid(), number: z.number().int().positive(), mediaType: z.enum(['application/pdf', 'image/jpeg', 'image/png', 'text/plain']).nullable(), text: z.boolean(), figures: z.boolean(), selectable: z.array(z.uuid()),
})
const pageSize = 30

function label(node: Node) {
  return (node.title ?? node.nodeType) + (node.startPage !== null && node.endPage !== null
    ? ' (' + node.startPage + '-' + node.endPage + ')' : '')
}

export function SourceBrowser({ root, material, version }: { root?: Node | null, material: string, version?: string | null }) {
  const [params, setParams] = useSearchParams()
  const [choosing, choose] = useState(false)
  const topic = z.uuid().safeParse(params.get('topic')).data
  const [selected, select] = useState<Node | null>(null)
  const path = '/api/materials/' + material + '/versions/' + version
  const capabilities = useQuery({
    queryKey: ['materials', 'capabilities', material, version], enabled: !!version,
    queryFn: async ({ signal }) => versionSchema.parse(await apiClient.requestJson(path, { signal })),
  })
  const pdf = capabilities.isSuccess && capabilities.data.mediaType === 'application/pdf' ? resolveApiUrl(path + '/original') : undefined
  return <>
    {version && <ReadState query={capabilities} label="Source capabilities">{info => <section className="source-browser">
      <h2>Active version {info.number}</h2>
      <p>{info.text ? 'Grounded text available.' : 'No usable text for study.'} {info.figures ? 'Approved figures available for specific targets.' : 'No approved identification figures.'}</p>
      {info.text && root && <p>{info.selectable.length ? 'Select a section with usable text, or link the whole document.' : 'Only whole-document study is available.'}</p>}
      {info.mediaType && <a target="_blank" rel="noreferrer" href={resolveApiUrl(path + '/original')}>Open original source in a new tab</a>}
      {info.text && topic && <Association key={topic} path={path} topic={topic} selected={selected} clear={() => select(null)} />}
      {info.text && <div><Button variant="secondary" aria-expanded={choosing} onClick={() => choose(!choosing)}>
        {topic ? 'Change topic' : 'Choose a topic'}</Button>
        {choosing && <ChooseTopic onSelect={value => { setParams({ topic: value }); choose(false) }} />}
      </div>}
    </section>}</ReadState>}
    {root && <Structure root={root} pdf={pdf} selectable={capabilities.data?.selectable} onSelect={topic && capabilities.data?.text ? select : undefined} />}
  </>
}

function Association({ path, topic, selected, clear }: { path: string, topic: string, selected: Node | null, clear: () => void }) {
  const client = useQueryClient()
  const workspace = useQuery({ queryKey: ['learning-organization', 'workspace', topic], queryFn: ({ signal }) => readWorkspace(signal, topic) })
  const association = useMutation({
    retry: false,
    mutationFn: (node: string | null) => apiClient.requestJson(path + '/topics/' + topic + (node ? '?node=' + node : ''), { method: 'POST' }),
    onSuccess: () => client.invalidateQueries({ queryKey: ['materials', 'topic', topic] }),
  })
  return <ReadState query={workspace} label="Topic">{data => <div>
    <p role="status">Study in <Link to={'/topics/' + topic}>{data.topics[0]?.name}</Link> · {selected ? label(selected) : 'Whole document'}</p>
    {selected && <Button variant="tertiary" onClick={clear}>Use whole document</Button>}
    <Button disabled={association.isPending} onClick={() => association.mutate(selected?.id ?? null)}>Link to topic</Button>
    {association.variables === (selected?.id ?? null) && association.isError && <p role="alert">{studentMessage(association.error, 'Could not link this scope. Check your connection or choose a section containing usable text.')}</p>}
    {association.variables === (selected?.id ?? null) && association.isSuccess && <p role="status">Linked. <Link to={'/topics/' + topic}>Return to topic</Link></p>}
  </div>}</ReadState>
}

export function Structure({ root, pdf, onSelect, selectable }: { root: Node, pdf?: string, selectable?: string[], onSelect?: (node: Node) => void }) {
  const allowed = useMemo(() => new Set(selectable), [selectable])
  const [expanded, setExpanded] = useState<Map<string, boolean>>(new Map())
  const [offset, setOffset] = useState(0)
  // Walk visible branches only. A wide chapter never mounts all its children.
  const rows = useMemo(() => {
    const visible: { node: Node, depth: number, open: boolean }[] = []
    let skipped = 0
    function visit(node: Node, depth: number) {
      const open = expanded.get(node.id) ?? (depth === 0 || (depth === 1 && root.children.length < 5 && node.children.length < 6))
      if (skipped < offset) skipped++
      else visible.push({ node, depth, open })
      if (open) for (const child of node.children) {
        if (visible.length > pageSize) break
        visit(child, depth + 1)
      }
    }
    visit(root, 0)
    return visible
  }, [root, expanded, offset])
  return <section className="source-browser">
    <h2>Structure</h2>
    <ul>{rows.slice(0, pageSize).map(({ node, depth, open }) => <li key={node.id} style={{ paddingInlineStart: Math.min(4, depth) * 0.75 + 'rem' }}>
      {node.children.length ? <button type="button" aria-expanded={open} onClick={() =>
        setExpanded(previous => new Map(previous).set(node.id, !open))}>{label(node)}</button> : <span>{label(node)}</span>}
      {pdf && node.startPage !== null && node.startPage > 0 && <a href={pdf + '#page=' + node.startPage} target="_blank" rel="noreferrer">Page {node.startPage}</a>}
      {onSelect && depth > 0 && allowed.has(node.id) && <Button variant="secondary" aria-label={'Select ' + label(node)} onClick={() => onSelect(node)}>Select</Button>}
    </li>)}</ul>
    {(offset > 0 || rows.length > pageSize) && <div>
      <Button disabled={!offset} onClick={() => setOffset(offset - pageSize)}>Previous sections</Button>
      <span role="status"> Page {offset / pageSize + 1} </span>
      <Button disabled={rows.length <= pageSize} onClick={() => setOffset(offset + pageSize)}>Next sections</Button>
    </div>}
  </section>
}
