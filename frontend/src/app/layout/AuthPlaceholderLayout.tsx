import { StudioIcon } from '../../components/ui/StudioArt'
import { useEffect } from "react"
import { useLocation } from "react-router"
import { Link, NavLink, Outlet } from 'react-router'
import { useMutation, useQueryClient } from '@tanstack/react-query'
import { useNavigate } from 'react-router'

import { Button } from '../../components/ui'
import { logout } from '../../features/auth/authApi'
import { clearPrivateClientState } from '../../features/auth/clearPrivateClientState'

import './AuthPlaceholderLayout.css'

const primaryNavigation = [
  { label: 'Home', to: '/home' },
  { label: 'Subjects', to: '/subjects' },
  { label: 'Materials', to: '/materials' },
  { label: 'Review', to: '/review' },
  { label: 'Progress', to: '/progress' },
] as const

export function AuthPlaceholderLayout() {
  const navigate = useNavigate()
  const { pathname } = useLocation()
  useEffect(() => { document.getElementById("main-content")?.focus() }, [pathname])
  const queryClient = useQueryClient()
  const logoutMutation = useMutation({
    mutationKey: ["auth", "logout"],
    mutationFn: logout,
    onSuccess: async () => {
      await clearPrivateClientState(queryClient)
      navigate('/login', { replace: true })
    },
  })

  return (
    <div className="app-shell">
      <a className="skip-link" href="#main-content">
        Skip to main content
      </a>

      <header className="app-header">
        <Link className="product-link" to="/home">
          <svg aria-hidden="true" viewBox="0 0 36 36" width="36" height="36" fill="currentColor">
            <path d="M4 7q0-4 4-4h6v11l4 5 4-5V3h6q4 0 4 4v22q0 4-4 4h-6v-9l-4-5-4 5v9H8q-4 0-4-4Z" />
          </svg>
          <span>Hippocampus</span>
        </Link>
        <div className="header-actions">
          <Link to="/settings">Settings</Link>
          <Button disabled={logoutMutation.isPending} onClick={() => logoutMutation.mutate()} variant="tertiary">
            {logoutMutation.isPending ? 'Signing out…' : 'Sign out'}
          </Button>
        </div>
      </header>

      <div className="app-body">
        <nav aria-label="Primary navigation" className="primary-navigation">
          <ul>
            {primaryNavigation.map(({ label, to }) => (
              <li key={to}>
                <NavLink
                  className={({ isActive }) =>
                    isActive ? 'navigation-link navigation-link-active' : 'navigation-link'
                  }
                  to={to}
                >
                  <StudioIcon name={label} />{label}
                </NavLink>
              </li>
            ))}
          </ul>
        </nav>

        <main className="main-content" id="main-content" tabIndex={-1}>
          <Outlet />
        </main>
      </div>
      {logoutMutation.isError ? <p className="logout-error" role="alert">Sign out could not be completed. Try again.</p> : null}
    </div>
  )
}
