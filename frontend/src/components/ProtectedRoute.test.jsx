import { render, screen } from '@testing-library/react'
import { MemoryRouter, Route, Routes, useLocation } from 'react-router-dom'
import { beforeEach, describe, expect, it, vi } from 'vitest'
import ProtectedRoute from './ProtectedRoute'

const authState = vi.hoisted(() => ({ value: { session: null, profile: null, loading: false, profileError: '', refreshProfile: vi.fn() } }))
vi.mock('../auth/AuthContext', () => ({ useAuth: () => authState.value }))

function LocationText() {
  const location = useLocation()
  return <p>Redirected to {location.pathname}</p>
}

describe('ProtectedRoute', () => {
  beforeEach(() => {
    authState.value = { session: null, profile: null, loading: false, profileError: '', refreshProfile: vi.fn() }
  })

  it('redirects signed-out visitors to login and retains the requested route', () => {
    render(
      <MemoryRouter initialEntries={['/requests']}>
        <Routes>
          <Route path="/requests" element={<ProtectedRoute><p>Private requests</p></ProtectedRoute>} />
          <Route path="/login" element={<LocationText />} />
        </Routes>
      </MemoryRouter>,
    )
    expect(screen.getByText('Redirected to /login')).toBeInTheDocument()
  })

  it('redirects a verified non-admin away from an administrator route', () => {
    authState.value = { session: { access_token: 'present' }, profile: { role: 'seeker' }, loading: false, profileError: '', refreshProfile: vi.fn() }
    render(
      <MemoryRouter initialEntries={['/admin']}>
        <Routes>
          <Route path="/admin" element={<ProtectedRoute requiredRole="admin"><p>Admin area</p></ProtectedRoute>} />
          <Route path="/dashboard" element={<LocationText />} />
        </Routes>
      </MemoryRouter>,
    )
    expect(screen.getByText('Redirected to /dashboard')).toBeInTheDocument()
  })
})
