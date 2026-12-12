import { Suspense } from 'react'
import { Skeleton } from '../../components/ui'
import { WorkspacePage } from "../../features/workspace/WorkspacePage"
import { Navigate, type RouteObject } from 'react-router'

import { AuthPlaceholderLayout } from '../layout/AuthPlaceholderLayout'
import { LoginPage } from '../../features/auth/LoginPage'
import { RequireSession } from '../../features/auth/RequireSession'
import { SubjectDetailPage } from '../../features/learning-organization/pages/SubjectDetailPage'
import { SubjectsPage } from '../../features/learning-organization/pages/SubjectsPage'
import { MaterialsPage } from '../../features/materials/pages/MaterialsPage'
import { ProgressPage } from '../../features/progress/ProgressPage'
import { ReviewPage } from '../../features/review/ReviewPage'
import { MaterialDetailPage, StudyMissionPage } from './LazyRoutePages'
import { NotFoundPage } from './NotFoundPage'
import { RouteErrorBoundary } from './RouteErrorBoundary'
import { RoutePlaceholder } from './RoutePlaceholder'

export const appRoutes = [
  { path: '/login', element: <LoginPage /> },
  {
    path: '/',
    element: <RequireSession />,
    children: [
      {
        element: <AuthPlaceholderLayout />,
        children: [
          {
            errorElement: <RouteErrorBoundary />,
            children: [
              { index: true, element: <Navigate replace to="/home" /> },
              { path: 'home', element: <WorkspacePage /> },
              { path: 'subjects', element: <SubjectsPage /> },
              { path: 'subjects/:subjectId', element: <SubjectDetailPage /> },
              { path: 'topics/:topicId', element: <WorkspacePage /> },
              { path: 'missions/:missionId', element: <Suspense fallback={<Skeleton label="Loading workspace" />}><StudyMissionPage /></Suspense> },
              { path: 'materials', element: <MaterialsPage /> },
              { path: 'materials/:materialId', element: <Suspense fallback={<Skeleton label="Loading workspace" />}><MaterialDetailPage /></Suspense> },
              { path: 'review', element: <ReviewPage /> },
              { path: 'progress', element: <ProgressPage /> },
              { path: 'settings', element: <RoutePlaceholder title="Settings" /> },
              { path: '*', element: <NotFoundPage /> },
            ],
          },
        ],
      },
    ],
  },
] satisfies RouteObject[]
