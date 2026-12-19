import { useCallback, useEffect, useRef, useState } from 'react'
import { Navigate, Outlet, useNavigate } from 'react-router-dom'
import { api, getErrorMessage } from '../api/client'
import { useAuth } from '../auth/AuthContext'
import { Button, InlineAlert, LoadingState } from './UI'
import { useToast } from './ToastProvider'

export default function AdminRoute() {
  const { session, loading: authLoading } = useAuth()
  const [allowed, setAllowed] = useState(false)
  const [checking, setChecking] = useState(true)
  const [error, setError] = useState('')
  const [retry, setRetry] = useState(0)
  const navigate = useNavigate()
  const toast = useToast()
  const redirected = useRef(false)

  const denyAccess = useCallback(() => {
    if (redirected.current) return
    redirected.current = true
    toast('You do not have access', 'error')
    navigate('/dashboard', { replace: true })
  }, [navigate, toast])

  useEffect(() => {
    if (authLoading) return undefined
    if (!session) {
      setChecking(false)
      return undefined
    }
    let active = true
    setChecking(true)
    setError('')
    api.get('/api/auth/me').then(({ data }) => {
      if (!active) return
      if (data.role !== 'admin') {
        denyAccess()
        return
      }
      setAllowed(true)
    }).catch((failure) => {
      if (!active) return
      if (failure.response?.status === 403) denyAccess()
      else setError(getErrorMessage(failure))
    }).finally(() => {
      if (active) setChecking(false)
    })
    return () => { active = false }
  }, [authLoading, denyAccess, retry, session])

  useEffect(() => {
    const handleForbidden = () => denyAccess()
    window.addEventListener('bloodbridge:admin-forbidden', handleForbidden)
    return () => window.removeEventListener('bloodbridge:admin-forbidden', handleForbidden)
  }, [denyAccess])

  if (authLoading || checking) return <LoadingState label="Verifying administrator access…" />
  if (!session) return <Navigate to="/login" replace />
  if (error) return <main className="admin-access-error"><InlineAlert kind="error">{error}</InlineAlert><Button onClick={() => setRetry((value) => value + 1)}>Try again</Button></main>
  if (!allowed) return null
  return <Outlet />
}
