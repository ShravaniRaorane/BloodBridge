import { useEffect, useState } from 'react'
import { Link, useNavigate, useParams, useSearchParams } from 'react-router-dom'
import { Activity, ArrowRight, Award, Bell, CalendarDays, Check, Clock3, HeartHandshake, MapPin, Search, ShieldCheck, UserRound, Users } from 'lucide-react'
import { api, getErrorMessage } from '../api/client'
import { useAuth } from '../auth/AuthContext'
import LocationPicker from '../components/LocationPicker'
import { Button, ConfirmDialog, EmptyState, FormField, InlineAlert, LoadingState, PageTitle, Pagination, StatusBadge, useConfirm } from '../components/UI'
import { useToast } from '../components/ToastProvider'
import { formatDateOnly, getLocalDateString } from '../lib/date'
import { useQuery } from '../lib/useQuery'
import { requestStatusLabel, requestStatusMessage } from '../lib/requestStatus'
import { validateBloodRequest, validateDonor, validateMatchSearch, validateProfile } from '../lib/validation'

const GROUPS = ['O+', 'O-', 'A+', 'A-', 'B+', 'B-', 'AB+', 'AB-']
const TODAY = getLocalDateString
const pageSize = 8
function optionalCoordinate(value) {
  return value === '' || value == null ? null : Number(value)
}

function CoordinateFields({ form, update, description, privacyNote }) {
  return <div className="form-section">
    <h2>Location coordinates</h2>
    <p>{description}</p>
    <LocationPicker
      value={form.latitude === '' && form.longitude === ''
        ? null
        : { latitude: form.latitude, longitude: form.longitude }}
      onChange={(coordinates) => {
        update('latitude', coordinates?.latitude ?? '')
        update('longitude', coordinates?.longitude ?? '')
      }}
    />
    {privacyNote && <p className="privacy-note">{privacyNote}</p>}
  </div>
}

export function DashboardPage() {
  const { profile } = useAuth()
  const toast = useToast()
  const { data, loading, error, reload } = useQuery(async () => {
    const [requestsResponse, unreadResponse] = await Promise.all([
      api.get('/api/requests/me'),
      api.get('/api/notifications/unread-count'),
    ])
    let donor = null
    try { donor = (await api.get('/api/donors/me')).data } catch (failure) {
      if (failure.response?.status !== 404) throw failure
    }
    let donations = null
    if (donor) {
      donations = (await api.get('/api/donations/me', { params: { page: 0, size: 1 } })).data
    }
    return { requests: requestsResponse.data, unread: unreadResponse.data, donor, donations }
  }, [])
  const activeRequests = data?.requests.filter((request) => ['pending', 'matching', 'matched'].includes(request.status?.toLowerCase())) || []
  return <>
    <PageTitle eyebrow="YOUR COMMUNITY" title={`Good to see you${profile?.fullName ? `, ${profile.fullName.split(' ')[0]}` : ''}.`} description="Here’s what’s happening with your BloodBridge account." actions={<><Link className="button button-outline" to="/donate"><span>Donate blood</span><HeartHandshake size={17} /></Link><Link className="button button-primary" to="/requests/new"><span>Request blood</span><ArrowRight size={17} /></Link></>} />
    {loading && <LoadingState label="Loading your dashboard…" />}
    {error && <InlineAlert kind="error">{getErrorMessage(error)} <Button variant="subtle" onClick={reload}>Try again</Button></InlineAlert>}
    {data && <>
      {data.donations?.totalDonations > 0 && <section className="donation-thankyou-banner" role="status">
        <Award size={22} />
        <div><b>Thank you for donating.</b><p>Your last donation was confirmed {formatDateTime(data.donations.items[0]?.completedAt)}.</p>
          {!data.donations.canDonateNow && data.donations.nextEligibleDate && <p>You can donate again after {formatDate(data.donations.nextEligibleDate)}. Please confirm eligibility with your blood bank.</p>}
        </div><Link to="/donations">My donations</Link>
      </section>}
      <div className="metric-grid">
        <Metric icon={Activity} label="Open requests" value={activeRequests.length} tint="rose" />
        <Metric icon={HeartHandshake} label="Donor profile" value={data.donor?.active ? 'Active' : data.donor ? 'Inactive' : 'Not registered'} tint="sage" action={!data.donor && <Link className="metric-card-action" to="/donor">Become a donor</Link>} />
        <Metric icon={Bell} label="Unread notifications" value={data.unread} tint="gold" />
      </div>
      <div className="dashboard-grid">
        <section className="panel-card"><div className="panel-heading"><div><h2>Your blood requests</h2><p>Keep track of support you’ve requested.</p></div><Link className="text-link" to="/requests">View all <ArrowRight size={15} /></Link></div>
          {data.requests.length ? <div className="compact-list">{data.requests.slice(0, 4).map((request) => <div className="compact-row" key={request.id}><span className="blood-type blood-type-small">{request.bloodGroup}</span><div className="compact-main"><b>{request.patientName}</b><small>{request.hospitalName} · {request.city} · Needed by {formatDate(request.requiredDate)}</small></div><StatusBadge>{requestStatusLabel(request.status)}</StatusBadge></div>)}</div> : <EmptyState title="No requests yet">When you need blood, your request will appear here.</EmptyState>}
        </section>
        <section className="panel-card welcome-card"><div className="welcome-icon"><ShieldCheck size={23} /></div><h2>Every connection starts with trust.</h2><p>Your contact details stay private until a donor accepts. You see the donor’s contact details only if they consent to share them.</p><Link className="button button-outline" to="/profile">Review your profile <ArrowRight size={16} /></Link></section>
      </div>
      <div className="quick-actions">
        <Link to="/requests/new" className="quick-action"><span className="quick-icon"><Activity size={20} /></span><span><b>Request blood</b><small>Share a need with your community</small></span><ArrowRight size={16} /></Link>
        <Link to="/donate" className="quick-action"><span className="quick-icon"><HeartHandshake size={20} /></span><span><b>Donate blood</b><small>Offer help with a nearby request</small></span><ArrowRight size={16} /></Link>
        <Link to="/donor" className="quick-action"><span className="quick-icon sage"><HeartHandshake size={20} /></span><span><b>{data.donor ? 'Manage donor profile' : 'Become a donor'}</b><small>Let others know you’re willing to help</small></span><ArrowRight size={16} /></Link>
      </div>
    </>}
  </>
}

export function DonatePage() {
  const toast = useToast()
  const [searchParams, setSearchParams] = useSearchParams()
  const queryString = searchParams.toString()
  const urlHospital = searchParams.get('hospital') || ''
  const urlMinUnits = searchParams.get('minUnits') || ''
  const [hospitalInput, setHospitalInput] = useState(urlHospital)
  const [minUnitsInput, setMinUnitsInput] = useState(urlMinUnits)
  const [filtersOpen, setFiltersOpen] = useState(false)
  const [selectedRequest, setSelectedRequest] = useState(null)
  const [busy, setBusy] = useState(false)
  const [busyId, setBusyId] = useState(null)
  const { data, loading, error, reload } = useQuery(async () => {
    const params = Object.fromEntries(new URLSearchParams(queryString).entries())
    return (await api.get('/api/donate/requests', { params })).data
  }, [queryString], { initialValue: null })
  const needsDonor = error?.response?.status === 409
    && getErrorMessage(error).toLowerCase().includes('register as a donor first')
  const activeUrgencies = (searchParams.get('urgency') || '').split(',').filter(Boolean)
  const page = Math.max(0, Number.parseInt(searchParams.get('page') || '0', 10) || 0)
  const invalidMinUnits = minUnitsInput !== ''
    && (!/^\d+$/.test(minUnitsInput) || Number(minUnitsInput) < 1 || Number(minUnitsInput) > 20)
  const items = data?.items || []
  const hasActiveFilters = ['bloodGroup', 'city', 'locality', 'urgency', 'neededWithinDays', 'hospital', 'minUnits', 'hideOffered']
    .some((key) => searchParams.has(key))
  const activeSort = searchParams.get('sort')
  const hasActiveControls = hasActiveFilters || Boolean(activeSort && activeSort !== 'urgency')

  const updateParam = (key, value) => {
    const next = new URLSearchParams(searchParams)
    if (value === '' || value === null || value === undefined || value === false) next.delete(key)
    else next.set(key, String(value))
    next.delete('page')
    if (next.toString() !== queryString) setSearchParams(next)
  }
  const resetFilters = () => {
    setHospitalInput('')
    setMinUnitsInput('')
    setSearchParams(new URLSearchParams())
  }
  const toggleUrgency = (urgency) => {
    const next = new Set(activeUrgencies)
    if (next.has(urgency)) next.delete(urgency)
    else next.add(urgency)
    updateParam('urgency', [...next].join(','))
  }
  const removeFilter = (key, value) => {
    if (key === 'urgency') {
      updateParam(key, activeUrgencies.filter((urgency) => urgency !== value).join(','))
      return
    }
    updateParam(key, '')
  }
  const changePage = (nextPage) => {
    const next = new URLSearchParams(searchParams)
    if (nextPage === 0) next.delete('page')
    else next.set('page', String(nextPage))
    setSearchParams(next)
  }

  useEffect(() => {
    setHospitalInput(urlHospital)
  }, [urlHospital])

  useEffect(() => {
    setMinUnitsInput(urlMinUnits)
  }, [urlMinUnits])

  useEffect(() => {
    const normalized = hospitalInput.trim()
    if (normalized === (new URLSearchParams(queryString).get('hospital') || '')) return undefined
    const timeout = window.setTimeout(() => {
      const next = new URLSearchParams(queryString)
      if (normalized) next.set('hospital', normalized)
      else next.delete('hospital')
      next.delete('page')
      setSearchParams(next)
    }, 400)
    return () => window.clearTimeout(timeout)
  }, [hospitalInput, queryString, setSearchParams])

  const offer = async () => {
    if (!selectedRequest) return
    setBusy(true)
    setBusyId(selectedRequest.requestId)
    try {
      await api.post(`/api/donate/requests/${selectedRequest.requestId}/offer`)
      toast('Your offer to donate has been sent.')
      setSelectedRequest(null)
      reload()
    } catch (failure) {
      toast(getErrorMessage(failure), 'error')
      if (failure.response?.status === 409) reload()
    } finally {
      setBusy(false)
      setBusyId(null)
    }
  }

  return <>
    <PageTitle eyebrow="COMMUNITY DONATIONS" title="Donate blood" description="Browse open requests that match your donor profile and offer to help." />
    <InlineAlert kind="info">Preliminary matching only. A blood bank or doctor must confirm your eligibility before you donate.</InlineAlert>
    {!needsDonor && <>
      <div className="donate-mobile-filters"><Button type="button" variant="outline" aria-expanded={filtersOpen} aria-controls="donate-filter-panel" onClick={() => setFiltersOpen((open) => !open)}>Filters</Button>{hasActiveControls && <Button type="button" variant="subtle" onClick={resetFilters}>Reset filters</Button>}</div>
      <section id="donate-filter-panel" className={`donate-filter-panel panel-card ${filtersOpen ? 'is-open' : ''}`} aria-label="Donation request filters">
        <div className="donate-filter-grid">
          <FormField id="donate-blood-group" label="Blood group">
            <select id="donate-blood-group" value={searchParams.get('bloodGroup') || ''} onChange={(event) => updateParam('bloodGroup', event.target.value)}>
              <option value="">All compatible groups</option>{(data?.options?.bloodGroups || []).map((group) => <option key={group} value={group}>{group}</option>)}
            </select>
          </FormField>
          <FormField id="donate-city" label="City">
            <select id="donate-city" value={searchParams.get('city') || ''} onChange={(event) => updateParam('city', event.target.value)}>
              <option value="">All cities</option>{(data?.options?.cities || []).map((city) => <option key={city} value={city}>{city}</option>)}
            </select>
          </FormField>
          <FormField id="donate-locality" label="Locality" value={searchParams.get('locality') || ''} onChange={(event) => updateParam('locality', event.target.value)} maxLength={100} />
          <fieldset className="donate-urgency-field"><legend>Urgency</legend><div className="donate-urgency-chips">{['critical', 'urgent', 'normal'].map((urgency) => <button key={urgency} type="button" className={`urgency-chip urgency-${urgency} ${activeUrgencies.includes(urgency) ? 'selected' : ''}`} aria-pressed={activeUrgencies.includes(urgency)} onClick={() => toggleUrgency(urgency)}>{urgency[0].toUpperCase() + urgency.slice(1)}</button>)}</div></fieldset>
          <FormField id="donate-needed-within" label="Needed within">
            <select id="donate-needed-within" value={searchParams.get('neededWithinDays') || ''} onChange={(event) => updateParam('neededWithinDays', event.target.value)}>
              <option value="">Any time</option><option value="0">Today</option><option value="3">3 days</option><option value="7">7 days</option>
            </select>
          </FormField>
          <FormField id="donate-hospital" label="Hospital" type="search" value={hospitalInput} onChange={(event) => setHospitalInput(event.target.value)} maxLength={150} />
          <FormField id="donate-min-units" label="Minimum units" type="number" min="1" max="20" step="1" value={minUnitsInput} onChange={(event) => {
            const value = event.target.value
            setMinUnitsInput(value)
            if (!value || (/^\d+$/.test(value) && Number(value) >= 1 && Number(value) <= 20)) updateParam('minUnits', value)
          }} />
          {invalidMinUnits && <small className="donate-filter-error" role="alert">Enter a whole number between 1 and 20.</small>}
          <FormField id="donate-sort" label="Sort by">
            <select id="donate-sort" value={searchParams.get('sort') || 'urgency'} onChange={(event) => updateParam('sort', event.target.value === 'urgency' ? '' : event.target.value)}>
              <option value="urgency">Most urgent</option><option value="date">Nearest date</option><option value="newest">Newest</option>
            </select>
          </FormField>
          <label className="donate-hide-offered" htmlFor="donate-hide-offered"><input id="donate-hide-offered" type="checkbox" checked={searchParams.get('hideOffered') === 'true'} onChange={(event) => updateParam('hideOffered', event.target.checked ? 'true' : '')} /><span>Hide requests I already offered on</span></label>
        </div>
        <div className="donate-filter-actions"><Button type="button" variant="subtle" disabled={!hasActiveControls} onClick={resetFilters}>Reset filters</Button></div>
      </section>
      {hasActiveControls && <div className="active-filter-chips" aria-label="Active filters">{[
        ...(searchParams.get('bloodGroup') ? [{ key: 'bloodGroup', label: `Blood group: ${searchParams.get('bloodGroup')}` }] : []),
        ...(searchParams.get('city') ? [{ key: 'city', label: `City: ${searchParams.get('city')}` }] : []),
        ...(searchParams.get('locality') ? [{ key: 'locality', label: `Locality: ${searchParams.get('locality')}` }] : []),
        ...activeUrgencies.map((urgency) => ({ key: 'urgency', value: urgency, label: `Urgency: ${urgency}` })),
        ...(searchParams.has('neededWithinDays') ? [{ key: 'neededWithinDays', label: `Needed within: ${searchParams.get('neededWithinDays') === '0' ? 'Today' : `${searchParams.get('neededWithinDays')} days`}` }] : []),
        ...(searchParams.get('hospital') ? [{ key: 'hospital', label: `Hospital: ${searchParams.get('hospital')}` }] : []),
        ...(searchParams.get('minUnits') ? [{ key: 'minUnits', label: `Minimum units: ${searchParams.get('minUnits')}` }] : []),
        ...(searchParams.get('hideOffered') === 'true' ? [{ key: 'hideOffered', label: 'Hide offers already sent' }] : []),
        ...(activeSort && activeSort !== 'urgency' ? [{ key: 'sort', label: `Sort: ${activeSort === 'date' ? 'Nearest date' : 'Newest'}` }] : []),
      ].map((chip, index) => <button className="active-filter-chip" type="button" key={`${chip.key}-${chip.value || index}`} aria-label={`Remove ${chip.label} filter`} onClick={() => removeFilter(chip.key, chip.value)}>{chip.label}<span aria-hidden="true">×</span></button>)}</div>}
    </>}
    {loading && <div className="donate-request-grid" aria-label="Loading donation requests" aria-busy="true">
      {[1, 2, 3].map((item) => <div className="donate-skeleton" key={item}><span /><span /><span /><span /></div>)}
    </div>}
    {error && !needsDonor && <InlineAlert kind="error">{getErrorMessage(error)} <Button variant="subtle" onClick={reload}>Try again</Button></InlineAlert>}
    {needsDonor && !loading && <EmptyState title="Register as a donor to browse requests">Create or reactivate your donor profile to see compatible community requests.</EmptyState>}
    {needsDonor && <div className="donate-empty-action"><Link className="button button-primary" to="/donor">Become a donor <ArrowRight size={16} /></Link></div>}
    {!loading && !error && data && <div className="donate-results-count" role="status">{data.totalItems} matching {data.totalItems === 1 ? 'request' : 'requests'}</div>}
    {!loading && !error && data && items.length === 0 && <EmptyState
      title={hasActiveFilters ? 'No requests match these filters' : 'No matching requests right now'}
      action={hasActiveFilters && <Button type="button" variant="outline" onClick={resetFilters}>Reset filters</Button>}
    >{hasActiveFilters ? 'Remove a filter or reset to see more requests.' : 'Try again later as new requests are shared.'}</EmptyState>}
    {!loading && !error && items.length > 0 && <div className="donate-request-grid">
      {items.map((request) => <article className="donate-request-card" key={request.requestId}>
        <div className="donate-card-top"><span className="blood-type">{request.bloodGroup}</span><StatusBadge>{request.urgency}</StatusBadge></div>
        <h2>{request.hospitalName}</h2>
        <p className="donate-location"><MapPin size={15} />{[request.locality, request.city].filter(Boolean).join(', ')}</p>
        <div className="donate-card-meta"><span>{request.unitsRequired} {request.unitsRequired === 1 ? 'unit' : 'units'}</span><span>Needed by {formatDate(request.requiredDate)}</span></div>
        <details className="donate-request-details">
          <summary>View request details</summary>
          <dl>
            <div><dt>Hospital address</dt><dd>{request.hospitalAddress || 'Address not provided'}</dd></div>
            <div><dt>Blood group</dt><dd>{request.bloodGroup}</dd></div>
            <div><dt>Urgency</dt><dd>{request.urgency}</dd></div>
            <div><dt>Units required</dt><dd>{request.unitsRequired}</dd></div>
            <div><dt>Needed by</dt><dd>{formatDate(request.requiredDate)}</dd></div>
            <div><dt>Request status</dt><dd>{requestStatusLabel(request.status)}</dd></div>
            <div><dt>Additional details</dt><dd>{request.additionalDetails || 'No additional details shared.'}</dd></div>
          </dl>
        </details>
        <Button className="donate-offer-button" disabled={request.alreadyOffered || Boolean(busyId)} loading={busyId === request.requestId} onClick={() => setSelectedRequest(request)}>
          {request.alreadyOffered ? 'Offer sent' : 'I can donate'}
        </Button>
      </article>)}
    </div>}
    {!loading && !error && data?.totalPages > 1 && <nav className="donate-pagination" aria-label="Donation request pages">
      <Button type="button" variant="subtle" disabled={page === 0} onClick={() => changePage(page - 1)}>Previous</Button>
      {Array.from({ length: data.totalPages }, (_, index) => index)
        .filter((index) => index === 0 || index === data.totalPages - 1 || Math.abs(index - page) <= 1)
        .map((index) => <Button key={index} type="button" variant={index === page ? 'primary' : 'subtle'} aria-current={index === page ? 'page' : undefined} aria-label={`Page ${index + 1}`} onClick={() => changePage(index)}>{index + 1}</Button>)}
      <span>Page {page + 1} of {data.totalPages}</span>
      <Button type="button" variant="subtle" disabled={page + 1 >= data.totalPages} onClick={() => changePage(page + 1)}>Next</Button>
    </nav>}
    {selectedRequest && <ConfirmDialog title="Offer to donate?" description={`Send an offer to help with this ${selectedRequest.bloodGroup} request at ${selectedRequest.hospitalName}? Your contact details will stay private until the requester accepts.`} confirmLabel="Send offer" busy={busy} onCancel={() => !busy && setSelectedRequest(null)} onConfirm={offer} />}
  </>
}

export function RequestFormPage() {
  const navigate = useNavigate()
  const toast = useToast()
  const [form, setForm] = useState({
    patientName: '', bloodGroup: '', unitsRequired: '1', hospitalName: '', hospitalAddress: '',
    city: '', locality: '', contactPerson: '', contactNumber: '', urgency: 'urgent',
    requiredDate: TODAY(), additionalDetails: '', consentGiven: false, shareAdditionalDetails: false,
    latitude: '', longitude: '', radiusKm: '10',
  })
  const [errors, setErrors] = useState({})
  const [serverError, setServerError] = useState('')
  const [busy, setBusy] = useState(false)
  const update = (key, value) => setForm((current) => ({ ...current, [key]: value }))
  const submit = async (event) => {
    event.preventDefault()
    const nextErrors = validateBloodRequest(form)
    setErrors(nextErrors)
    setServerError('')
    if (Object.keys(nextErrors).length) return
    const payload = {
      ...form,
      unitsRequired: Number(form.unitsRequired),
      locality: form.locality.trim() || null,
      additionalDetails: form.additionalDetails.trim() || null,
      shareAdditionalDetails: form.shareAdditionalDetails,
      bloodGroup: form.bloodGroup,
      latitude: optionalCoordinate(form.latitude),
      longitude: optionalCoordinate(form.longitude),
      radiusKm: Number(form.radiusKm),
    }
    setBusy(true)
    try {
      await api.post('/api/requests', payload)
      toast('Your blood request has been submitted.')
      navigate('/requests')
    } catch (error) {
      setServerError(getErrorMessage(error))
    } finally { setBusy(false) }
  }
  return <>
    <PageTitle eyebrow="REQUEST SUPPORT" title="Create a blood request" description="Share the details that can help your community connect you with a donor." />
    <div className="form-panel">
      <div className="form-intro"><span className="form-step">REQUEST DETAILS</span><p>Fields marked <span aria-label="required">*</span> are required.</p></div>
      {serverError && <InlineAlert kind="error">{serverError}</InlineAlert>}
      <form className="form-stack" onSubmit={submit} noValidate>
        <div className="form-section"><h2>Patient and blood details</h2><div className="form-grid-two">
          <FormField id="patientName" label="Patient name *" value={form.patientName} onChange={(e) => update('patientName', e.target.value)} error={errors.patientName} maxLength={120} />
          <FormField id="bloodGroup" label="Blood group *" error={errors.bloodGroup}><select id="bloodGroup" value={form.bloodGroup} onChange={(e) => update('bloodGroup', e.target.value)} aria-invalid={Boolean(errors.bloodGroup)}><option value="">Select blood group</option>{GROUPS.map((group) => <option key={group}>{group}</option>)}</select></FormField>
          <FormField id="unitsRequired" label="Units required *" type="number" min="1" max="20" step="1" value={form.unitsRequired} onChange={(e) => update('unitsRequired', e.target.value)} error={errors.unitsRequired} />
          <FormField id="urgency" label="Urgency *" error={errors.urgency}><select id="urgency" value={form.urgency} onChange={(e) => update('urgency', e.target.value)}><option value="critical">Critical</option><option value="urgent">Urgent</option><option value="normal">Normal</option></select></FormField>
          <FormField id="requiredDate" label="Date needed *" type="date" min={TODAY()} value={form.requiredDate} onChange={(e) => update('requiredDate', e.target.value)} error={errors.requiredDate} hint="Open requests automatically expire at the end of this date if they are not fulfilled." />
        </div></div>
        <div className="form-section"><h2>Hospital and location</h2><div className="form-grid-two">
          <FormField id="hospitalName" label="Hospital name *" value={form.hospitalName} onChange={(e) => update('hospitalName', e.target.value)} error={errors.hospitalName} maxLength={150} />
          <FormField id="city" label="City *" value={form.city} onChange={(e) => update('city', e.target.value)} error={errors.city} maxLength={100} />
          <FormField id="hospitalAddress" label="Hospital address *" value={form.hospitalAddress} onChange={(e) => update('hospitalAddress', e.target.value)} error={errors.hospitalAddress} maxLength={250} />
          <FormField id="locality" label="Locality (optional)" value={form.locality} onChange={(e) => update('locality', e.target.value)} error={errors.locality} maxLength={100} />
        </div></div>
        <CoordinateFields form={form} update={update}
          description="Coordinates are optional and used only to calculate donor distance for this request." />
        <div className="form-section"><h2>Matching radius</h2><div className="form-grid-two">
          <FormField id="radiusKm" label="Search within *" error={errors.radiusKm}>
            <select id="radiusKm" value={form.radiusKm} onChange={(event) => update('radiusKm', event.target.value)}>
              {[5, 10, 25, 50].map((radius) => <option key={radius} value={radius}>{radius} km</option>)}
            </select>
          </FormField>
        </div></div>
        <div className="form-section"><h2>Contact information</h2><div className="form-grid-two">
          <FormField id="contactPerson" label="Contact person *" value={form.contactPerson} onChange={(e) => update('contactPerson', e.target.value)} error={errors.contactPerson} maxLength={120} />
          <FormField id="contactNumber" label="Contact phone *" type="tel" value={form.contactNumber} onChange={(e) => update('contactNumber', e.target.value)} error={errors.contactNumber} placeholder="+1 555 0100" />
        </div>
          <FormField id="additionalDetails" label="Additional details (optional)" className="field-full"><textarea id="additionalDetails" rows="4" maxLength={1000} value={form.additionalDetails} onChange={(e) => update('additionalDetails', e.target.value)} aria-invalid={Boolean(errors.additionalDetails)} placeholder="Anything else donors should know?" /></FormField>
        </div>
        <label className="check-row"><input type="checkbox" checked={form.consentGiven} onChange={(e) => update('consentGiven', e.target.checked)} /><span>I understand my blood group, hospital, address, location, urgency, units and needed-by date are shown to potential donors. My contact name and phone stay hidden until a donor accepts a connection. <b>*</b>{errors.consentGiven && <small className="field-error">{errors.consentGiven}</small>}</span></label>
        <label className="check-row"><input type="checkbox" checked={form.shareAdditionalDetails} onChange={(e) => update('shareAdditionalDetails', e.target.checked)} /><span>I consent to showing my additional details to potential donors. Leave unchecked to keep them private.</span></label>
        <p className="privacy-note">After a donor accepts, they can see the contact information you provided. You will see the donor’s contact details only when the donor has consented to share them.</p>
        <InlineAlert kind="info">BloodBridge is a community connection service, not an emergency service or medical provider. Contact your healthcare provider or emergency services for urgent care.</InlineAlert>
        <div className="form-actions"><Link className="button button-subtle" to="/requests">Cancel</Link><Button type="submit" loading={busy}>Submit request <ArrowRight size={17} /></Button></div>
      </form>
    </div>
  </>
}

export function RequestsPage() {
  const toast = useToast()
  const { data, loading, error, reload } = useQuery(async () => (await api.get('/api/requests/me')).data, [])
  const { data: connections, setData: setConnections, error: connectionsError, reload: reloadConnections } =
    useQuery(async () => (await api.get('/api/connections/me')).data, [], { initialValue: [] })
  const [page, setPage] = useState(1)
  const [pendingAction, setPendingAction] = useState(null)
  const [busy, setBusy] = useState(false)
  const pages = Math.ceil((data?.length || 0) / pageSize)
  const items = data?.slice((page - 1) * pageSize, page * pageSize) || []

  const act = async () => {
    if (!pendingAction) return
    setBusy(true)
    try {
      if (pendingAction.action === 'delete') {
        await api.delete(`/api/requests/${pendingAction.request.id}/expired`)
      } else if (pendingAction.action === 'cancel') {
        await api.delete(`/api/requests/${pendingAction.request.id}`)
      } else {
        await api.patch(`/api/requests/${pendingAction.request.id}/status`, { status: 'fulfilled' })
      }
      toast(pendingAction.action === 'delete' ? 'Expired request deleted.'
        : pendingAction.action === 'cancel' ? 'Request cancelled.' : 'Request marked fulfilled.')
      setPendingAction(null)
      reload()
      reloadConnections()
    } catch (failure) {
      toast(getErrorMessage(failure), 'error')
    } finally { setBusy(false) }
  }
  return <>
    <PageTitle eyebrow="YOUR SUPPORT REQUESTS" title="My requests" description="Review updates and connect with willing donors." actions={<Link className="button button-primary" to="/requests/new">New request <ArrowRight size={16} /></Link>} />
    <section className="request-lifecycle panel-card" aria-labelledby="request-lifecycle-title">
      <h2 id="request-lifecycle-title">How request status and expiry work</h2>
      <p>Every request automatically expires at the end of its needed-by date unless you mark it fulfilled or cancel it first.</p>
      <dl>
        <div><dt>Pending</dt><dd>Waiting for donor responses. Find compatible donors or wait for a donor to respond.</dd></div>
        <div><dt>Matching</dt><dd>Connection requests have been sent; wait for a donor to respond.</dd></div>
        <div><dt>Matched</dt><dd>One or more donors accepted. Confirm each donation only after it happens; the request is fulfilled automatically when all requested units are confirmed.</dd></div>
        <div><dt>Fulfilled</dt><dd>All requested units were confirmed or you marked the need as met. The request is closed.</dd></div>
        <div><dt>Cancelled</dt><dd>You cancelled the request. It is closed.</dd></div>
        <div><dt>Expired</dt><dd>The needed-by date passed. The request is closed to new donor connections.</dd></div>
      </dl>
    </section>
    {loading && <LoadingState label="Loading your requests…" />}
    {error && <InlineAlert kind="error">{getErrorMessage(error)} <Button variant="subtle" onClick={reload}>Try again</Button></InlineAlert>}
    {connectionsError && <InlineAlert kind="error">{getErrorMessage(connectionsError)} <Button variant="subtle" onClick={reloadConnections}>Try again</Button></InlineAlert>}
    {data && !data.length && <EmptyState title="No requests to show">Create a request to share your need with available donors.</EmptyState>}
    {items.length > 0 && <div className="request-list">{items.map((request) => <RequestCard
      key={request.id}
      request={request}
      onAction={setPendingAction}
      connections={(connections || []).filter((connection) => connection.requestId === request.id
        && ['accepted', 'completed'].includes(connection.status?.toLowerCase()))}
      onDonationCompleted={(updated) => {
        setConnections((current) => current.map((connection) => connection.id === updated.id ? updated : connection))
        reload()
      }}
    />)}</div>}
    <Pagination page={page} pageCount={pages} onChange={setPage} />
    {pendingAction && <ConfirmDialog
      title={pendingAction.action === 'delete' ? 'Delete this expired request permanently?'
        : pendingAction.action === 'cancel' ? 'Cancel this request?' : 'Mark request fulfilled?'}
      description={pendingAction.action === 'delete'
        ? 'Outstanding and declined connections will also be removed. Requests with accepted donors or completed donations cannot be deleted.'
        : pendingAction.action === 'cancel' ? 'This request will be marked as cancelled. You cannot undo this action.'
          : 'Confirm that the blood need has been fulfilled.'}
      confirmLabel={pendingAction.action === 'delete' ? 'Delete expired request'
        : pendingAction.action === 'cancel' ? 'Cancel request' : 'Mark fulfilled'}
      danger={pendingAction.action !== 'fulfill'}
      busy={busy}
      onCancel={() => !busy && setPendingAction(null)}
      onConfirm={act}
    />}
  </>
}

export function RequestDetailsPage() {
  const { requestId } = useParams()
  const navigate = useNavigate()
  const toast = useToast()
  const { data: request, loading, error, reload } = useQuery(
    async () => (await api.get(`/api/requests/${requestId}`)).data,
    [requestId],
  )
  const [pendingAction, setPendingAction] = useState(null)
  const [busy, setBusy] = useState(false)
  const status = request?.status?.toLowerCase()
  const active = ['pending', 'matching', 'matched'].includes(status)

  const act = async () => {
    if (!pendingAction || !request) return
    setBusy(true)
    try {
      if (pendingAction === 'delete') {
        await api.delete(`/api/requests/${request.id}/expired`)
      } else if (pendingAction === 'cancel') {
        await api.delete(`/api/requests/${request.id}`)
      } else {
        await api.patch(`/api/requests/${request.id}/status`, { status: 'fulfilled' })
      }
      toast(pendingAction === 'delete' ? 'Expired request deleted.'
        : pendingAction === 'cancel' ? 'Request cancelled.' : 'Request marked fulfilled.')
      setPendingAction(null)
      if (pendingAction === 'delete') navigate('/requests')
      else reload()
    } catch (failure) {
      toast(getErrorMessage(failure), 'error')
    } finally { setBusy(false) }
  }

  return <>
    <PageTitle eyebrow="REQUEST DETAILS" title={request?.patientName || 'Blood request'} description="Review the request information and current status." actions={<Link className="button button-subtle" to="/requests">Back to requests</Link>} />
    {loading && <LoadingState label="Loading request details…" />}
    {error && <InlineAlert kind="error">{getErrorMessage(error)} <Button variant="subtle" onClick={reload}>Try again</Button></InlineAlert>}
    {request && <>
      <section className="request-details-panel panel-card" aria-labelledby="request-detail-heading">
        <div className="request-detail-heading"><div><span className="blood-type">{request.bloodGroup}</span><StatusBadge>{request.urgency}</StatusBadge></div><StatusBadge>{requestStatusLabel(status)}</StatusBadge></div>
        <h2 id="request-detail-heading">{request.patientName}</h2>
        <dl className="request-detail-grid">
          <div><dt>Hospital</dt><dd>{request.hospitalName}</dd></div>
          <div><dt>Address</dt><dd>{request.hospitalAddress}</dd></div>
          <div><dt>City and locality</dt><dd>{[request.locality, request.city].filter(Boolean).join(', ')}</dd></div>
          <div><dt>Units required</dt><dd>{request.unitsRequired}</dd></div>
          <div><dt>Needed by</dt><dd>{formatDate(request.requiredDate)}</dd></div>
          <div><dt>Contact person</dt><dd>{request.contactPerson}</dd></div>
          <div><dt>Contact number</dt><dd>{request.contactNumber}</dd></div>
          {request.additionalDetails && <div className="request-detail-extra"><dt>Additional details</dt><dd>{request.additionalDetails}</dd></div>}
        </dl>
      </section>
      <p className="request-next-step">{requestStatusMessage(status)}</p>
      <div className="request-detail-actions">
        {['pending', 'matching'].includes(status) && <Link className="button button-primary" to={`/requests/${request.id}/matches`}>Find donors <Search size={16} /></Link>}
        {status === 'matched' && <Link className="button button-primary" to={`/requests/${request.id}/matches`}>View donor responses <Users size={16} /></Link>}
        {['pending', 'matching'].includes(status) && <Button variant="subtle" onClick={() => setPendingAction('cancel')}>Cancel request</Button>}
        {active && <Button variant="outline" onClick={() => setPendingAction('fulfill')}>Mark fulfilled</Button>}
        {status === 'expired' && <Button variant="danger-outline" onClick={() => setPendingAction('delete')}>Delete expired request</Button>}
      </div>
    </>}
    {pendingAction && <ConfirmDialog
      title={pendingAction === 'delete' ? 'Delete this expired request permanently?'
        : pendingAction === 'cancel' ? 'Cancel this request?' : 'Mark request fulfilled?'}
      description={pendingAction === 'delete'
        ? 'Outstanding and declined connections will also be removed. Requests with accepted donors or completed donations cannot be deleted.'
        : pendingAction === 'cancel' ? 'This request will be marked as cancelled. You cannot undo this action.'
          : 'Confirm that the blood need has been fulfilled.'}
      confirmLabel={pendingAction === 'delete' ? 'Delete expired request'
        : pendingAction === 'cancel' ? 'Cancel request' : 'Mark fulfilled'}
      danger={pendingAction !== 'fulfill'}
      busy={busy}
      onCancel={() => !busy && setPendingAction(null)}
      onConfirm={act}
    />}
  </>
}

function RequestCard({ request, onAction, connections = [], onDonationCompleted }) {
  const status = request.status?.toLowerCase()
  return <article className="request-card">
    <div className="request-card-main"><span className="blood-type">{request.bloodGroup}</span><div><div className="request-heading"><h2><Link aria-label={`View details for ${request.patientName}`} to={`/requests/${request.id}`}>{request.patientName}</Link></h2><StatusBadge>{request.urgency}</StatusBadge></div><p>{request.hospitalName} · {request.city}</p><div className="request-meta"><span><CalendarDays size={14} /> {status === 'expired' ? 'Expired' : 'Needed by'} {formatDate(request.requiredDate)}</span><span><Clock3 size={14} /> {request.unitsRequired} {request.unitsRequired === 1 ? 'unit' : 'units'}</span><StatusBadge>{requestStatusLabel(status)}</StatusBadge></div></div></div>
    <p className="request-next-step">{requestStatusMessage(status)}</p>
    {connections.length > 0 && <section className="request-donation-connections" aria-label="Accepted donor connections">
      {connections.map((connection) => <div className="request-donation-row" key={connection.id}>
        <span>{connection.donorProfile?.fullName || 'Connected donor'}</span>
        <DonationCompletionControl connection={connection} onCompleted={onDonationCompleted} />
      </div>)}
    </section>}
    <div className="request-card-actions">
      <Link className="button button-subtle button-small" to={`/requests/${request.id}`}>View details</Link>
      {['pending', 'matching', 'matched'].includes(status) && <Link className="button button-primary button-small" to={`/requests/${request.id}/matches`}>{status === 'matched' ? 'View connections' : 'Find donors'} <Search size={15} /></Link>}
      {['pending', 'matching'].includes(status) && <Button variant="subtle" className="button-small" onClick={() => onAction({ request, action: 'cancel' })}>Cancel</Button>}
      {['pending', 'matching', 'matched'].includes(status) && <Button variant="outline" className="button-small" onClick={() => onAction({ request, action: 'fulfill' })}>Mark fulfilled</Button>}
      {status === 'expired' && <Button variant="danger-outline" className="button-small" aria-label={`Delete expired request ${request.patientName}`} onClick={() => onAction({ request, action: 'delete' })}>Delete expired request</Button>}
    </div>
    {request.flagged && <InlineAlert kind="warning">This request has been flagged for administrator review.</InlineAlert>}
    {request.additionalDetails && <p className="request-detail">{request.additionalDetails}</p>}
  </article>
}

function DonationCompletionControl({ connection, onCompleted }) {
  const toast = useToast()
  const [dialogOpen, setDialogOpen] = useState(false)
  const [thankYouNote, setThankYouNote] = useState('')
  const [busy, setBusy] = useState(false)
  const status = connection.status?.toLowerCase()

  const complete = async () => {
    setBusy(true)
    try {
      const { data } = await api.patch(`/api/connections/${connection.id}/complete`, {
        thankYouNote: thankYouNote.trim() || null,
      })
      toast('Donation completion confirmed.')
      setDialogOpen(false)
      setThankYouNote('')
      onCompleted?.(data)
    } catch (failure) {
      toast(getErrorMessage(failure), 'error')
    } finally { setBusy(false) }
  }

  if (status === 'completed') {
    return <div className="donation-completion-status"><StatusBadge>Completed</StatusBadge><time dateTime={connection.completedAt}>{formatDateTime(connection.completedAt)}</time></div>
  }
  if (status !== 'accepted') return null

  const firstName = connection.donorProfile?.fullName?.trim().split(/\s+/)[0] || 'this donor'
  return <>
    <div className="donation-completion-action">
      <Button type="button" className="button-small" variant="outline" onClick={() => setDialogOpen(true)}>Confirm donation completed</Button>
      <small>Confirm only after the donation has actually happened.</small>
    </div>
    {dialogOpen && <div className="modal-backdrop" role="presentation">
      <section className="confirm-dialog donation-completion-dialog" role="dialog" aria-modal="true" aria-labelledby={`complete-title-${connection.id}`}>
        <h2 id={`complete-title-${connection.id}`}>Confirm that {firstName} donated</h2>
        <p>Confirm only after the donation has actually happened.</p>
        <label htmlFor={`thank-you-${connection.id}`}>Thank-you note (max 300 chars)</label>
        <textarea id={`thank-you-${connection.id}`} rows="4" maxLength={300} value={thankYouNote}
          onChange={(event) => setThankYouNote(event.target.value)} />
        <small className="donation-note-count">{thankYouNote.length}/300</small>
        <div className="dialog-actions">
          <Button type="button" variant="subtle" disabled={busy} onClick={() => {
            setDialogOpen(false)
            setThankYouNote('')
          }}>Cancel</Button>
          <Button type="button" loading={busy} onClick={complete}>Confirm</Button>
        </div>
      </section>
    </div>}
  </>
}

export function DonorPage() {
  const toast = useToast()
  const { data: donor, loading, error, reload } = useQuery(async () => {
    try { return (await api.get('/api/donors/me')).data } catch (failure) {
      if (failure.response?.status === 404) return null
      throw failure
    }
  }, [])
  const { data: donationSummary, loading: donationSummaryLoading } = useQuery(async () => {
    try { return (await api.get('/api/donations/me', { params: { page: 0, size: 1 } })).data } catch (failure) {
      if (failure.response?.status === 404) return null
      throw failure
    }
  }, [donor?.id], { enabled: Boolean(donor?.id) })
  const [confirmDeactivate, setConfirmDeactivate] = useState(false)
  const [busy, setBusy] = useState(false)
  const [savingAvailability, setSavingAvailability] = useState(false)
  const [form, setForm] = useState(null)
  const cooldownActive = Boolean(donationSummary?.nextEligibleDate && !donationSummary.canDonateNow)

  useEffect(() => {
    if (donor !== undefined && donor !== null) setForm({
      bloodGroup: donor.bloodGroup, age: String(donor.age), gender: donor.gender,
      lastDonationDate: donor.lastDonationDate || '', availability: donor.availability,
      contactConsent: donor.contactConsent, profileDetailsConsent: Boolean(donor.profileDetailsConsent),
      phone: '', city: donor.city || '', locality: donor.locality || '',
      latitude: donor.latitude == null ? '' : String(donor.latitude),
      longitude: donor.longitude == null ? '' : String(donor.longitude),
    })
    else if (donor === null) setForm({
      bloodGroup: '', age: '', gender: '', lastDonationDate: '', availability: true,
      contactConsent: false, profileDetailsConsent: false,
      phone: '', city: '', locality: '', latitude: '', longitude: '',
    })
  }, [donor])

  const submit = async (event) => {
    event.preventDefault()
    const nextErrors = validateDonor(form, undefined, { requireContactConsent: !donor })
    setForm({ ...form, _errors: nextErrors })
    if (Object.keys(nextErrors).length) return
    const payload = {
      bloodGroup: form.bloodGroup, age: Number(form.age), gender: form.gender.trim(),
      lastDonationDate: form.lastDonationDate || null, availability: form.availability,
      contactConsent: form.contactConsent, phone: form.phone.trim() || null,
      profileDetailsConsent: form.profileDetailsConsent,
      city: form.city.trim() || null, locality: form.locality.trim() || null,
      latitude: optionalCoordinate(form.latitude), longitude: optionalCoordinate(form.longitude),
    }
    setBusy(true)
    try {
      if (donor) await api.put('/api/donors/me', payload)
      else await api.post('/api/donors', payload)
      toast(donor ? 'Donor profile updated.' : 'You are registered as a donor.')
      reload()
    } catch (failure) { toast(getErrorMessage(failure), 'error') } finally { setBusy(false) }
  }

  const toggleAvailability = async () => {
    setSavingAvailability(true)
    try {
      await api.patch('/api/donors/availability', { availability: !donor.availability })
      toast(donor.availability ? 'You are now unavailable for requests.' : 'Your availability is now on.')
      reload()
    } catch (failure) { toast(getErrorMessage(failure), 'error') } finally { setSavingAvailability(false) }
  }
  const deactivate = async () => {
    setBusy(true)
    try {
      await api.delete('/api/donors/me')
      setConfirmDeactivate(false)
      toast('Donor registration deactivated.')
      reload()
    } catch (failure) { toast(getErrorMessage(failure), 'error') } finally { setBusy(false) }
  }
  const update = (key, value) => setForm((current) => ({ ...current, [key]: value }))

  return <>
    <PageTitle eyebrow="DONOR COMMUNITY" title={donor ? 'Your donor profile' : 'Become a donor'} description="Your generosity can make a meaningful difference for someone nearby." />
    {loading && <LoadingState label="Loading donor profile…" />}
    {error && <InlineAlert kind="error">{getErrorMessage(error)} <Button variant="subtle" onClick={reload}>Try again</Button></InlineAlert>}
    {donor?.active === false && <InlineAlert kind="warning">This donor profile is inactive and cannot be reactivated from this page. Contact BloodBridge support if you want to participate again.</InlineAlert>}
    {form && !loading && !error && <div className="form-panel">
      <div className="form-intro"><span className="form-step">{donor ? 'DONOR INFORMATION' : 'DONOR REGISTRATION'}</span><p>Potential requesters can see your blood group and city/locality. Your name, age, and last donation date are shared only after a connection is accepted if you opt in below. Contact details require separate consent.</p></div>
      <form className="form-stack" onSubmit={submit} noValidate>
        {form._errors && Object.keys(form._errors).length > 0 && <InlineAlert kind="error">Please review the highlighted fields.</InlineAlert>}
        <div className="form-grid-two">
          <FormField id="bloodGroup" label="Blood group *" error={form._errors?.bloodGroup}><select id="bloodGroup" value={form.bloodGroup} onChange={(e) => update('bloodGroup', e.target.value)}><option value="">Select blood group</option>{GROUPS.map((group) => <option key={group}>{group}</option>)}</select></FormField>
          <FormField id="age" label="Age *" type="number" min="18" max="65" step="1" value={form.age} onChange={(e) => update('age', e.target.value)} error={form._errors?.age} />
          <FormField id="gender" label="Gender *" value={form.gender} onChange={(e) => update('gender', e.target.value)} error={form._errors?.gender} maxLength={30} />
          <FormField id="lastDonationDate" label="Last donation date (optional)" type="date" max={TODAY()} value={form.lastDonationDate} onChange={(e) => update('lastDonationDate', e.target.value)} error={form._errors?.lastDonationDate} />
          <FormField id="phone" label="Phone number (optional)" type="tel" value={form.phone} onChange={(e) => update('phone', e.target.value)} error={form._errors?.phone} placeholder="Leave blank to keep current" />
          <FormField id="city" label="City (optional)" value={form.city} onChange={(e) => update('city', e.target.value)} error={form._errors?.city} maxLength={100} />
          <FormField id="locality" label="Locality (optional)" value={form.locality} onChange={(e) => update('locality', e.target.value)} error={form._errors?.locality} maxLength={100} />
        </div>
        <CoordinateFields form={form} update={update}
          description="Your exact coordinates are kept private and used only to calculate distance for matches."
          privacyNote="Your exact location is never shown to other users. Only the approximate distance is shown." />
        <label className="check-row"><input type="checkbox" checked={form.availability} disabled={cooldownActive && !form.availability} onChange={(e) => update('availability', e.target.checked)} /><span>Show me as available for compatible requests when I save my profile.{cooldownActive && <small className="field-hint">You can turn availability on after {formatDate(donationSummary.nextEligibleDate)}.</small>}</span></label>
        <label className="check-row"><input type="checkbox" checked={form.contactConsent} onChange={(e) => update('contactConsent', e.target.checked)} /><span>I consent to sharing my contact details with the requester only after I accept their connection request. <b>*</b>{form._errors?.contactConsent && <small className="field-error">{form._errors.contactConsent}</small>}</span></label>
        <label className="check-row"><input type="checkbox" checked={Boolean(form.profileDetailsConsent)} onChange={(e) => update('profileDetailsConsent', e.target.checked)} /><span>I separately consent to sharing my name, age, and last donation date with the requester after the connection is accepted. You can change this choice later.</span></label>
        <div className="form-actions">
          <Button type="submit" loading={busy}>{donor ? 'Save changes' : 'Register as a donor'} <ArrowRight size={16} /></Button>
          {donor?.active && <div className="availability-control"><p role="status">Currently {donor.availability ? 'available for new compatible requests' : 'paused and hidden from new matches'}.</p>{cooldownActive && <p>You can donate again after {formatDate(donationSummary.nextEligibleDate)}. Please confirm eligibility with your blood bank.</p>}<Button type="button" variant="subtle" loading={savingAvailability} disabled={(!donor.availability && (cooldownActive || donationSummaryLoading))} aria-label={donor.availability ? 'Pause donor availability' : 'Resume donor availability'} onClick={toggleAvailability}>{donor.availability ? 'Pause availability' : 'Resume availability'}</Button></div>}
          {donor && <Button type="button" variant="danger-outline" onClick={() => setConfirmDeactivate(true)}>Deactivate profile</Button>}
        </div>
      </form>
    </div>}
    {confirmDeactivate && <ConfirmDialog title="Deactivate your donor profile?" description="You will no longer appear as an available donor. This action cannot be undone from your account; contact BloodBridge support if you want to participate again." confirmLabel="Deactivate profile" danger busy={busy} onCancel={() => setConfirmDeactivate(false)} onConfirm={deactivate} />}
  </>
}

export function DonationsPage() {
  const [page, setPage] = useState(0)
  const { data, loading, error, reload } = useQuery(async () => {
    try {
      return { ...(await api.get('/api/donations/me', { params: { page, size: pageSize } })).data, donorProfileMissing: false }
    } catch (failure) {
      if (failure.response?.status === 404) {
        return {
          totalDonations: 0,
          lastDonationDate: null,
          nextEligibleDate: null,
          canDonateNow: true,
          milestones: [1, 3, 5, 10].map((donations) => ({ donations, achieved: false })),
          items: [],
          page,
          size: pageSize,
          totalPages: 0,
          donorProfileMissing: true,
        }
      }
      throw failure
    }
  }, [page])

  return <>
    <PageTitle eyebrow="DONOR COMMUNITY" title="My donations" description="Your confirmed donations, milestones, and eligibility timeline." />
    {loading && <LoadingState label="Loading your donation history…" />}
    {error && <InlineAlert kind="error">{data ? `Couldn’t refresh donation history. Previously loaded results are hidden until the refresh succeeds. ${getErrorMessage(error)}` : getErrorMessage(error)} <Button variant="subtle" onClick={reload}>Retry</Button></InlineAlert>}
    {data && loading && <p className="sr-only" role="status">Refreshing donation history…</p>}
    {data && !error && <>
      <div className="donation-summary-grid">
        <Metric icon={HeartHandshake} label="Total donations" value={data.totalDonations} tint="rose" />
        <Metric icon={CalendarDays} label="Last donation" value={data.lastDonationDate ? formatDate(data.lastDonationDate) : 'Not yet'} tint="sage" />
        <Metric icon={Clock3} label="Next eligible date" value={data.canDonateNow ? 'You can donate now' : data.nextEligibleDate ? formatDate(data.nextEligibleDate) : 'Availability paused'} tint="gold" />
      </div>
      <section className="donation-milestones panel-card" aria-labelledby="milestone-heading">
        <h2 id="milestone-heading">Donation milestones</h2>
        <div className="milestone-list">{data.milestones.map((milestone) => <span key={milestone.donations}
          className={`milestone-badge${milestone.achieved ? ' achieved' : ''}`}
          aria-label={`${milestone.donations} donation milestone${milestone.achieved ? ', achieved' : ', not yet achieved'}`}>
          <Award size={17} /> {milestone.donations} {milestone.donations === 1 ? 'donation' : 'donations'}
        </span>)}</div>
      </section>
      <section className="donation-history-list panel-card" aria-labelledby="donation-history-heading">
        <h2 id="donation-history-heading">Donation history</h2>
        {!data.items.length && <EmptyState title="No confirmed donations yet">
          {data.donorProfileMissing
            ? <>Your donation history will appear here after a requester confirms a donation. <Link to="/donor">Set up your donor profile</Link>.</>
            : 'Your donation history will appear here after a requester confirms a donation.'}
        </EmptyState>}
        {data.items.map((item) => <article className="donation-history-item" key={item.connectionId}>
          <div className="donation-history-date"><StatusBadge>Completed</StatusBadge><time dateTime={item.completedAt}>{formatDateTime(item.completedAt)}</time></div>
          <div><b>{item.bloodGroup} · {item.hospitalName}</b><p>{item.city} · {item.units} {item.units === 1 ? 'unit' : 'units'}</p>
            {item.thankYouNote && <blockquote>{item.thankYouNote}</blockquote>}
          </div>
        </article>)}
      </section>
      <Pagination page={page + 1} pageCount={data.totalPages} onChange={(nextPage) => setPage(nextPage - 1)} />
    </>}
  </>
}

export function MatchesPage() {
  const { requestId } = useParams()
  const toast = useToast()
  const [request, setRequest] = useState(null)
  const [requestError, setRequestError] = useState('')
  const [connections, setConnections] = useState([])
  const [connectionsError, setConnectionsError] = useState('')
  const [form, setForm] = useState({ bloodGroup: '', city: '', locality: '' })
  const [errors, setErrors] = useState({})
  const [results, setResults] = useState(null)
  const [error, setError] = useState('')
  const [loading, setLoading] = useState(true)
  const [busyId, setBusyId] = useState(null)

  useEffect(() => {
    let active = true
    api.get(`/api/requests/${requestId}`).then(({ data }) => {
      if (!active) return
      setRequest(data)
      setForm({ bloodGroup: data.bloodGroup, city: data.city, locality: data.locality || '' })
    }).catch((failure) => { if (active) setRequestError(getErrorMessage(failure)) }).finally(() => { if (active) setLoading(false) })
    api.get(`/api/requests/${requestId}/connections`).then(({ data }) => {
      if (active) setConnections(data)
    }).catch((failure) => {
      if (active) setConnectionsError(getErrorMessage(failure))
    })
    return () => { active = false }
  }, [requestId])

  const canSearch = ['pending', 'matching', 'matched'].includes(request?.status?.toLowerCase())
  const search = async (event) => {
    event.preventDefault()
    if (!canSearch) return
    const nextErrors = validateMatchSearch(form)
    setErrors(nextErrors)
    setError('')
    if (Object.keys(nextErrors).length) return
    setLoading(true)
    try {
      const { data } = await api.get('/api/matching/donors', { params: {
        bloodGroup: form.bloodGroup,
        city: form.city.trim(),
        ...(form.locality.trim() ? { locality: form.locality.trim() } : {}),
        latitude: request.latitude,
        longitude: request.longitude,
        radiusKm: request.radiusKm ?? 10,
      } })
      setResults(data)
    } catch (failure) { setError(getErrorMessage(failure)) } finally { setLoading(false) }
  }
  const connect = async (donorId) => {
    setBusyId(donorId)
    try {
      const { data: connection } = await api.post('/api/matching/connections', { requestId, donorId })
      setConnections((current) => [connection, ...current])
      setRequest((current) => current?.status === 'pending' ? { ...current, status: 'matching' } : current)
      toast('Connection request sent to the donor.')
      setResults((current) => current?.filter((result) => result.donorId !== donorId))
    } catch (failure) { toast(getErrorMessage(failure), 'error') } finally { setBusyId(null) }
  }
  const respond = async (connectionId, action) => {
    setBusyId(connectionId)
    try {
      const { data: updated } = await api.patch(`/api/connections/${connectionId}`, { action })
      setConnections((current) => current.map((connection) => connection.id === connectionId ? updated : connection))
      setRequest((current) => current ? { ...current, status: updated.requestStatus } : current)
      if (action === 'accepted') setResults(null)
      toast(action === 'accepted' ? 'Connection accepted.' : 'Connection declined.')
    } catch (failure) {
      toast(getErrorMessage(failure), 'error')
    } finally { setBusyId(null) }
  }
  return <>
    <PageTitle eyebrow="DONOR MATCHING" title="Find a compatible donor" description={request ? `For ${request.patientName} · ${request.bloodGroup} · ${request.city}` : 'Search available donors by blood group and location.'} actions={<Link className="button button-subtle" to="/requests">Back to requests</Link>} />
    {requestError && <InlineAlert kind="error">{requestError}</InlineAlert>}
    {request && connections.length > 0 && <section className="request-connections panel-card" aria-labelledby="request-connections-title">
      <h2 id="request-connections-title">Donor responses</h2>
      <p>Donor name, age, and last donation date are shown only after acceptance if the donor opts in. Contact details require separate consent.</p>
      {connections.map((connection) => <article className="request-connection" key={connection.id}>
        <div>
          <div className="connection-status"><b>{connection.directionLabel === 'Donor offered' ? 'Donor offer' : 'Donor connection'}</b><StatusBadge>{requestStatusLabel(connection.status)}</StatusBadge></div>
          <p>Received {formatDateTime(connection.createdAt)}</p>
          {connection.donorProfile && <dl className="donor-shared-details">
            <div><dt>Donor</dt><dd>{connection.donorProfile.fullName || 'Donor'}</dd></div>
            <div><dt>Age</dt><dd>{connection.donorProfile.age}</dd></div>
            <div><dt>Last donation</dt><dd>{connection.donorProfile.lastDonationDate ? formatDate(connection.donorProfile.lastDonationDate) : 'Not provided'}</dd></div>
          </dl>}
          {connection.status?.toLowerCase() === 'accepted' && !connection.donorProfile && <p>The donor accepted but did not opt in to sharing their name, age, or last donation date.</p>}
          {connection.contact && <div className="connection-contact"><b>Donor contact details</b>{connection.contact.phone && <span>{connection.contact.phone}</span>}<span>{[connection.contact.locality, connection.contact.city].filter(Boolean).join(', ')}</span></div>}
          <DonationCompletionControl connection={connection} onCompleted={(updated) => {
            setConnections((current) => current.map((item) => item.id === updated.id ? updated : item))
            setRequest((current) => current ? { ...current, status: updated.requestStatus } : current)
          }} />
          {connection.status?.toLowerCase() === 'requested' && connection.initiatedBy === 'donor' && connection.canRespond && <p>A donor offered to help. Accept or decline this offer.</p>}
          {connection.status?.toLowerCase() === 'requested' && connection.initiatedBy !== 'donor' && <p>Waiting for this donor to respond. Their profile details remain private.</p>}
          {connection.status?.toLowerCase() === 'declined' && <p>The donor declined the connection request.</p>}
          {connection.status?.toLowerCase() === 'requested' && !connection.canRespond && !connection.canDecline && <p>This request is {requestStatusLabel(connection.requestStatus).toLowerCase()}; this connection can no longer be accepted.</p>}
        </div>
        {(connection.canRespond || connection.canDecline) && <div className="connection-actions">
          {connection.canRespond && <Button variant="outline" className="button-small" disabled={Boolean(busyId)} loading={busyId === connection.id} onClick={() => respond(connection.id, 'accepted')}>Accept</Button>}
          {connection.canDecline && <Button variant="subtle" className="button-small" disabled={Boolean(busyId)} onClick={() => respond(connection.id, 'declined')}>Decline</Button>}
        </div>}
      </article>)}
    </section>}
    {connectionsError && <InlineAlert kind="error">{connectionsError}</InlineAlert>}
    {request && canSearch && <div className="match-search-panel"><form onSubmit={search} className="form-stack" noValidate><div className="form-grid-two">
      <FormField id="bloodGroup" label="Recipient blood group *" error={errors.bloodGroup}><select id="bloodGroup" value={form.bloodGroup} onChange={(e) => setForm({ ...form, bloodGroup: e.target.value })}><option value="">Select blood group</option>{GROUPS.map((group) => <option key={group}>{group}</option>)}</select></FormField>
      <FormField id="city" label="City *" value={form.city} onChange={(e) => setForm({ ...form, city: e.target.value })} error={errors.city} maxLength={100} />
      <FormField id="locality" label="Locality (optional)" value={form.locality} onChange={(e) => setForm({ ...form, locality: e.target.value })} error={errors.locality} maxLength={100} />
    </div><div className="form-actions"><Button type="submit" loading={loading}><Search size={16} /> Search available donors</Button></div></form></div>}
    {request && !canSearch && <InlineAlert kind={request.status?.toLowerCase() === 'expired' ? 'warning' : 'info'}>{requestStatusMessage(request.status)}</InlineAlert>}
    {error && <InlineAlert kind="error">{error}</InlineAlert>}
    {loading && !requestError && <LoadingState label="Loading donor matches…" />}
    {results && !results.length && <EmptyState title="No available donors found">Try a nearby city or check again later. Donor matches reflect current availability.</EmptyState>}
    {results?.length > 0 && <div className="match-results"><div className="panel-heading"><div><h2>{results.length} compatible {results.length === 1 ? 'donor' : 'donors'}</h2><p>Names, ages, and donation history are shared only after acceptance if the donor opts in.</p></div></div>{results.map((result) => <article className="donor-result" key={result.donorId}><span className="donor-avatar"><UserRound size={23} /></span><div className="donor-result-main"><h3>Compatible donor</h3><div className="donor-result-meta"><span className="blood-type blood-type-small">{result.bloodGroup}</span><span><MapPin size={14} />{[result.locality, result.city].filter(Boolean).join(', ')}</span><span>{result.distanceKm == null ? 'Distance unknown' : `${result.distanceKm.toFixed(1)} km away`}</span></div><p>{result.matchReason}</p></div><Button loading={busyId === result.donorId} disabled={Boolean(busyId)} onClick={() => connect(result.donorId)}>Request connection</Button></article>)}</div>}
    {!request && !loading && <EmptyState title="Request not available">Return to your request list and choose a current request.</EmptyState>}
  </>
}

export function ConnectionsPage() {
  const toast = useToast()
  const { data, loading, error, reload } = useQuery(async () => (await api.get('/api/connections/me')).data, [])
  const [busyId, setBusyId] = useState(null)
  const [page, setPage] = useState(1)
  const items = data?.slice((page - 1) * pageSize, page * pageSize) || []
  const respond = async (connectionId, action) => {
    setBusyId(connectionId)
    try {
      await api.patch(`/api/connections/${connectionId}`, { action })
      toast(action === 'accepted' ? 'Connection accepted.' : 'Connection declined.')
      reload()
    } catch (failure) { toast(getErrorMessage(failure), 'error') } finally { setBusyId(null) }
  }
  return <>
    <PageTitle eyebrow="CONNECTIONS" title="Connection requests" description="Review offers and requests, see their current status, and respond when action is needed." />
    {loading && <LoadingState label="Loading connection requests…" />}
    {error && <InlineAlert kind="error">{getErrorMessage(error)} <Button variant="subtle" onClick={reload}>Try again</Button></InlineAlert>}
    {data && !data.length && <EmptyState title="No connection requests yet">When someone contacts you about a request, it will appear here.</EmptyState>}
    {items.map((connection) => {
      const requestStatus = connection.requestStatus?.toLowerCase()
      const canRespond = connection.canRespond === true
      const canDecline = connection.canDecline === true
      const details = connection.requestDetails
      return <article className="connection-card" key={connection.id}>
        <div className="connection-icon"><HeartHandshake size={21} /></div>
        <div className="connection-info">
          <h2>{details?.hospitalName || 'Blood request'} · {details?.bloodGroup || 'Request'}</h2>
          <p>{[details?.locality, details?.city].filter(Boolean).join(', ')} · Received {formatDateTime(connection.createdAt)}</p>
          <div className="connection-status"><span className="direction-pill">{connection.directionLabel}</span><StatusBadge>{requestStatusLabel(connection.status)}</StatusBadge></div>
          {details && <dl className="connection-request-details">
            <div><dt>Hospital address</dt><dd>{details.hospitalAddress}</dd></div>
            <div><dt>Units / urgency</dt><dd>{details.unitsRequired} · {details.urgency}</dd></div>
            <div><dt>Needed by</dt><dd>{formatDate(details.requiredDate)}</dd></div>
            {details.additionalDetails && <div><dt>Additional details</dt><dd>{details.additionalDetails}</dd></div>}
          </dl>}
          {connection.donorProfile && <dl className="donor-shared-details">
            <div><dt>Donor</dt><dd>{connection.donorProfile.fullName || 'Donor'}</dd></div>
            <div><dt>Age</dt><dd>{connection.donorProfile.age}</dd></div>
            <div><dt>Last donation</dt><dd>{connection.donorProfile.lastDonationDate ? formatDate(connection.donorProfile.lastDonationDate) : 'Not provided'}</dd></div>
          </dl>}
          {connection.status?.toLowerCase() === 'accepted' && connection.initiatedBy === 'donor' && !connection.donorProfile && <p>The donor accepted but did not opt in to sharing their name, age, or last donation date.</p>}
          {connection.contact && <div className="connection-contact"><b>{connection.contact.fullName || (connection.initiatedBy === 'donor' ? 'Requester contact details' : 'Donor contact details')}</b>{connection.contact.phone && <span>{connection.contact.phone}</span>}<span>{[connection.contact.locality, connection.contact.city].filter(Boolean).join(', ')}</span>{connection.contact.hospitalAddress && <span>{connection.contact.hospitalAddress}</span>}</div>}
          {connection.status?.toLowerCase() === 'requested' && canRespond && <p className="connection-expired-note">{connection.initiatedBy === 'donor' ? 'A donor offered to help. Accept or decline this offer.' : 'A requester asked you to donate. Accept or decline this request.'}</p>}
          {connection.status?.toLowerCase() === 'requested' && !canRespond && !canDecline && <p className="connection-expired-note">{connection.directionLabel === 'You offered' || connection.directionLabel === 'You requested' ? 'Waiting for the other party to respond.' : `This request is ${requestStatusLabel(requestStatus).toLowerCase()} and can no longer be accepted.`}</p>}
          {connection.status?.toLowerCase() === 'requested' && canDecline && !canRespond && <p className="connection-expired-note">This request is {requestStatusLabel(requestStatus).toLowerCase()}; you can decline this outstanding connection.</p>}
        </div>
        {(canRespond || canDecline) && <div className="connection-actions">{canRespond && <Button variant="outline" className="button-small" disabled={Boolean(busyId)} loading={busyId === connection.id} onClick={() => respond(connection.id, 'accepted')}>Accept</Button>}{canDecline && <Button variant="subtle" className="button-small" disabled={Boolean(busyId)} onClick={() => respond(connection.id, 'declined')}>Decline</Button>}</div>}
      </article>
    })}
    <Pagination page={page} pageCount={Math.ceil((data?.length || 0) / pageSize)} onChange={setPage} />
  </>
}

export function NotificationsPage() {
  const toast = useToast()
  const { data, loading, error, reload, setData } = useQuery(async () => (await api.get('/api/notifications')).data, [])
  const [busy, setBusy] = useState(false)
  const [page, setPage] = useState(1)
  const items = data?.slice((page - 1) * pageSize, page * pageSize) || []
  const markRead = async (notification) => {
    try {
      const { data: updated } = await api.patch(`/api/notifications/${notification.id}/read`)
      setData((current) => current.map((item) => item.id === notification.id ? updated : item))
      window.dispatchEvent(new Event('bloodbridge:notifications-changed'))
    } catch (failure) { toast(getErrorMessage(failure), 'error') }
  }
  const markAll = async () => {
    setBusy(true)
    try {
      await api.patch('/api/notifications/read-all')
      setData((current) => current.map((item) => ({ ...item, read: true })))
      window.dispatchEvent(new Event('bloodbridge:notifications-changed'))
      toast('All notifications marked as read.')
    } catch (failure) { toast(getErrorMessage(failure), 'error') } finally { setBusy(false) }
  }
  return <>
    <PageTitle eyebrow="YOUR UPDATES" title="Notifications" description="Updates about your requests and donor connections." actions={data?.some((item) => !item.read) && <Button variant="outline" loading={busy} onClick={markAll}>Mark all as read</Button>} />
    {loading && <LoadingState label="Loading notifications…" />}
    {error && <InlineAlert kind="error">{getErrorMessage(error)} <Button variant="subtle" onClick={reload}>Try again</Button></InlineAlert>}
    {data && !data.length && <EmptyState title="You’re all caught up">New updates will appear here.</EmptyState>}
    {items.map((notification) => {
      const target = notification.title === 'Donation completed' ? '/donations'
        : notification.title === 'Donation confirmed' ? '/requests' : null
      return <article className={`notification-card ${notification.read ? '' : 'unread'}`} key={notification.id}>
        <span className="notification-icon"><Bell size={18} /></span>
        <div className="notification-copy"><h2>{target ? <Link to={target}>{notification.title}</Link> : notification.title}</h2><p>{notification.message}</p><small>{formatDateTime(notification.createdAt)}</small></div>
        {!notification.read && <Button className="button-small" variant="subtle" onClick={() => markRead(notification)}>Mark read</Button>}
      </article>
    })}
    <Pagination page={page} pageCount={Math.ceil((data?.length || 0) / pageSize)} onChange={setPage} />
  </>
}

export function ProfilePage() {
  const { profile, refreshProfile, session } = useAuth()
  const toast = useToast()
  const [form, setForm] = useState({ fullName: profile?.fullName || '', phone: profile?.phone || '', city: profile?.city || '', locality: profile?.locality || '' })
  const [errors, setErrors] = useState({})
  const [busy, setBusy] = useState(false)
  const [serverError, setServerError] = useState('')
  useEffect(() => setForm({ fullName: profile?.fullName || '', phone: profile?.phone || '', city: profile?.city || '', locality: profile?.locality || '' }), [profile])
  const submit = async (event) => {
    event.preventDefault()
    const nextErrors = validateProfile(form)
    setErrors(nextErrors)
    setServerError('')
    if (Object.keys(nextErrors).length) return
    setBusy(true)
    try {
      await api.put('/api/profile/me', {
        fullName: form.fullName.trim() || null,
        phone: form.phone.trim() || null,
        city: form.city.trim() || null,
        locality: form.locality.trim() || null,
      })
      await refreshProfile(session)
      toast('Profile saved successfully.')
    } catch (failure) { setServerError(getErrorMessage(failure)) } finally { setBusy(false) }
  }
  return <>
    <PageTitle eyebrow="ACCOUNT SETTINGS" title="My profile" description="Keep your contact and location details current." />
    <div className="profile-layout"><div className="panel-card profile-summary"><span className="profile-avatar"><UserRound size={30} /></span><h2>{profile?.fullName || 'Community member'}</h2><p>{profile?.email}</p><span className="role-pill">{profile?.role}</span><div className="profile-security"><ShieldCheck size={17} /><span>Your role is verified by BloodBridge.</span></div></div>
      <div className="form-panel profile-form"><form className="form-stack" onSubmit={submit} noValidate>{serverError && <InlineAlert kind="error">{serverError}</InlineAlert>}<div className="form-grid-two">
        <FormField id="fullName" label="Full name" value={form.fullName} onChange={(e) => setForm({ ...form, fullName: e.target.value })} error={errors.fullName} maxLength={120} />
        <FormField id="email" label="Email address" type="email" value={profile?.email || ''} disabled hint="Email is managed securely by your authentication provider." />
        <FormField id="phone" label="Phone number" type="tel" value={form.phone} onChange={(e) => setForm({ ...form, phone: e.target.value })} error={errors.phone} />
        <FormField id="city" label="City" value={form.city} onChange={(e) => setForm({ ...form, city: e.target.value })} error={errors.city} maxLength={100} />
        <FormField id="locality" label="Locality" value={form.locality} onChange={(e) => setForm({ ...form, locality: e.target.value })} error={errors.locality} maxLength={100} />
      </div><div className="form-actions"><Button type="submit" loading={busy}>Save profile <Check size={16} /></Button></div></form></div>
    </div>
  </>
}

function Metric({ icon: Icon, label, value, tint, action }) {
  return <div className="metric-card"><span className={`metric-icon ${tint}`}><Icon size={20} /></span><span className="metric-label">{label}</span><b className="metric-value">{value}</b>{action}</div>
}
function formatDate(value) {
  return formatDateOnly(value)
}
function formatDateTime(value) {
  if (!value) return 'Recently'
  return new Date(value).toLocaleString(undefined, { dateStyle: 'medium', timeStyle: 'short' })
}
