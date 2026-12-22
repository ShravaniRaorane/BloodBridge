import { fireEvent, render, screen, waitFor } from '@testing-library/react'
import { MemoryRouter, Route, Routes } from 'react-router-dom'
import { beforeEach, describe, expect, it, vi } from 'vitest'
import { DonatePage } from './UserPages'

const mocks = vi.hoisted(() => ({
  api: { get: vi.fn(), post: vi.fn() },
  toast: vi.fn(),
}))

vi.mock('../api/client', () => ({
  api: mocks.api,
  getErrorMessage: (error) => error?.response?.data?.message || 'Request failed',
}))
vi.mock('../auth/AuthContext', () => ({ useAuth: () => ({ profile: null }) }))
vi.mock('../components/ToastProvider', () => ({ useToast: () => mocks.toast }))

function renderDonatePage() {
  return render(
    <MemoryRouter initialEntries={['/donate']}>
      <Routes>
        <Route path="/donate" element={<DonatePage />} />
        <Route path="/donor" element={<p>Donor profile page</p>} />
      </Routes>
    </MemoryRouter>,
  )
}

function pageData(items, overrides = {}) {
  return {
    items,
    page: 0,
    size: 10,
    totalItems: items.length,
    totalPages: 1,
    options: { bloodGroups: ['O+', 'A+'], cities: ['Springfield', 'New York'] },
    ...overrides,
  }
}

describe('DonatePage', () => {
  beforeEach(() => {
    vi.clearAllMocks()
  })

  it('keeps request contact information private and confirms an offer', async () => {
    const request = {
      requestId: 'request-1',
      bloodGroup: 'O+',
      hospitalName: 'City Hospital',
      city: 'Springfield',
      locality: 'North',
      unitsRequired: 2,
      urgency: 'critical',
      requiredDate: '2030-01-05',
      status: 'pending',
      alreadyOffered: false,
    }
    mocks.api.get
      .mockResolvedValueOnce({ data: pageData([request]) })
      .mockResolvedValueOnce({ data: pageData([{ ...request, alreadyOffered: true }]) })
    mocks.api.post.mockResolvedValue({ data: {} })

    renderDonatePage()

    expect(await screen.findByText('City Hospital')).toBeInTheDocument()
    expect(screen.queryByText(/patient|contact|555-/i)).not.toBeInTheDocument()
    fireEvent.click(screen.getByRole('button', { name: 'I can donate' }))
    fireEvent.click(screen.getByRole('button', { name: 'Send offer' }))

    await waitFor(() => expect(mocks.api.post).toHaveBeenCalledWith('/api/donate/requests/request-1/offer'))
    expect(mocks.toast).toHaveBeenCalledWith('Your offer to donate has been sent.')
    expect(await screen.findByRole('button', { name: 'Offer sent' })).toBeDisabled()
  })

  it('directs people without a donor profile to registration', async () => {
    mocks.api.get.mockRejectedValue({
      response: { status: 409, data: { message: 'Register as a donor first' } },
    })

    renderDonatePage()

    fireEvent.click(await screen.findByRole('link', { name: 'Become a donor' }))
    expect(await screen.findByText('Donor profile page')).toBeInTheDocument()
  })

  it('lets donors view public request details without exposing requester contact information', async () => {
    const request = {
      requestId: 'request-details',
      bloodGroup: 'O+',
      hospitalName: 'City Hospital',
      hospitalAddress: '10 Main Street',
      city: 'Springfield',
      locality: 'North',
      unitsRequired: 2,
      urgency: 'urgent',
      requiredDate: '2030-01-05',
      status: 'pending',
      alreadyOffered: false,
      additionalDetails: 'Please use the west entrance.',
    }
    mocks.api.get.mockResolvedValue({ data: pageData([request]) })

    renderDonatePage()

    expect(await screen.findByText('City Hospital')).toBeInTheDocument()
    fireEvent.click(screen.getAllByText('View request details')[0])

    expect(screen.getAllByText('10 Main Street').length).toBeGreaterThan(0)
    expect(screen.getByText('Please use the west entrance.')).toBeInTheDocument()
    expect(screen.queryByText(/555-|Requester/)).not.toBeInTheDocument()
  })

  it('updates the request URL and query automatically when filters change', async () => {
    const request = {
      requestId: 'request-2',
      bloodGroup: 'A+',
      hospitalName: 'North Clinic',
      city: 'Springfield',
      locality: 'North',
      unitsRequired: 1,
      urgency: 'critical',
      requiredDate: '2030-01-05',
      status: 'pending',
      alreadyOffered: false,
    }
    mocks.api.get
      .mockResolvedValueOnce({ data: pageData([request], { totalItems: 11, totalPages: 2 }) })
      .mockResolvedValue({ data: pageData([request], { totalItems: 11, totalPages: 2 }) })

    renderDonatePage()

    expect(await screen.findByText('11 matching requests')).toBeInTheDocument()
    fireEvent.click(screen.getAllByRole('button', { name: 'Critical' })[0])
    await waitFor(() => expect(mocks.api.get).toHaveBeenLastCalledWith(
      '/api/donate/requests',
      { params: { urgency: 'critical' } },
    ))
    expect(screen.getByRole('button', { name: 'Remove Urgency: critical filter' })).toBeInTheDocument()
    fireEvent.click(screen.getAllByRole('button', { name: 'Next' })[0])
    await waitFor(() => expect(mocks.api.get).toHaveBeenLastCalledWith(
      '/api/donate/requests',
      { params: { urgency: 'critical', page: '1' } },
    ))
  })
})
