import { cleanup, render, screen, waitFor } from '@testing-library/react'
import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest'
import { MemoryRouter, Route, Routes, useLocation } from 'react-router-dom'
import AdminRoute from './AdminRoute'

const mocks = vi.hoisted(() => ({
  get: vi.fn(),
  auth: { session: { access_token: 'token' }, loading: false },
  toast: vi.fn(),
}))
vi.mock('../api/client', () => ({ api: { get: mocks.get }, getErrorMessage: () => 'Could not verify access' }))
vi.mock('../auth/AuthContext', () => ({ useAuth: () => mocks.auth }))
vi.mock('./ToastProvider', () => ({ useToast: () => mocks.toast }))

function CurrentLocation() {
  const location = useLocation()
  return <p>Current route: {location.pathname}</p>
}

describe('AdminRoute', () => {
  beforeEach(() => {
    mocks.get.mockReset()
    mocks.toast.mockReset()
    mocks.auth = { session: { access_token: 'token' }, loading: false }
  })

  afterEach(cleanup)

  function renderRoutes() {
    return render(
      <MemoryRouter initialEntries={['/admin/overview']}>
        <Routes>
          <Route path="/admin" element={<AdminRoute />}>
            <Route path="overview" element={<p>Admin content</p>} />
          </Route>
          <Route path="/dashboard" element={<CurrentLocation />} />
        </Routes>
      </MemoryRouter>,
    )
  }

  it('redirects a non-admin after checking the server profile role', async () => {
    mocks.get.mockResolvedValue({ data: { role: 'seeker' } })
    renderRoutes()

    expect(await screen.findByText('Current route: /dashboard')).toBeInTheDocument()
    expect(mocks.get).toHaveBeenCalledWith('/api/auth/me')
    expect(mocks.toast).toHaveBeenCalledWith('You do not have access', 'error')
  })

  it('renders admin routes only after the server confirms the role', async () => {
    mocks.get.mockResolvedValue({ data: { role: 'admin' } })
    renderRoutes()

    expect(await screen.findByText('Admin content')).toBeInTheDocument()
  })

  it('redirects when an admin API call emits a forbidden event', async () => {
    mocks.get.mockResolvedValue({ data: { role: 'admin' } })
    renderRoutes()
    await screen.findByText('Admin content')

    window.dispatchEvent(new Event('bloodbridge:admin-forbidden'))

    await waitFor(() => expect(screen.getByText('Current route: /dashboard')).toBeInTheDocument())
    expect(mocks.toast).toHaveBeenCalledWith('You do not have access', 'error')
  })
})
