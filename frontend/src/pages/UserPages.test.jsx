import { cleanup, fireEvent, render, screen, waitFor } from '@testing-library/react'
import { MemoryRouter, Route, Routes } from 'react-router-dom'
import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest'
import { ConnectionsPage, DonationsPage, MatchesPage, RequestDetailsPage, RequestsPage } from './UserPages'

const mocks = vi.hoisted(() => ({
  api: { get: vi.fn(), post: vi.fn(), patch: vi.fn(), delete: vi.fn() },
  toast: vi.fn(),
}))

vi.mock('../api/client', () => ({
  api: mocks.api,
  getErrorMessage: (error) => error?.response?.data?.message || 'Request failed',
}))
vi.mock('../auth/AuthContext', () => ({ useAuth: () => ({ profile: null }) }))
vi.mock('../components/ToastProvider', () => ({ useToast: () => mocks.toast }))

const request = {
  id: 'request-1',
  patientName: 'Patient A',
  bloodGroup: 'O+',
  unitsRequired: 2,
  hospitalName: 'City Hospital',
  hospitalAddress: '10 Main Street',
  city: 'Springfield',
  locality: 'North',
  contactPerson: 'Requester',
  contactNumber: '5550100',
  urgency: 'urgent',
  status: 'matching',
  requiredDate: '2030-01-05',
  additionalDetails: 'Please use the west entrance.',
}

function renderRoutes(initialPath, routes) {
  return render(<MemoryRouter initialEntries={[initialPath]}><Routes>{routes}</Routes></MemoryRouter>)
}

describe('request and connection flows', () => {
  afterEach(cleanup)
  beforeEach(() => {
    vi.clearAllMocks()
  })

  it('opens complete request details from the requester list', async () => {
    mocks.api.get.mockImplementation((path) => Promise.resolve({
      data: path === '/api/requests/me' ? [request]
        : path.endsWith('/connections/me') ? [] : request,
    }))

    renderRoutes('/requests', <>
      <Route path="/requests" element={<RequestsPage />} />
      <Route path="/requests/:requestId" element={<RequestDetailsPage />} />
    </>)

    fireEvent.click(await screen.findByRole('link', { name: 'View details' }))

    expect(await screen.findByText('10 Main Street')).toBeInTheDocument()
    expect(screen.getByText('City Hospital')).toBeInTheDocument()
    expect(screen.getAllByText('Please use the west entrance.').length).toBeGreaterThan(0)
    expect(screen.getByText('2')).toBeInTheDocument()
    expect(screen.getByText('Matching')).toBeInTheDocument()
  })

  it('lets the requester permanently delete an expired request', async () => {
    const expiredRequest = { ...request, status: 'expired' }
    mocks.api.get.mockImplementation((path) => Promise.resolve({
      data: path === '/api/requests/me' ? [expiredRequest] : [],
    }))
    mocks.api.delete.mockResolvedValue({ data: null })

    renderRoutes('/requests', <Route path="/requests" element={<RequestsPage />} />)

    fireEvent.click(await screen.findByRole('button', { name: 'Delete expired request Patient A' }))
    expect(screen.getByRole('heading', { name: 'Delete this expired request permanently?' })).toBeInTheDocument()
    fireEvent.click(screen.getByRole('button', { name: 'Delete expired request' }))

    await waitFor(() => expect(mocks.api.delete).toHaveBeenCalledWith('/api/requests/request-1/expired'))
    expect(mocks.toast).toHaveBeenCalledWith('Expired request deleted.')
  })

  it('lets a requester accept a donor offer and then displays opted-in donor details', async () => {
    const pending = {
      id: 'connection-1',
      requestId: request.id,
      donorId: 'donor-1',
      status: 'requested',
      requestStatus: 'matching',
      requestRequiredDate: request.requiredDate,
      createdAt: '2030-01-01T10:00:00Z',
      initiatedBy: 'donor',
      directionLabel: 'Donor offered',
      canRespond: true,
      canDecline: true,
      contact: null,
      donorProfile: null,
      requestDetails: { bloodGroup: request.bloodGroup, hospitalName: request.hospitalName },
    }
    const accepted = {
      ...pending,
      status: 'accepted',
      requestStatus: 'matched',
      canRespond: false,
      canDecline: false,
      donorProfile: { fullName: 'Donor A', age: 31, lastDonationDate: '2028-04-10' },
    }
    mocks.api.get.mockImplementation((path) => Promise.resolve({
      data: path.endsWith('/connections') ? [pending] : request,
    }))
    mocks.api.patch.mockResolvedValue({ data: accepted })

    renderRoutes(`/requests/${request.id}/matches`, <Route path="/requests/:requestId/matches" element={<MatchesPage />} />)

    fireEvent.click(await screen.findByRole('button', { name: 'Accept' }))
    await waitFor(() => expect(mocks.api.patch).toHaveBeenCalledWith(
      '/api/connections/connection-1',
      { action: 'accepted' },
    ))
    expect(await screen.findByText('Donor A')).toBeInTheDocument()
    expect(screen.getByText('31')).toBeInTheDocument()
    expect(screen.getByText('10 Apr 2028')).toBeInTheDocument()
  })

  it('lets a donor accept a requester connection and shows request context', async () => {
    const pending = {
      id: 'connection-2',
      requestId: request.id,
      donorId: 'donor-1',
      status: 'requested',
      requestStatus: 'matching',
      requestRequiredDate: request.requiredDate,
      createdAt: '2030-01-01T10:00:00Z',
      initiatedBy: 'requester',
      directionLabel: 'Requested you',
      canRespond: true,
      canDecline: true,
      contact: null,
      donorProfile: null,
      requestDetails: {
        bloodGroup: request.bloodGroup,
        hospitalName: request.hospitalName,
        hospitalAddress: request.hospitalAddress,
        city: request.city,
        locality: request.locality,
        unitsRequired: request.unitsRequired,
        urgency: request.urgency,
        requiredDate: request.requiredDate,
        status: request.status,
        additionalDetails: request.additionalDetails,
      },
    }
    const accepted = { ...pending, status: 'accepted', canRespond: false, canDecline: false }
    let currentConnection = pending
    mocks.api.get.mockImplementation(() => Promise.resolve({ data: [currentConnection] }))
    mocks.api.patch.mockImplementation(async () => {
      currentConnection = accepted
      return { data: accepted }
    })

    renderRoutes('/connections', <Route path="/connections" element={<ConnectionsPage />} />)

    expect(await screen.findByText('City Hospital · O+')).toBeInTheDocument()
    expect(screen.getAllByText('10 Main Street').length).toBeGreaterThan(0)
    expect(screen.getAllByText('Please use the west entrance.').length).toBeGreaterThan(0)
    fireEvent.click(screen.getByRole('button', { name: 'Accept' }))

    await waitFor(() => expect(mocks.api.patch).toHaveBeenCalledWith(
      '/api/connections/connection-2',
      { action: 'accepted' },
    ))
    expect(await screen.findByText('Accepted')).toBeInTheDocument()
  })

  it('lets a requester confirm an accepted donation with an optional thank-you note', async () => {
    const accepted = {
      id: 'connection-complete',
      requestId: request.id,
      donorId: 'donor-1',
      status: 'accepted',
      requestStatus: 'matched',
      createdAt: '2030-01-01T10:00:00Z',
      initiatedBy: 'requester',
      directionLabel: 'Requested you',
      canRespond: false,
      canDecline: false,
      contact: null,
      donorProfile: { fullName: 'Donor Example', age: 31, lastDonationDate: null },
      requestDetails: { bloodGroup: request.bloodGroup, hospitalName: request.hospitalName },
    }
    const completed = { ...accepted, status: 'completed', completedAt: '2030-01-04T10:00:00Z' }
    mocks.api.get.mockImplementation((path) => Promise.resolve({
      data: path.endsWith('/connections') ? [accepted] : request,
    }))
    mocks.api.patch.mockResolvedValue({ data: completed })

    renderRoutes(`/requests/${request.id}/matches`, <Route path="/requests/:requestId/matches" element={<MatchesPage />} />)

    fireEvent.click((await screen.findAllByRole('button', { name: 'Confirm donation completed' }))[0])
    expect(screen.getByRole('heading', { name: 'Confirm that Donor donated' })).toBeInTheDocument()
    fireEvent.change(screen.getByLabelText('Thank-you note (max 300 chars)'), {
      target: { value: 'Thank you for helping us.' },
    })
    fireEvent.click(screen.getByRole('button', { name: 'Confirm' }))

    await waitFor(() => expect(mocks.api.patch).toHaveBeenCalledWith(
      '/api/connections/connection-complete/complete',
      { thankYouNote: 'Thank you for helping us.' },
    ))
    expect((await screen.findAllByText('Completed')).length).toBeGreaterThan(0)
    expect(mocks.toast).toHaveBeenCalledWith('Donation completion confirmed.')
  })

  it('shows accepted connections and completion action on My requests', async () => {
    const matchedRequest = { ...request, status: 'matched' }
    const accepted = {
      id: 'connection-on-request',
      requestId: request.id,
      donorId: 'donor-1',
      status: 'accepted',
      requestStatus: 'matched',
      createdAt: '2030-01-01T10:00:00Z',
      initiatedBy: 'requester',
      directionLabel: 'Requested you',
      canRespond: false,
      canDecline: false,
      donorProfile: { fullName: 'Donor Example', age: 31, lastDonationDate: null },
    }
    const completed = { ...accepted, status: 'completed', completedAt: '2030-01-04T10:00:00Z' }
    mocks.api.get.mockImplementation((path) => Promise.resolve({
      data: path.endsWith('/requests/me') ? [matchedRequest] : [accepted],
    }))
    mocks.api.patch.mockResolvedValue({ data: completed })

    renderRoutes('/requests', <Route path="/requests" element={<RequestsPage />} />)

    fireEvent.click((await screen.findAllByRole('button', { name: 'Confirm donation completed' }))[0])
    fireEvent.click(screen.getByRole('button', { name: 'Confirm' }))

    await waitFor(() => expect(mocks.api.patch).toHaveBeenCalledWith(
      '/api/connections/connection-on-request/complete',
      { thankYouNote: null },
    ))
    expect((await screen.findAllByText('Completed')).length).toBeGreaterThan(0)
  })

  it('shows donor donation history without exposing requester or patient details', async () => {
    mocks.api.get.mockResolvedValue({ data: {
      totalDonations: 1,
      lastDonationDate: '2030-01-04',
      nextEligibleDate: '2030-04-04',
      canDonateNow: false,
      milestones: [
        { donations: 1, achieved: true },
        { donations: 3, achieved: false },
        { donations: 5, achieved: false },
        { donations: 10, achieved: false },
      ],
      items: [{
        connectionId: 'connection-complete',
        completedAt: '2030-01-04T10:00:00Z',
        bloodGroup: 'O+',
        hospitalName: 'City Hospital',
        city: 'Springfield',
        units: 1,
        thankYouNote: 'Thank you for helping us.',
        patientName: 'Private patient name',
        requesterName: 'Private requester name',
        contactNumber: '5550100',
      }],
      page: 0,
      size: 8,
      totalPages: 1,
    } })

    renderRoutes('/donations', <Route path="/donations" element={<DonationsPage />} />)

    expect(await screen.findByText('Total donations')).toBeInTheDocument()
    expect(screen.getByText('Thank you for helping us.')).toBeInTheDocument()
    expect(screen.getByText(/City Hospital/)).toBeInTheDocument()
    expect(screen.queryByText(/Private patient name|Private requester name|5550100/)).not.toBeInTheDocument()
  })

  it('paginates donation history using the API page and size parameters', async () => {
    const item = (connectionId, hospitalName) => ({
      connectionId,
      completedAt: '2030-01-04T10:00:00Z',
      bloodGroup: 'O+',
      hospitalName,
      city: 'Springfield',
      units: 1,
      thankYouNote: null,
    })
    mocks.api.get.mockImplementation((_path, { params }) => Promise.resolve({ data: {
      totalDonations: 9,
      lastDonationDate: '2030-01-04',
      nextEligibleDate: '2030-04-04',
      canDonateNow: false,
      milestones: [],
      items: [item(`connection-${params.page}`, `Hospital ${params.page + 1}`)],
      page: params.page,
      size: params.size,
      totalPages: 2,
    } }))

    renderRoutes('/donations', <Route path="/donations" element={<DonationsPage />} />)

    expect(await screen.findByText(/Hospital 1/)).toBeInTheDocument()
    fireEvent.click(screen.getByRole('button', { name: 'Next page' }))

    expect(await screen.findByText(/Hospital 2/)).toBeInTheDocument()
    expect(screen.getByText('Page 2 of 2')).toBeInTheDocument()
    expect(mocks.api.get).toHaveBeenLastCalledWith('/api/donations/me', {
      params: { page: 1, size: 8 },
    })
  })

  it('offers donor-profile setup in the empty history state when no profile exists', async () => {
    mocks.api.get.mockRejectedValue({ response: { status: 404 } })

    renderRoutes('/donations', <Route path="/donations" element={<DonationsPage />} />)

    expect(await screen.findByText('No confirmed donations yet')).toBeInTheDocument()
    expect(screen.getByRole('link', { name: 'Set up your donor profile' })).toHaveAttribute('href', '/donor')
  })

  it('shows a retryable error instead of empty history when the API is unavailable', async () => {
    mocks.api.get.mockRejectedValueOnce({ code: 'ERR_NETWORK' }).mockResolvedValueOnce({ data: {
      totalDonations: 0,
      lastDonationDate: null,
      nextEligibleDate: null,
      canDonateNow: true,
      milestones: [],
      items: [],
      page: 0,
      size: 8,
      totalPages: 0,
    } })

    renderRoutes('/donations', <Route path="/donations" element={<DonationsPage />} />)

    expect(await screen.findByText('Request failed')).toBeInTheDocument()
    fireEvent.click(screen.getByRole('button', { name: 'Retry' }))
    expect(await screen.findByText('No confirmed donations yet')).toBeInTheDocument()
  })
})
