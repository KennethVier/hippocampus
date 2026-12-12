import { studentMessage } from "../../api/studentMessage"
import type { ReactNode } from 'react'
import type { UseQueryResult } from '@tanstack/react-query'
import { Button } from './Button'
import { Skeleton } from './Skeleton'

export function ReadState<T>({ query, label, children }: {
  query: UseQueryResult<T>, label: string, children: (value: T) => ReactNode
}) {
  if (query.isError) return <div role="status">{studentMessage(query.error, label + " unavailable.")} <Button variant="secondary" onClick={() => void query.refetch()}>Try again</Button></div>
  if (query.isPending) return <Skeleton label={'Loading ' + label} />
  return children(query.data)
}
