import { cancelPrivateRequests } from '../../api/apiClient'
import type { QueryClient } from '@tanstack/react-query'

type PrivateClientCleanup = () => void
const privateClientCleanups = new Set<PrivateClientCleanup>()

export function registerPrivateClientCleanup(cleanup: PrivateClientCleanup): () => void {
  privateClientCleanups.add(cleanup)
  let registered = true
  return () => {
    if (!registered) return
    registered = false
    privateClientCleanups.delete(cleanup)
  }
}

export function clearPrivateResources() {
  cancelPrivateRequests()
  for (const cleanup of [...privateClientCleanups]) {
    try { cleanup() } catch { /* Private cleanup is best-effort and intentionally not logged. */ }
  }
}

export async function clearPrivateClientState(queryClient: QueryClient): Promise<void> {
  try {
    clearPrivateResources()
    await queryClient.cancelQueries()
  } catch {
    // Session teardown must continue even if a cancellation implementation fails.
  } finally {
    queryClient.clear()
  }
}
