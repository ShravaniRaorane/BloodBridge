import { useEffect, useState } from 'react'
import { Link } from 'react-router-dom'
import { Activity, ArrowRight, Heart, HeartHandshake, MapPin, ShieldCheck, Users } from 'lucide-react'
import { api, getErrorMessage } from '../api/client'
import { useAuth } from '../auth/AuthContext'
import { Button, InlineAlert, LoadingState, StatusBadge } from '../components/UI'
import { requestStatusLabel } from '../lib/requestStatus'

export default function LandingPage() {
  const { profile } = useAuth()
  const [stats, setStats] = useState(null)
  const [urgent, setUrgent] = useState(null)
  const [statsError, setStatsError] = useState('')
  const [urgentError, setUrgentError] = useState('')

  useEffect(() => {
    let active = true
    api.get('/api/public/stats').then(({ data }) => { if (active) setStats(data) })
      .catch((error) => { if (active) setStatsError(getErrorMessage(error)) })
    api.get('/api/public/urgent-requests').then(({ data }) => { if (active) setUrgent(data) })
      .catch((error) => { if (active) setUrgentError(getErrorMessage(error)) })
    return () => { active = false }
  }, [])

  return (
    <div className="public-shell">
      <header className="public-header">
        <Link to="/" className="brand-link"><span className="brand-mark"><HeartHandshake size={23} /></span><span>BloodBridge<small>CARE, CONNECTED</small></span></Link>
        <nav className="public-nav" aria-label="Public navigation">
          <a href="#how-it-works">How it works</a><a href="#urgent-needs">Community needs</a>
        </nav>
        <div className="public-header-actions"><Link className="button button-subtle" to="/login">Sign in</Link><Link className="button button-primary" to="/register">Join BloodBridge <ArrowRight size={16} /></Link></div>
      </header>
      <main>
        <section className="hero-section">
          <div className="hero-copy">
            <div className="hero-kicker"><span className="pulse-dot" /> A little help can mean everything</div>
            <h1>When someone needs blood, <em>community shows up.</em></h1>
            <p>BloodBridge brings people who need blood together with willing donors in their community. A simple connection can make a world of difference.</p>
            <div className="hero-actions"><Link className="button button-primary button-large" to="/register">Get started <ArrowRight size={18} /></Link><Link className="button button-outline button-large" to={profile ? '/donate' : '/login'}>Donate Now <HeartHandshake size={18} /></Link><a className="button button-subtle button-large" href="#how-it-works">Learn how it works</a></div>
            <div className="hero-trust"><ShieldCheck size={18} /><span>Your information is handled with care and shared only with your consent.</span></div>
          </div>
          <div className="hero-art" aria-hidden="true">
            <div className="hero-orbit orbit-one" /><div className="hero-orbit orbit-two" />
            <div className="hero-heart"><Heart size={100} fill="currentColor" strokeWidth={1.3} /></div>
            <div className="hero-sticker sticker-top"><span className="sticker-icon"><Users size={19} /></span><span><b>People helping people</b><small>One caring community</small></span></div>
            <div className="hero-sticker sticker-bottom"><span className="blood-drop">+</span><span><b>Give what matters</b><small>Be there when it counts</small></span></div>
          </div>
        </section>

        <section className="stats-strip" aria-label="Live community statistics">
          {statsError ? <InlineAlert kind="error">{statsError}</InlineAlert> : stats ? <>
            <Stat icon={Users} value={stats.registeredDonors} label="Registered donors" />
            <Stat icon={Activity} value={stats.activeRequests} label="Active requests" />
            <Stat icon={Heart} value={stats.fulfilledRequests} label="Requests fulfilled" />
          </> : <LoadingState label="Loading community impact…" />}
        </section>

        <section className="how-section" id="how-it-works">
          <div className="section-heading"><span className="eyebrow">HOW BLOODBRIDGE WORKS</span><h2>Connection starts with care.</h2><p>We make it easier for people to find and offer support, one verified connection at a time.</p></div>
          <div className="steps-grid">
            <Step number="01" title="Tell us what’s needed" text="Share the blood group, location and timing so nearby donors can be found." />
            <Step number="02" title="Find a willing donor" text="See compatible, available community donors and send a connection request." />
            <Step number="03" title="Connect with care" text="Contact details are shared only after a donor accepts your request." />
          </div>
          <p className="medical-disclaimer">BloodBridge is not an emergency service or medical provider. If you have an urgent medical emergency, contact your local emergency services or healthcare provider.</p>
        </section>

        <section className="urgent-section" id="urgent-needs">
          <div className="section-heading section-heading-row"><div><span className="eyebrow">COMMUNITY NEEDS</span><h2>Requests needing support</h2><p>Live requests shared by our community. Please contact the requester through BloodBridge.</p></div><Link to="/register" className="text-link">Join to help <ArrowRight size={16} /></Link></div>
          {urgentError && <InlineAlert kind="error">{urgentError}</InlineAlert>}
          {urgent === null && !urgentError && <LoadingState label="Loading current requests…" />}
          {urgent?.length === 0 && <div className="public-empty">There are no open requests right now. Thank you for being ready to help.</div>}
          {urgent?.length > 0 && <div className="urgent-grid">{urgent.map((request) => <article className="urgent-card" key={request.id}>
            <div className="urgent-card-top"><span className="blood-type">{request.bloodGroup}</span><StatusBadge>{request.urgency}</StatusBadge></div>
            <h3>{request.unitsRequired} {request.unitsRequired === 1 ? 'unit' : 'units'} requested</h3>
            <p className="urgent-hospital">{request.hospitalName}</p>
            <div className="urgent-location"><MapPin size={15} />{[request.locality, request.city].filter(Boolean).join(', ')}</div>
            <div className="urgent-card-bottom"><span>Needed by {formatDate(request.requiredDate)}</span><StatusBadge>{requestStatusLabel(request.status)}</StatusBadge></div>
            <small className="urgent-expiry">Closes after the needed-by date unless fulfilled.</small>
          </article>)}</div>}
        </section>

        <section className="closing-cta"><div><span className="eyebrow">BE SOMEONE’S BRIDGE</span><h2>Showing up begins with saying yes.</h2><p>Create your free account to request help or register as a donor.</p></div><Link className="button button-white button-large" to="/register">Join the community <ArrowRight size={18} /></Link></section>
      </main>
      <footer className="public-footer"><Link to="/" className="brand-link"><span className="brand-mark"><HeartHandshake size={21} /></span><span>BloodBridge<small>CARE, CONNECTED</small></span></Link><span>Made for communities that care.</span><span>Not a substitute for professional medical advice.</span></footer>
    </div>
  )
}

function Stat({ icon: Icon, value, label }) {
  return <div className="stat-item"><span className="stat-icon"><Icon size={20} /></span><span className="stat-value">{Number(value).toLocaleString()}</span><span className="stat-label">{label}</span></div>
}
function Step({ number, title, text }) {
  return <article className="step-card"><span className="step-number">{number}</span><h3>{title}</h3><p>{text}</p></article>
}
function formatDate(value) {
  if (!value) return 'Date not specified'
  return new Date(`${value}T00:00:00`).toLocaleDateString(undefined, { month: 'short', day: 'numeric', year: 'numeric' })
}
