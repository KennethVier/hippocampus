import { z } from 'zod'

import { ApiError, apiClient } from '../../api/apiClient'

export const progressKey = ['progress'] as const

export const dimensionLabels = {
  RETRIEVAL: 'Retrieval',
  UNDERSTANDING: 'Understanding',
  CONNECTION: 'Connection',
  APPLICATION: 'Application',
  REVIEW_RETENTION: 'Review Retention',
} as const

const evidenceSchema = z.object({
  topicId: z.uuid(),
  topicName: z.string(),
  subtopicId: z.uuid().nullable(),
  subtopicName: z.string().nullable(),
  conceptKey: z.string().nullable(),
  dimension: z.enum(['RETRIEVAL', 'UNDERSTANDING', 'CONNECTION', 'APPLICATION', 'REVIEW_RETENTION']),
  state: z.enum(['STRONG', 'DEVELOPING', 'WEAK', 'INSUFFICIENT_EVIDENCE']),
  lastObservedAt: z.iso.datetime({ offset: true }).nullable(),
  supportingEventCount: z.number().int().nonnegative(),
})

export type ProgressObservation = z.infer<typeof evidenceSchema>

export async function getProgress(signal?: AbortSignal): Promise<ProgressObservation[]> {
  const response = await apiClient.requestJson('/api/progress', { signal })
  const parsed = z.array(evidenceSchema).safeParse(response)
  if (!parsed.success) {
    throw new ApiError({ kind: 'invalid-response', status: 200, code: 'INVALID_RESPONSE', message: 'The progress response was invalid.' })
  }
  return parsed.data
}
