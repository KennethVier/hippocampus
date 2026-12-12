import { useIsFetching, useQueryClient } from '@tanstack/react-query'
import { useEffect, useState } from 'react'
import { ApiError } from '../api/apiClient'
import { currentSessionQueryKey } from '../features/auth/currentSessionQuery'

export function ConnectionStatus() {
  const client = useQueryClient()
  const checking = useIsFetching({ queryKey: currentSessionQueryKey }) > 0
  const [delayed, setDelayed] = useState(false)
  const [notice, setNotice] = useState(navigator.onLine ? '' : 'You are offline. Reconnect to continue.')
  useEffect(() => {
    const timer = setTimeout(() => setDelayed(checking), checking ? 2500 : 0)
    return () => clearTimeout(timer)
  }, [checking])
  useEffect(() => {
    let timer: ReturnType<typeof setTimeout>
    let lost = !navigator.onLine
    function offline() {
      clearTimeout(timer)
      lost = true
      setNotice('You are offline. Reconnect to continue.')
    }
    function online() {
      lost = true
      setNotice('Network restored. Checking your connection…')
      void client.invalidateQueries({ queryKey: currentSessionQueryKey })
    }
    const unsubscribe = client.getQueryCache().subscribe(event => {
      if (event.type !== 'updated') return
      if (event.action.type === 'error') {
        const error = event.action.error
        if (error instanceof ApiError && (error.kind === 'network' || (error.status ?? 0) >= 502)) {
          offline()
          if (navigator.onLine) setNotice('Hippocampus is unreachable. Try again shortly.')
        }
      } else if (lost && event.action.type === 'success' && !event.action.manual && navigator.onLine) {
        lost = false
        setNotice('Connected to Hippocampus. Check your latest changes.')
        timer = setTimeout(() => setNotice(''), 5000)
      }
    })
    window.addEventListener('offline', offline)
    window.addEventListener('online', online)
    return () => {
      clearTimeout(timer)
      unsubscribe()
      window.removeEventListener('offline', offline)
      window.removeEventListener('online', online)
    }
  }, [client])
  return <div className="connection" role="status">{checking && delayed && navigator.onLine ? 'Connecting to Hippocampus…' : notice}</div>
}
