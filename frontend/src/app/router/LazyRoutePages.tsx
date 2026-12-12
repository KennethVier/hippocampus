import { lazy } from 'react'

export const StudyMissionPage = lazy(() => import('../../features/study-mission/pages/StudyMissionPage').then(module => ({ default: module.StudyMissionPage })))

export const MaterialDetailPage = lazy(() => import('../../features/materials/pages/MaterialDetailPage').then(module => ({ default: module.MaterialDetailPage })))
