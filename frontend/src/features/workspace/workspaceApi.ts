import { z } from 'zod'
import { apiClient } from '../../api/apiClient'

const workspace = z.object({
  upcoming: z.array(z.object({ topicName: z.string(), reason: z.string(), eligibleAt: z.iso.datetime({ offset: true }) })),
  topics: z.array(z.object({
    id: z.uuid(), name: z.string(), description: z.string().nullable(), subjectId: z.uuid(), subjectName: z.string(),
    studiedAt: z.iso.datetime({ offset: true }).nullable(),
  })),
  missions: z.array(z.object({
    id: z.uuid(), topicId: z.uuid(), name: z.string(), status: z.enum(['ACTIVE', 'PAUSED']), review: z.boolean(),
  })),
})
const sources = z.array(z.object({
  materialId: z.uuid(), versionId: z.uuid().nullable(), title: z.string(), status: z.string(), documentNodeId: z.uuid().nullable(),
  section: z.string().nullable(), available: z.boolean(),
}))
export type Workspace = z.infer<typeof workspace>
export type Sources = z.infer<typeof sources>

export async function readWorkspace(signal: AbortSignal, topicId?: string) {
  return workspace.parse(await apiClient.requestJson('/api/study-workspace' + (topicId ? '?topicId=' + topicId : ''), { signal }))
}

export async function readSources(topicId: string, signal: AbortSignal) {
  return z.object({ items: sources }).parse(await apiClient.requestJson('/api/topics/' + topicId + '/materials', { signal })).items
}

export async function launch(topicId: string, source: Sources[number], objective: string, minutes: number) {
  return z.object({ missionId: z.uuid() }).parse(await apiClient.requestJson('/api/topics/' + topicId + '/study-mission', {
    method: 'POST', body: { objective, minutes, materialId: source.materialId, versionId: source.versionId, documentNodeId: source.documentNodeId },
  }))
}
