import { Navigate, useLocation } from 'react-router-dom'
import { useAuth } from '../auth/AuthContext'
import { Button, InlineAlert, LoadingState } from './UI'

export default function ProtectedRoute({ children, requiredRole }) {
  const { session, profile, loading, profileError, refreshProfile } = useAuth()
  const location = useLocation()

  if (loading) return <LoadingState label="Checking your account…" />
  if (!session) return <Navigate to="/login" replace state={{ from: location }} />
  if (profileError || !profile) {
    return (
      <main className="auth-shell">
        <section className="auth-card" aria-labelledby="profile-error-title">
          <h1 id="profile-error-title">Account unavailable</h1>
          <InlineAlert kind="error">{profileError || 'Your account profile could not be verified.'}</InlineAlert>
          <Button onClick={() => refreshProfile().catch(() => {})}>Try again</Button>
        </section>
      </main>
    )
  }
  const role = profile.role?.toLowerCase()
  if (requiredRole && role !== requiredRole) return <Navigate to={role === 'admin' ? '/admin' : '/dashboard'} replace />
  return children
}
