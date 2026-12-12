import { MutationCache, QueryCache, QueryClient } from '@tanstack/react-query'
import { ApiError } from '../../api/apiClient'
import { currentSessionQueryKey, isAuthenticationRequired } from '../../features/auth/currentSessionQuery'

export function createAppQueryClient() {
  function checkSession(error: unknown) {
    if (isAuthenticationRequired(error) && client.getQueryData(currentSessionQueryKey)) {
      void client.invalidateQueries({ queryKey: currentSessionQueryKey })
    }
  }
  const client: QueryClient = new QueryClient({
    queryCache: new QueryCache({ onError(error, query) {
      if (query.queryKey[0] !== 'auth') checkSession(error)
    } }),
    mutationCache: new MutationCache({ onError(error, _variables, _context, mutation) {
      if (mutation.options.mutationKey?.[0] !== 'auth') checkSession(error)
    } }),
    defaultOptions: {
      queries: {
        networkMode: 'always',
        retry: (count, error) => count < 1 && error instanceof ApiError &&
          (error.kind === 'network' || [502, 503, 504].includes(error.status ?? 0)),
        retryDelay: 350,
        refetchOnWindowFocus: false,
      },
      // Offline writes must fail visibly instead of joining a reconnect queue.
      mutations: { retry: false, networkMode: 'always' },
    },
  })
  return client
}

export const queryClient = createAppQueryClient()
