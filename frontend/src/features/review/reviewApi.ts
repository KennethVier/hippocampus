import { queryOptions } from '@tanstack/react-query'
import { z } from 'zod'

import { ApiError, apiClient } from '../../api/apiClient'

const dueReviewsSchema = z.array(z.object({
  id: z.uuid(),
  topicId: z.uuid(),
  topicName: z.string(),
  subtopicId: z.uuid().nullable(),
  subtopicName: z.string().nullable(),
  conceptKey: z.string().nullable(),
  reason: z.string(),
  priority: z.enum(['HIGH', 'MEDIUM', 'LOW']),
  eligibleAt: z.iso.datetime({ offset: true }),
  startUnavailableReason: z.string().nullable(),
}))

const recoverySchema = z.array(z.object({
  reviewId: z.uuid(),
  missionId: z.uuid(),
  topicName: z.string(),
  subtopicName: z.string().nullable(),
  conceptKey: z.string().nullable(),
}))

const startSchema = z.object({ missionId: z.uuid() })

export const reviewKeys = {
  all: ['reviews'] as const,
  due: ['reviews', 'due'] as const,
  recovery: ['reviews', 'recovery'] as const,
}

export const dueReviewsQuery = queryOptions({
  queryKey: reviewKeys.due,
  queryFn: ({ signal }) => listDueReviews(signal),
  retry: false,
  staleTime: 0,
})

export async function refreshReviews(signal: AbortSignal) {
  return parse(dueReviewsSchema, await apiClient.requestJson('/api/reviews/refresh', { method: 'POST', signal }))
}

export async function listRecoverableReviews(signal?: AbortSignal) {
  return parse(recoverySchema, await apiClient.requestJson('/api/reviews/recovery', { signal }))
}

export async function startReview(id: string, signal: AbortSignal) {
  return parse(startSchema, await apiClient.requestJson('/api/reviews/' + encodeURIComponent(id) + '/start', { method: 'POST', signal }))
}

function parse<T>(schema: z.ZodType<T>, value: unknown): T {
  const result = schema.safeParse(value)
  if (!result.success) {
    throw new ApiError({ kind: 'invalid-response', status: 200, code: 'INVALID_RESPONSE', message: 'The review response was invalid.' })
  }
  return result.data
}
export function reviewReason(code: string) {
  switch (code) {
    case 'RECENT_INCORRECT': return 'A recent response was incorrect.'
    case 'WEAK_EVIDENCE': return 'Your learning evidence for this area is weak.'
    case 'DEVELOPING_EVIDENCE': return 'Your learning evidence for this area is still developing.'
    case 'SPACED_RETENTION': return 'It is time to check what you remember.'
    default: return 'The review reason is unavailable.'
  }
}

export async function listDueReviews(signal: AbortSignal) {
  return parse(dueReviewsSchema, await apiClient.requestJson('/api/reviews', { signal }))
}
