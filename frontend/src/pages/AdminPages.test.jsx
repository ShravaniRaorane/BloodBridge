import { cleanup, fireEvent, render, screen, waitFor, within } from '@testing-library/react'
import { MemoryRouter } from 'react-router-dom'
import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest'
import { AdminDashboardPage } from './AdminPages'

const mocks = vi.hoisted(() => ({
  api: { get: vi.fn(), patch: vi.fn(), delete: vi.fn() },
  toast: vi.fn(),
}))

vi.mock('../api/client', () => ({
  api: mocks.api,
  getErrorMessage: (error) => error?.response?.data?.message || 'Request failed',
}))
vi.mock('../components/ToastProvider', () => ({ useToast: () => mocks.toast }))

describe('AdminDashboardPage', () => {
  afterEach(cleanup)
  beforeEach(() => vi.clearAllMocks())

  it('shows completed donation totals and can mark accepted connections complete', async () => {
    const request = {
      id: 'request-admin',
      hospitalName: 'City Hospital',
      city: 'Springfield',
      locality: null,
      bloodGroup: 'O+',
      unitsRequired: 1,
      urgency: 'urgent',
      requiredDate: '2030-01-05',
      status: 'matched',
      flagged: false,
    }
    const connection = { id: 'connection-admin', status: 'accepted' }
    mocks.api.get.mockImplementation((path) => {
      if (path === '/api/admin/dashboard') {
        return Promise.resolve({ data: {
          totalUsers: 5, totalDonors: 2, availableDonors: 1, activeRequests: 1,
          criticalRequests: 0, fulfilledRequests: 0, completedDonations: 4,
        } })
      }
      if (path === '/api/admin/requests') {
        return Promise.resolve({ data: { content: [request], totalPages: 1 } })
      }
      if (path === '/api/admin/donors') {
        return Promise.resolve({ data: { content: [], totalPages: 0 } })
      }
      if (path === '/api/requests/request-admin/connections') {
        return Promise.resolve({ data: [connection] })
      }
      return Promise.reject(new Error(`Unexpected API request: ${path}`))
    })
    mocks.api.patch.mockResolvedValue({ data: { ...connection, status: 'completed' } })

    render(<MemoryRouter><AdminDashboardPage /></MemoryRouter>)

    expect(await screen.findByText('Completed donations')).toBeInTheDocument()
    fireEvent.click(await screen.findByRole('button', { name: 'Mark completed' }))
    fireEvent.click(within(screen.getByRole('alertdialog')).getByRole('button', { name: 'Mark completed' }))

    await waitFor(() => expect(mocks.api.patch).toHaveBeenCalledWith(
      '/api/connections/connection-admin/complete',
      {},
    ))
  })

  it('lets an admin delete an expired request and sends an idempotency key', async () => {
    const request = {
      id: 'expired-admin',
      hospitalName: 'City Hospital',
      city: 'Springfield',
      locality: null,
      bloodGroup: 'O+',
      unitsRequired: 1,
      urgency: 'normal',
      requiredDate: '2026-01-05',
      status: 'expired',
      flagged: false,
    }
    mocks.api.get.mockImplementation((path) => {
      if (path === '/api/admin/dashboard') {
        return Promise.resolve({ data: {
          totalUsers: 5, totalDonors: 2, availableDonors: 1, activeRequests: 0,
          criticalRequests: 0, fulfilledRequests: 0, completedDonations: 4,
        } })
      }
      if (path === '/api/admin/requests') return Promise.resolve({ data: { content: [request], totalPages: 1 } })
      if (path === '/api/admin/donors') return Promise.resolve({ data: { content: [], totalPages: 0 } })
      if (path === '/api/requests/expired-admin/connections') return Promise.resolve({ data: [] })
      return Promise.reject(new Error(`Unexpected API request: ${path}`))
    })
    mocks.api.delete.mockResolvedValue({ data: null })

    render(<MemoryRouter><AdminDashboardPage /></MemoryRouter>)

    fireEvent.click(await screen.findByRole('button', { name: 'Delete expired request' }))
    fireEvent.click(within(screen.getByRole('alertdialog')).getByRole('button', { name: 'Delete expired request' }))

    await waitFor(() => expect(mocks.api.delete).toHaveBeenCalledWith(
      '/api/admin/requests/expired-admin/expired',
      { headers: { 'Idempotency-Key': expect.any(String) } },
    ))
  })
})
