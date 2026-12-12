import { expect, it } from 'vitest'
import { ApiError } from './apiClient'
import { studentMessage } from './studentMessage'

it('only publishes a valid correlation identifier for unmapped failures', () => {
  const reference = '9a7b3302-b431-45e1-90e3-298c9d80918f'
  function message(correlationId: string) {
    return studentMessage(new ApiError({ kind: 'http', status: 500, code: 'UNKNOWN',
      message: 'private server detail', correlationId }), 'Retry later')
  }
  expect(message(reference)).toContain(reference)
  expect(message(reference)).not.toContain('private')
  expect(message('private')).not.toContain('private')
})

it.each([
  ['STUDY_MISSION_INTENT_CONFLICT', 'Reload the topic'],
  ['ACCESS_DENIED', 'Check your session'],
  ['ACTIVITY_RESPONSE_INVALID_RESPONSE', 'required fields'],
  ['ACTIVITY_MATERIALIZATION_INVALID_AI_CONTENT', 'assistance is unavailable'],
  ['STUDY_MISSION_SOURCE_NOT_FOUND', 'selected section'],
  ['AUTHENTICATION_REQUIRED', 'Sign in again'],
])('maps %s without reflecting the backend message', (code, label) => {
  const error = new ApiError({ kind: 'http', status: 422, code, message: 'private' })
  expect(studentMessage(error, 'Retry')).toContain(label)
  expect(studentMessage(error, 'Retry')).not.toContain('private')
})
