import { cleanup, fireEvent, render, screen } from '@testing-library/react'
import { MemoryRouter, Route, Routes } from 'react-router-dom'
import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest'
import AppLayout from './AppLayout'

const authState = vi.hoisted(() => ({ value: { profile: { fullName: 'New User', role: 'seeker' }, signOut: vi.fn() } }))
vi.mock('../auth/AuthContext', () => ({ useAuth: () => authState.value }))
vi.mock('../api/client', () => ({ api: { get: vi.fn().mockResolvedValue({ data: 0 }) } }))

describe('AppLayout', () => {
  afterEach(cleanup)

  beforeEach(() => {
    authState.value = { profile: { fullName: 'New User', role: 'seeker' }, signOut: vi.fn() }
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
})
