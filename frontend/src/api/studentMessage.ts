import { ApiError } from './apiClient'

export function studentMessage(error: unknown, fallback: string): string {
  if (!(error instanceof ApiError)) return fallback
  switch (error.code) {
    case 'AUTHENTICATION_REQUIRED': return 'Your session has expired. Sign in again.'
    case 'ACCESS_DENIED': return 'Access was denied. Check your session before trying again.'
    case 'STUDY_MISSION_INTENT_CONFLICT': return 'A different mission is open. Reload the topic to resume it.'
    case 'VALIDATION_FAILED':
    case 'START_STUDY_MISSION_INVALID_COMMAND':
    case 'ACTIVITY_RESPONSE_INVALID_RESPONSE': return 'Check the required fields and try again.'
    case 'ACTIVITY_MATERIALIZATION_FIGURE_UNAVAILABLE': return 'The original figure is unavailable. Identification requires access to that figure.'
    case 'STUDY_MISSION_SOURCE_NOT_FOUND':
    case 'ACTIVITY_MATERIALIZATION_INVALID_SOURCE_REFERENCES':
    case 'AI_GROUNDING_FAILURE': return 'This source cannot support the activity. Check the material and selected section.'
    case 'ACTIVITY_RESPONSE_EXTERNAL_EVALUATION_FAILED':
    case 'ACTIVITY_RESPONSE_INVALID_EVALUATION':
    case 'ACTIVITY_MATERIALIZATION_INVALID_AI_CONTENT':
    case 'AI_SCHEMA_FAILURE': return 'Learning assistance is unavailable. Try again later.'
    case 'NETWORK_ERROR': return navigator.onLine ? 'The server could not be reached. Check your connection and try again.' : 'You are offline. Reconnect before trying again.'
    default: {
      const reference = error.correlationId && /^[0-9a-f]{8}-(?:[0-9a-f]{4}-){3}[0-9a-f]{12}$/i.test(error.correlationId)
        ? ' Reference ' + error.correlationId : ''
      return ((error.status ?? 0) >= 500 ? 'Hippocampus is temporarily unavailable. Try again shortly.' : fallback) + reference
    }
  }
}
