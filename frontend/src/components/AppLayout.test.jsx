import { cleanup, fireEvent, render, screen } from '@testing-library/react'
import { MemoryRouter, Route, Routes } from 'react-router-dom'
import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest'
import AppLayout from './AppLayout'

const mocks = vi.hoisted(() => ({
  auth: { value: { profile: { fullName: 'New User', role: 'seeker' }, signOut: vi.fn() } },
  apiGet: vi.fn(),
}))
const authState = mocks.auth
vi.mock('../auth/AuthContext', () => ({ useAuth: () => authState.value }))
vi.mock('../api/client', () => ({ api: { get: mocks.apiGet } }))

describe('AppLayout', () => {
  afterEach(cleanup)

  beforeEach(() => {
    authState.value = { profile: { fullName: 'New User', role: 'seeker' }, signOut: vi.fn() }
    mocks.apiGet.mockReset().mockResolvedValue({ data: 0 })
  })

  it('navigates to the profile when the identity chip is clicked', () => {
    render(
      <MemoryRouter initialEntries={['/notifications']}>
        <Routes>
          <Route element={<AppLayout />}>
            <Route path="/notifications" element={<p>Notifications page</p>} />
            <Route path="/profile" element={<p>Profile settings page</p>} />
          </Route>
        </Routes>
      </MemoryRouter>,
    )

    fireEvent.click(screen.getByRole('link', { name: 'Open my profile' }))

    expect(screen.getByText('Profile settings page')).toBeInTheDocument()
    expect(screen.getByText('Requester / donor')).toBeInTheDocument()
  })

  it('closes the mobile navigation with Escape and returns focus to its toggle', () => {
    render(
      <MemoryRouter initialEntries={['/notifications']}>
        <Routes>
          <Route element={<AppLayout />}>
            <Route path="/notifications" element={<p>Notifications page</p>} />
          </Route>
        </Routes>
      </MemoryRouter>,
    )

    const toggle = screen.getByRole('button', { name: 'Toggle navigation' })
    fireEvent.click(toggle)
    expect(toggle).toHaveAttribute('aria-expanded', 'true')

    fireEvent.keyDown(window, { key: 'Escape' })

    expect(toggle).toHaveAttribute('aria-expanded', 'false')
    expect(document.activeElement).toBe(toggle)
  })

  it('provides logout in the navigation menu', () => {
    render(
      <MemoryRouter initialEntries={['/notifications']}>
        <Routes>
          <Route element={<AppLayout />}>
            <Route path="/notifications" element={<p>Notifications page</p>} />
          </Route>
        </Routes>
      </MemoryRouter>,
    )

    fireEvent.click(screen.getByRole('button', { name: 'Log out' }))

    expect(authState.value.signOut).toHaveBeenCalledOnce()
  })

  it('shows and retries a failed notification count request', async () => {
    mocks.apiGet.mockRejectedValueOnce({ code: 'ERR_NETWORK' }).mockResolvedValueOnce({ data: 2 })
    render(
      <MemoryRouter initialEntries={['/notifications']}>
        <Routes>
          <Route element={<AppLayout />}>
            <Route path="/notifications" element={<p>Notifications page</p>} />
          </Route>
        </Routes>
      </MemoryRouter>,
    )

    expect(await screen.findByText('Notification count unavailable')).toBeInTheDocument()
    fireEvent.click(screen.getByRole('button', { name: 'Retry notification count' }))

    expect(await screen.findByRole('link', { name: 'Notifications, 2 unread' })).toBeInTheDocument()
    expect(mocks.apiGet).toHaveBeenCalledTimes(2)
  })
})
