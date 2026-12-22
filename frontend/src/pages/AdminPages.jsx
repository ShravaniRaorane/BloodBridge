import { useEffect, useRef, useState } from 'react'
import { Activity, Flag, HeartHandshake, Search, ShieldCheck, Users } from 'lucide-react'
import { Link } from 'react-router-dom'
import { api, getErrorMessage } from '../api/client'
import { Button, ConfirmDialog, EmptyState, FormField, InlineAlert, LoadingState, PageTitle, Pagination, StatusBadge } from '../components/UI'
import { useToast } from '../components/ToastProvider'
import { formatDateOnly } from '../lib/date'
import { useQuery } from '../lib/useQuery'
import { requestStatusLabel } from '../lib/requestStatus'

const GROUPS = ['', 'O+', 'O-', 'A+', 'A-', 'B+', 'B-', 'AB+', 'AB-']
const EDITABLE_STATUSES = ['pending', 'matching', 'matched', 'fulfilled', 'cancelled']
const FILTER_STATUSES = [...EDITABLE_STATUSES, 'expired']
const URGENCIES = ['', 'critical', 'urgent', 'normal']
const PAGE_SIZE = 10
const SMALL_PAGE_SIZE = 5

export function AdminDashboardPage() {
  const { data: stats, loading: statsLoading, error: statsError, reload: reloadStats } =
    useQuery(async () => (await api.get('/api/admin/dashboard')).data, [])
  const [filters, setFilters] = useState({ bloodGroup: '', status: '' })
  const [requestSearch, setRequestSearch] = useState({ bloodGroup: '', status: '' })
  const requestParams = { ...requestSearch, page: 0, size: SMALL_PAGE_SIZE }
  const { data: requests, loading: requestsLoading, error: requestsError, reload: reloadRequests } =
    useQuery(async () => (await api.get('/api/admin/requests', { params: requestParams })).data, [JSON.stringify(requestParams)])
  const [donorSearch, setDonorSearch] = useState('')
  const [appliedDonorSearch, setAppliedDonorSearch] = useState('')
  const donorParams = { search: appliedDonorSearch || undefined, page: 0, size: SMALL_PAGE_SIZE }
  const { data: donors, loading: donorsLoading, error: donorsError, reload: reloadDonors } =
    useQuery(async () => (await api.get('/api/admin/donors', { params: donorParams })).data, [JSON.stringify(donorParams)])

  const applyRequestFilters = (event) => {
    event.preventDefault()
    setRequestSearch({ ...filters })
  }
  const applyDonorSearch = (event) => {
    event.preventDefault()
    setAppliedDonorSearch(donorSearch.trim())
  }
  const reloadAll = () => {
    reloadStats()
    reloadRequests()
    reloadDonors()
  }
  const handleUpdated = reloadAll

  return <div className="admin-dashboard">
    <PageTitle eyebrow="OVERVIEW" title="Admin Dashboard" description="Access limited to approved admin emails. Every action is logged." />
    {statsError && <InlineAlert kind="error">{getErrorMessage(statsError)} <Button variant="subtle" onClick={reloadStats}>Try again</Button></InlineAlert>}
    <div className="admin-stat-grid">
      {statsLoading && <AdminSkeleton count={7} />}
      {stats && <>
        <AdminStat icon={Users} label="Total users" value={stats.totalUsers} />
        <AdminStat icon={HeartHandshake} label="Registered donors" value={stats.totalDonors} />
        <AdminStat icon={ShieldCheck} label="Available donors" value={stats.availableDonors} />
        <AdminStat icon={Activity} label="Active requests" value={stats.activeRequests} />
        <AdminStat icon={Flag} label="Critical requests" value={stats.criticalRequests} critical />
        <AdminStat icon={HeartHandshake} label="Fulfilled" value={stats.fulfilledRequests} />
        <AdminStat icon={HeartHandshake} label="Completed donations" value={stats.completedDonations} />
      </>}
    </div>
    <div className="admin-overview-grid">
      <section className="admin-panel">
        <div className="admin-panel-heading"><div><h2>Blood requests, by urgency</h2><p>Critical and urgent community requests first.</p></div><Link to="/admin/requests" className="admin-text-link">View all</Link></div>
        <form className="admin-filter-row" onSubmit={applyRequestFilters}>
          <FormField id="overviewBloodGroup" label="Blood group"><select id="overviewBloodGroup" value={filters.bloodGroup} onChange={(event) => setFilters({ ...filters, bloodGroup: event.target.value })}>{GROUPS.map((group) => <option key={group} value={group}>{group || 'All blood groups'}</option>)}</select></FormField>
          <FormField id="overviewRequestStatus" label="Status"><select id="overviewRequestStatus" value={filters.status} onChange={(event) => setFilters({ ...filters, status: event.target.value })}>{['', ...FILTER_STATUSES].map((status) => <option key={status} value={status}>{status ? requestStatusLabel(status) : 'All statuses'}</option>)}</select></FormField>
          <Button type="submit" variant="subtle" aria-label="Filter requests"><Search size={16} /></Button>
        </form>
        {requestsLoading && <AdminSkeleton count={3} rows />}
        {requestsError && <InlineAlert kind="error">{getErrorMessage(requestsError)} <Button variant="subtle" onClick={reloadRequests}>Try again</Button></InlineAlert>}
        {requests && !requests.content.length && <EmptyState title="No blood requests">Requests matching these filters will appear here.</EmptyState>}
        {requests?.content.map((request) => <RequestRow key={request.id} request={request} onUpdated={handleUpdated} compact />)}
      </section>
      <DonorPanel
        data={donors}
        loading={donorsLoading}
        error={donorsError}
        search={donorSearch}
        onSearchChange={setDonorSearch}
        onSearchSubmit={applyDonorSearch}
        onRetry={reloadDonors}
        onUpdated={handleUpdated}
        compact
      />
    </div>
  </div>
}

export function AdminRequestsPage({ flaggedOnly = false }) {
  const [filters, setFilters] = useState({ bloodGroup: '', city: '', status: '', urgency: '' })
  const [applied, setApplied] = useState({})
  const [page, setPage] = useState(0)
  const params = { ...applied, ...(flaggedOnly ? { flagged: true } : {}), page, size: PAGE_SIZE }
  const { data, loading, error, reload } =
    useQuery(async () => (await api.get('/api/admin/requests', { params })).data, [JSON.stringify(params)])
  const applyFilters = (event) => {
    event.preventDefault()
    setPage(0)
    setApplied(Object.fromEntries(Object.entries(filters).filter(([, value]) => value)))
  }
  const title = flaggedOnly ? 'Flagged Items' : 'Blood Requests'

  return <>
    <PageTitle eyebrow="ADMINISTRATION" title={title} description={flaggedOnly ? 'Review requests flagged for administrator follow-up.' : 'Review, filter and update blood requests submitted by your community.'} />
    <form className="admin-filter-row admin-filter-full" onSubmit={applyFilters}>
      <FormField id="requestBloodGroup" label="Blood group"><select id="requestBloodGroup" value={filters.bloodGroup} onChange={(event) => setFilters({ ...filters, bloodGroup: event.target.value })}>{GROUPS.map((group) => <option key={group} value={group}>{group || 'All blood groups'}</option>)}</select></FormField>
      <FormField id="requestStatus" label="Status"><select id="requestStatus" value={filters.status} onChange={(event) => setFilters({ ...filters, status: event.target.value })}>{['', ...FILTER_STATUSES].map((status) => <option key={status} value={status}>{status ? requestStatusLabel(status) : 'All statuses'}</option>)}</select></FormField>
      <FormField id="requestCity" label="City" value={filters.city} onChange={(event) => setFilters({ ...filters, city: event.target.value })} maxLength={100} placeholder="Any city" />
      <FormField id="requestUrgency" label="Urgency"><select id="requestUrgency" value={filters.urgency} onChange={(event) => setFilters({ ...filters, urgency: event.target.value })}>{URGENCIES.map((urgency) => <option key={urgency} value={urgency}>{urgency || 'All urgency levels'}</option>)}</select></FormField>
      <Button type="submit"><Search size={16} /> Apply filters</Button>
    </form>
    <section className="admin-panel">
      {loading && <AdminSkeleton count={4} rows />}
      {error && <InlineAlert kind="error">{getErrorMessage(error)} <Button variant="subtle" onClick={reload}>Try again</Button></InlineAlert>}
      {data && !data.content.length && <EmptyState title={flaggedOnly ? 'No flagged items' : 'No requests found'}>Try changing or clearing the filters.</EmptyState>}
      {data?.content.map((request) => <RequestRow key={request.id} request={request} onUpdated={reload} />)}
    </section>
    {data && <Pagination page={page + 1} pageCount={data.totalPages} onChange={(nextPage) => setPage(nextPage - 1)} />}
  </>
}

export function AdminDonorsPage() {
  const [filters, setFilters] = useState({ search: '', bloodGroup: '', city: '', active: '', availability: '' })
  const [applied, setApplied] = useState({})
  const [page, setPage] = useState(0)
  const params = {
    ...applied,
    active: applied.active === undefined ? undefined : applied.active === 'true',
    availability: applied.availability === undefined ? undefined : applied.availability === 'true',
    page,
    size: PAGE_SIZE,
  }
  const { data, loading, error, reload } =
    useQuery(async () => (await api.get('/api/admin/donors', { params })).data, [JSON.stringify(params)])
  const applyFilters = (event) => {
    event.preventDefault()
    setPage(0)
    setApplied(Object.fromEntries(Object.entries(filters).filter(([, value]) => value.trim())))
  }
  return <>
    <PageTitle eyebrow="ADMINISTRATION" title="Donors" description="Search the donor directory and manage profiles." />
    <form className="admin-filter-row admin-filter-full" onSubmit={applyFilters}>
      <FormField id="donorSearch" label="Search" value={filters.search} onChange={(event) => setFilters({ ...filters, search: event.target.value })} maxLength={100} placeholder="Name, city, locality or blood group" />
      <FormField id="donorGroup" label="Blood group"><select id="donorGroup" value={filters.bloodGroup} onChange={(event) => setFilters({ ...filters, bloodGroup: event.target.value })}>{GROUPS.map((group) => <option key={group} value={group}>{group || 'All blood groups'}</option>)}</select></FormField>
      <FormField id="donorCity" label="City" value={filters.city} onChange={(event) => setFilters({ ...filters, city: event.target.value })} maxLength={100} placeholder="Any city" />
      <FormField id="donorActive" label="Profile status"><select id="donorActive" value={filters.active} onChange={(event) => setFilters({ ...filters, active: event.target.value })}><option value="">All profiles</option><option value="true">Active</option><option value="false">Inactive</option></select></FormField>
      <FormField id="donorAvailability" label="Availability"><select id="donorAvailability" value={filters.availability} onChange={(event) => setFilters({ ...filters, availability: event.target.value })}><option value="">Any availability</option><option value="true">Available</option><option value="false">Unavailable</option></select></FormField>
      <Button type="submit"><Search size={16} /> Search donors</Button>
    </form>
    <DonorPanel data={data} loading={loading} error={error} onRetry={reload} onUpdated={reload} />
    {data && <Pagination page={page + 1} pageCount={data.totalPages} onChange={(nextPage) => setPage(nextPage - 1)} />}
  </>
}

export function AdminAuditLogPage() {
  const [filters, setFilters] = useState({ action: '', targetType: '' })
  const [applied, setApplied] = useState({})
  const [page, setPage] = useState(0)
  const params = { ...applied, page, size: PAGE_SIZE }
  const { data, loading, error, reload } = useQuery(
    async () => (await api.get('/api/admin/audit-logs', { params })).data,
    [JSON.stringify(params)],
  )
  const applyFilters = (event) => {
    event.preventDefault()
    setPage(0)
    setApplied(Object.fromEntries(Object.entries(filters).filter(([, value]) => value.trim())))
  }
  return <>
    <PageTitle eyebrow="ADMINISTRATION" title="Audit Log" description="Review administrator actions and their recorded context." />
    <form className="admin-filter-row admin-filter-full" onSubmit={applyFilters}>
      <FormField id="auditAction" label="Action" value={filters.action} onChange={(event) => setFilters({ ...filters, action: event.target.value })} maxLength={80} placeholder="Search action" />
      <FormField id="auditTarget" label="Target type"><select id="auditTarget" value={filters.targetType} onChange={(event) => setFilters({ ...filters, targetType: event.target.value })}><option value="">All targets</option><option value="blood_request">Blood request</option><option value="donor">Donor</option></select></FormField>
      <Button type="submit"><Search size={16} /> Apply filters</Button>
    </form>
    <section className="admin-panel">
      {loading && <AdminSkeleton count={5} rows />}
      {error && <InlineAlert kind="error">{getErrorMessage(error)} <Button variant="subtle" onClick={reload}>Try again</Button></InlineAlert>}
      {data && !data.content.length && <EmptyState title="No actions recorded">Administrator actions matching these filters will appear here.</EmptyState>}
      {data?.content.map((entry) => <article className="admin-audit-row" key={entry.id}>
          <div><b>{entry.action.replaceAll('_', ' ')}</b><span>{entry.targetType} · {entry.targetId || 'No target'}</span>
            {entry.metadata && Object.keys(entry.metadata).length > 0 && <small className="audit-metadata">{Object.entries(entry.metadata).map(([key, value]) => `${key}: ${String(value)}`).join(' · ')}</small>}
          </div>
          <div><span>Admin {entry.adminId}</span><time dateTime={entry.createdAt}>{formatDateTime(entry.createdAt)}</time></div>
        </article>)}
    </section>
    {data && <Pagination page={page + 1} pageCount={data.totalPages} onChange={(nextPage) => setPage(nextPage - 1)} />}
  </>
}

function RequestRow({ request, onUpdated, compact = false }) {
  const toast = useToast()
  const [selectedStatus, setSelectedStatus] = useState(request.status)
  const [confirm, setConfirm] = useState('')
  const [busy, setBusy] = useState(false)
  const idempotencyKey = useRef(null)
  const canHaveAcceptedConnections = ['matched', 'fulfilled', 'expired'].includes(request.status?.toLowerCase())
  const { data: connections, reload: reloadConnections } = useQuery(async () => {
    if (!canHaveAcceptedConnections) return []
    const { data } = await api.get(`/api/requests/${request.id}/connections`)
    return data.filter((connection) => ['accepted', 'completed'].includes(connection.status?.toLowerCase()))
  }, [request.id, request.status], { initialValue: [] })
  useEffect(() => setSelectedStatus(request.status), [request.status])
  const statusOptions = {
    pending: ['pending', 'matching', 'matched', 'fulfilled', 'cancelled'],
    matching: ['matching', 'pending', 'matched', 'fulfilled', 'cancelled'],
    matched: ['matched', 'fulfilled', 'cancelled'],
    fulfilled: ['fulfilled'],
    cancelled: ['cancelled'],
    expired: ['expired'],
  }[request.status] || [request.status]
  const saveStatus = async () => {
    setBusy(true)
    try {
      await api.patch(`/api/admin/requests/${request.id}/status`, { status: selectedStatus }, {
        headers: { 'Idempotency-Key': idempotencyKey.current },
      })
      toast(`Request status updated to ${requestStatusLabel(selectedStatus)}.`)
      setConfirm('')
      idempotencyKey.current = null
      onUpdated()
    } catch (failure) {
      toast(getErrorMessage(failure), 'error')
      if ([404, 409].includes(failure.response?.status)) onUpdated()
    } finally { setBusy(false) }
  }
  const toggleFlag = async () => {
    setBusy(true)
    try {
      await api.patch(`/api/admin/requests/${request.id}/flag`, { flagged: !request.flagged }, {
        headers: { 'Idempotency-Key': idempotencyKey.current },
      })
      toast(request.flagged ? 'Request unflagged.' : 'Request flagged for review.')
      setConfirm('')
      idempotencyKey.current = null
      onUpdated()
    } catch (failure) {
      toast(getErrorMessage(failure), 'error')
      if ([404, 409].includes(failure.response?.status)) onUpdated()
    } finally { setBusy(false) }
  }
  const completeDonation = async () => {
    const connectionId = confirm.slice('complete:'.length)
    setBusy(true)
    try {
      await api.patch(`/api/connections/${connectionId}/complete`, {})
      toast('Donation marked completed.')
      setConfirm('')
      reloadConnections()
      onUpdated()
    } catch (failure) {
      toast(getErrorMessage(failure), 'error')
      if ([404, 409].includes(failure.response?.status)) reloadConnections()
    } finally { setBusy(false) }
  }
  const deleteExpiredRequest = async () => {
    setBusy(true)
    try {
      await api.delete(`/api/admin/requests/${request.id}/expired`, {
        headers: { 'Idempotency-Key': idempotencyKey.current },
      })
      toast('Expired request deleted.')
      cancelConfirmation()
      onUpdated()
    } catch (failure) {
      toast(getErrorMessage(failure), 'error')
      if ([404, 409].includes(failure.response?.status)) onUpdated()
    } finally { setBusy(false) }
  }
  const confirmAction = (action) => {
    idempotencyKey.current = window.crypto.randomUUID()
    setConfirm(action)
  }
  const cancelConfirmation = () => {
    setConfirm('')
    idempotencyKey.current = null
  }

  return <>
    <article className={`admin-request-row${compact ? ' compact' : ''}`}>
      <span className="admin-blood-circle" aria-label={`Blood group ${request.bloodGroup}`}>{request.bloodGroup}</span>
      <div className="admin-request-details">
        <div className="admin-request-title"><b>{request.hospitalName}</b><StatusBadge>{request.urgency}</StatusBadge>{request.flagged && <span className="admin-flag-label"><Flag size={14} /> Flagged</span>}</div>
        <p>{request.city}{request.locality ? ` · ${request.locality}` : ''}</p>
        <small>{request.unitsRequired} {request.unitsRequired === 1 ? 'unit' : 'units'} · Needed {formatDate(request.requiredDate)} · {requestStatusLabel(request.status)}</small>
        <div className="admin-request-actions">
          <FormField id={`status-${request.id}`} label="Update status"><select id={`status-${request.id}`} value={selectedStatus} onChange={(event) => setSelectedStatus(event.target.value)}>{statusOptions.map((status) => <option key={status} value={status}>{requestStatusLabel(status)}</option>)}</select></FormField>
          <Button variant="outline" className="button-small" disabled={selectedStatus === request.status || statusOptions.length === 1} onClick={() => confirmAction('status')}>Update status</Button>
          <Button variant={request.flagged ? 'danger-outline' : 'subtle'} className="button-small" onClick={() => confirmAction('flag')}>{request.flagged ? 'Unflag' : 'Flag'}</Button>
          {request.status?.toLowerCase() === 'expired' && <Button variant="danger-outline" className="button-small" onClick={() => confirmAction('delete')}>Delete expired request</Button>}
        </div>
      </div>
    </article>
    {connections.length > 0 && <section className="admin-completed-connections" aria-label="Accepted donor connections">
      {connections.map((connection) => <div key={connection.id} className="admin-completed-connection">
        <span>Connection {connection.id.slice(0, 8)}</span>
        {connection.status?.toLowerCase() === 'completed'
          ? <span><StatusBadge>Completed</StatusBadge> {formatDateTime(connection.completedAt)}</span>
          : <Button type="button" className="button-small" variant="outline" disabled={busy}
            onClick={() => setConfirm(`complete:${connection.id}`)}>Mark completed</Button>}
      </div>)}
    </section>}
    {confirm === 'status' && <ConfirmDialog title="Update request status?" description={`Change this request from ${requestStatusLabel(request.status)} to ${requestStatusLabel(selectedStatus)}? This action will be recorded in the audit log.`} confirmLabel="Update status" busy={busy} onCancel={() => !busy && cancelConfirmation()} onConfirm={saveStatus} />}
    {confirm === 'flag' && <ConfirmDialog title={request.flagged ? 'Remove this flag?' : 'Flag this request?'} description={request.flagged ? 'This request will no longer appear in Flagged Items.' : 'This request will appear in Flagged Items for administrator follow-up.'} confirmLabel={request.flagged ? 'Remove flag' : 'Flag request'} busy={busy} onCancel={() => !busy && cancelConfirmation()} onConfirm={toggleFlag} />}
    {confirm === 'delete' && <ConfirmDialog title="Delete this expired request permanently?" description="Outstanding and declined connections will also be removed. Requests with accepted donors or completed donations cannot be deleted. This action will be recorded in the audit log." confirmLabel="Delete expired request" danger busy={busy} onCancel={() => !busy && cancelConfirmation()} onConfirm={deleteExpiredRequest} />}
    {confirm.startsWith('complete:') && <ConfirmDialog title="Mark donation completed?" description="Confirm that the donor has actually completed this donation." confirmLabel="Mark completed" busy={busy} onCancel={() => !busy && setConfirm('')} onConfirm={completeDonation} />}
  </>
}

function DonorPanel({ data, loading, error, search, onSearchChange, onSearchSubmit, onRetry, onUpdated, compact = false }) {
  return <section className="admin-panel">
    <div className="admin-panel-heading"><div><h2>{compact ? 'Donors' : 'Donor directory'}</h2><p>Donor contact details are not shown in this directory.</p></div>{compact && <Link to="/admin/donors" className="admin-text-link">View all</Link>}</div>
    {onSearchSubmit && <form className="admin-filter-row admin-donor-search" onSubmit={onSearchSubmit}><FormField id="overviewDonorSearch" label="Search donors" value={search} onChange={(event) => onSearchChange(event.target.value)} maxLength={100} placeholder="Name, city or blood group" /><Button type="submit" variant="subtle" aria-label="Search donors"><Search size={16} /></Button></form>}
    {loading && <AdminSkeleton count={3} rows />}
    {error && <InlineAlert kind="error">{getErrorMessage(error)} <Button variant="subtle" onClick={onRetry}>Try again</Button></InlineAlert>}
    {data && !data.content.length && <EmptyState title="No donors found">Try a different search or clear the filters.</EmptyState>}
    {data?.content.map((donor) => <DonorRow key={donor.id} donor={donor} onUpdated={onUpdated} compact={compact} />)}
  </section>
}

function DonorRow({ donor, onUpdated, compact = false }) {
  const toast = useToast()
  const [confirm, setConfirm] = useState(false)
  const [busy, setBusy] = useState(false)
  const idempotencyKey = useRef(null)
  const deactivate = async () => {
    setBusy(true)
    try {
      await api.patch(`/api/admin/donors/${donor.id}/deactivate`, null, {
        headers: { 'Idempotency-Key': idempotencyKey.current },
      })
      toast('Donor profile deactivated.')
      setConfirm(false)
      idempotencyKey.current = null
      onUpdated()
    } catch (failure) {
      toast(getErrorMessage(failure), 'error')
      if ([404, 409].includes(failure.response?.status)) onUpdated()
    } finally { setBusy(false) }
  }
  return <>
    <article className={`admin-donor-row${compact ? ' compact' : ''}`}>
      <span className="admin-blood-circle donor">{donor.bloodGroup}</span>
      <div className="admin-donor-details"><b>{donor.displayName || 'Community donor'}</b><p>{[donor.locality, donor.city].filter(Boolean).join(', ') || 'Location not provided'}{donor.lastDonationDate ? ` · Last donated ${formatDate(donor.lastDonationDate)}` : ''}</p><small>{donor.age} years · {donor.gender} · {donor.availability ? 'Available' : 'Unavailable'} · {donor.active ? 'Active' : 'Inactive'}</small></div>
      {donor.active && <Button variant="danger-outline" className="button-small" onClick={() => { idempotencyKey.current = window.crypto.randomUUID(); setConfirm(true) }}>Deactivate</Button>}
    </article>
    {confirm && <ConfirmDialog title={`Deactivate ${donor.displayName || 'this donor'}?`} description="This removes the donor from matches and revokes their contact consent. This action will be recorded in the audit log." confirmLabel="Deactivate donor" danger busy={busy} onCancel={() => { if (!busy) { setConfirm(false); idempotencyKey.current = null } }} onConfirm={deactivate} />}
  </>
}

function AdminStat({ icon: Icon, label, value, critical = false }) {
  return <article className={`admin-stat-card${critical ? ' critical' : ''}`}><span className="admin-stat-icon"><Icon size={20} /></span><span className="admin-stat-label">{label}</span><b>{Number(value).toLocaleString()}</b></article>
}

function AdminSkeleton({ count, rows = false }) {
  return Array.from({ length: count }, (_, index) => <div key={index} className={rows ? 'admin-skeleton-row' : 'admin-skeleton-card'} aria-hidden="true"><span /><span /><span /></div>)
}

function formatDate(value) {
  return formatDateOnly(value)
}

function formatDateTime(value) {
  if (!value) return 'Recently'
  return new Date(value).toLocaleString(undefined, { dateStyle: 'medium', timeStyle: 'short' })
}
