import { createContext, useCallback, useContext, useEffect, useMemo, useRef, useState } from 'react'
import { useNavigate } from 'react-router-dom'
import { api, setAccessToken } from '../api/client'
import { supabase } from '../api/supabase'

const AuthContext = createContext(null)

export function AuthProvider({ children }) {
  const navigate = useNavigate()
  const [session, setSession] = useState(null)
  const [profile, setProfile] = useState(null)
  const [loading, setLoading] = useState(true)
  const [profileError, setProfileError] = useState('')
  const sessionRef = useRef(null)
  sessionRef.current = session

  const refreshProfile = useCallback(async (currentSession = sessionRef.current) => {
    if (!currentSession?.access_token) {
      setProfile(null)
      setLoading(false)
      return null
    }
    setLoading(true)
    setProfileError('')
    setAccessToken(currentSession.access_token)
    try {
      const { data } = await api.get('/api/auth/me')
      setProfile(data)
      return data
    } catch (error) {
      setProfile(null)
      setProfileError(error.response?.status === 404
        ? 'Your account profile is not available yet. Complete account verification or contact support.'
        : 'We could not load your account profile. Check your connection and try again.')
      throw error
    } finally {
      setLoading(false)
    }
  }, [])

  useEffect(() => {
    if (!supabase) {
      setLoading(false)
      return undefined
    }

    const applySession = (nextSession) => {
      setSession(nextSession)
      setAccessToken(nextSession?.access_token)
      if (nextSession) refreshProfile(nextSession).catch(() => {})
      else {
        setProfile(null)
        setProfileError('')
        setLoading(false)
      }
    }
    const { data: listener } = supabase.auth.onAuthStateChange((_event, nextSession) => applySession(nextSession))
    supabase.auth.getSession().then(({ data, error }) => {
      if (error) {
        setLoading(false)
        return
      }
      applySession(data.session)
    })

    const onUnauthorized = async () => {
      await supabase.auth.signOut()
      setAccessToken(null)
      setSession(null)
      setProfile(null)
      setLoading(false)
      navigate('/login', { replace: true, state: { message: 'Your session expired. Please sign in again.' } })
    }
    window.addEventListener('bloodbridge:unauthorized', onUnauthorized)
    return () => {
      listener.subscription.unsubscribe()
      window.removeEventListener('bloodbridge:unauthorized', onUnauthorized)
    }
  }, [navigate, refreshProfile])

  const signOut = useCallback(async () => {
    if (supabase) await supabase.auth.signOut()
    setAccessToken(null)
    setSession(null)
    setProfile(null)
    navigate('/', { replace: true })
  }, [navigate])

  const value = useMemo(() => ({
    session,
    profile,
    loading,
    profileError,
    refreshProfile,
    signOut,
    configured: Boolean(supabase),
  }), [session, profile, loading, profileError, refreshProfile, signOut])

  return <AuthContext.Provider value={value}>{children}</AuthContext.Provider>
}

export function useAuth() {
  const context = useContext(AuthContext)
  if (!context) throw new Error('useAuth must be used within AuthProvider')
  return context
}
