import { useEffect, useState } from 'react'
import { Link, Navigate, useLocation, useNavigate } from 'react-router-dom'
import { ArrowLeft, ArrowRight, HeartHandshake, LockKeyhole, Mail, ShieldCheck } from 'lucide-react'
import { useAuth } from '../auth/AuthContext'
import { supabase } from '../api/supabase'
import { Button, FormField, InlineAlert } from '../components/UI'
import { validateCredentials } from '../lib/validation'

function AuthFrame({ children, title, subtitle }) {
  return (
    <main className="auth-shell">
      <div className="auth-aside"><Link to="/" className="brand-link"><span className="brand-mark"><HeartHandshake size={23} /></span><span>BloodBridge<small>CARE, CONNECTED</small></span></Link><div><span className="eyebrow">COMMUNITY CARE</span><h2>Here for each other, when it matters.</h2><p>Every connection begins with one caring person willing to help.</p></div><div className="auth-aside-note"><ShieldCheck size={18} /> Your account is protected and your information is handled with care.</div></div>
      <section className="auth-main"><div className="auth-mobile-brand"><Link to="/" className="brand-link"><span className="brand-mark"><HeartHandshake size={22} /></span><span>BloodBridge<small>CARE, CONNECTED</small></span></Link></div><div className="auth-card"><span className="eyebrow">WELCOME TO BLOODBRIDGE</span><h1>{title}</h1><p className="auth-subtitle">{subtitle}</p>{children}</div><Link className="auth-back-link" to="/"><ArrowLeft size={15} /> Back to home</Link></section>
    </main>
  )
}

export function LoginPage() {
  const { session, profile, configured } = useAuth()
  const navigate = useNavigate()
  const location = useLocation()
  const [form, setForm] = useState({ email: '', password: '' })
  const [errors, setErrors] = useState({})
  const [message, setMessage] = useState(location.state?.message || '')
  const [busy, setBusy] = useState(false)
  if (session && profile) return <Navigate to={profile.role?.toLowerCase() === 'admin' ? '/admin' : '/dashboard'} replace />

  const submit = async (event) => {
    event.preventDefault()
    const nextErrors = validateCredentials(form)
    setErrors(nextErrors)
    setMessage('')
    if (Object.keys(nextErrors).length) return
    if (!supabase) {
      setMessage('Add your Supabase project URL and anon key to frontend/.env.local to sign in.')
      return
    }
    setBusy(true)
    const { error } = await supabase.auth.signInWithPassword({ email: form.email.trim(), password: form.password })
    setBusy(false)
    if (error) setMessage(error.message)
    else navigate(location.state?.from?.pathname || '/dashboard', { replace: true })
  }
  return <AuthFrame title="Welcome back" subtitle="Sign in to continue to your BloodBridge account.">
    {message && <InlineAlert kind="error">{message}</InlineAlert>}
    <form className="form-stack" onSubmit={submit} noValidate>
      <FormField id="email" label="Email address" type="email" autoComplete="email" value={form.email} onChange={(e) => setForm({ ...form, email: e.target.value })} error={errors.email} placeholder="you@example.com" />
      <FormField id="password" label="Password" type="password" autoComplete="current-password" value={form.password} onChange={(e) => setForm({ ...form, password: e.target.value })} error={errors.password} placeholder="Enter your password" />
      <div className="form-between"><span /> <Link className="text-link" to="/reset-password">Forgot password?</Link></div>
      <Button type="submit" className="button-full" loading={busy}>Sign in <ArrowRight size={17} /></Button>
    </form>
    <div className="auth-divider"><span>NEW TO BLOODBRIDGE?</span></div>
    <Link className="button button-outline button-full" to="/register">Create an account</Link>
    {!configured && <p className="setup-note"><LockKeyhole size={15} /> Supabase is not configured in this environment.</p>}
  </AuthFrame>
}

export function RegisterPage() {
  const { session, profile, configured } = useAuth()
  const navigate = useNavigate()
  const [form, setForm] = useState({ fullName: '', email: '', phone: '', city: '', locality: '', password: '', confirmPassword: '' })
  const [errors, setErrors] = useState({})
  const [message, setMessage] = useState('')
  const [busy, setBusy] = useState(false)
  if (session && profile) return <Navigate to={profile.role?.toLowerCase() === 'admin' ? '/admin' : '/dashboard'} replace />

  const submit = async (event) => {
    event.preventDefault()
    const nextErrors = validateCredentials(form)
    setErrors(nextErrors)
    setMessage('')
    if (Object.keys(nextErrors).length) return
    if (!supabase) {
      setMessage('Add your Supabase project URL and anon key to frontend/.env.local to create an account.')
      return
    }
    setBusy(true)
    const { data, error } = await supabase.auth.signUp({
      email: form.email.trim(),
      password: form.password,
      options: {
        emailRedirectTo: `${window.location.origin}/login`,
        data: {
          full_name: form.fullName.trim(),
          phone: form.phone.trim(),
          city: form.city.trim(),
          locality: form.locality.trim(),
        },
      },
    })
    setBusy(false)
    if (error) setMessage(error.message)
    else if (!data.session) {
      navigate('/login', { replace: true, state: { message: 'Account created. Check your email to confirm your address, then sign in.' } })
    } else {
      setMessage('Your account was created. We are verifying your BloodBridge profile now.')
    }
  }
  return <AuthFrame title="Create your account" subtitle="Join your community and be there when it matters.">
    {message && <InlineAlert kind={message.startsWith('Your account') ? 'info' : 'error'}>{message}</InlineAlert>}
    <form className="form-stack register-form" onSubmit={submit} noValidate>
      <FormField id="fullName" label="Full name" autoComplete="name" value={form.fullName} onChange={(e) => setForm({ ...form, fullName: e.target.value })} error={errors.fullName} placeholder="Your name" />
      <FormField id="email" label="Email address" type="email" autoComplete="email" value={form.email} onChange={(e) => setForm({ ...form, email: e.target.value })} error={errors.email} placeholder="you@example.com" />
      <div className="form-grid-two">
        <FormField id="phone" label="Phone number" autoComplete="tel" value={form.phone} onChange={(e) => setForm({ ...form, phone: e.target.value })} error={errors.phone} placeholder="+1 555 0100" />
        <FormField id="city" label="City" autoComplete="address-level2" value={form.city} onChange={(e) => setForm({ ...form, city: e.target.value })} error={errors.city} placeholder="Your city" />
      </div>
      <FormField id="locality" label="Locality (optional)" autoComplete="address-level3" value={form.locality} onChange={(e) => setForm({ ...form, locality: e.target.value })} error={errors.locality} placeholder="Neighborhood or area" />
      <FormField id="password" label="Password" type="password" autoComplete="new-password" value={form.password} onChange={(e) => setForm({ ...form, password: e.target.value })} error={errors.password} hint="Use at least 6 characters." placeholder="Create a password" />
      <FormField id="confirmPassword" label="Confirm password" type="password" autoComplete="new-password" value={form.confirmPassword} onChange={(e) => setForm({ ...form, confirmPassword: e.target.value })} error={errors.confirmPassword} placeholder="Re-enter your password" />
      <Button type="submit" className="button-full" loading={busy}>Create account <ArrowRight size={17} /></Button>
    </form>
    <div className="auth-switch">Already have an account? <Link to="/login">Sign in</Link></div>
    {!configured && <p className="setup-note"><LockKeyhole size={15} /> Supabase is not configured in this environment.</p>}
  </AuthFrame>
}

export function ResetPasswordPage() {
  const [email, setEmail] = useState('')
  const [error, setError] = useState('')
  const [success, setSuccess] = useState('')
  const [busy, setBusy] = useState(false)
  const submit = async (event) => {
    event.preventDefault()
    setError('')
    setSuccess('')
    if (!/^[^\s@]+@[^\s@]+\.[^\s@]+$/.test(email)) {
      setError('Enter a valid email address.')
      return
    }
    if (!supabase) {
      setError('Add your Supabase project URL and anon key to frontend/.env.local to reset your password.')
      return
    }
    setBusy(true)
    const { error: resetError } = await supabase.auth.resetPasswordForEmail(email.trim(), { redirectTo: `${window.location.origin}/update-password` })
    setBusy(false)
    if (resetError) setError(resetError.message)
    else setSuccess('If an account exists for this address, a password reset link is on its way.')
  }
  return <AuthFrame title="Reset your password" subtitle="We’ll send a secure reset link to your email address.">
    {error && <InlineAlert kind="error">{error}</InlineAlert>}
    {success && <InlineAlert kind="success">{success}</InlineAlert>}
    <form className="form-stack" onSubmit={submit} noValidate>
      <FormField id="email" label="Email address" type="email" autoComplete="email" value={email} onChange={(e) => setEmail(e.target.value)} placeholder="you@example.com" />
      <Button type="submit" className="button-full" loading={busy}><Mail size={17} /> Send reset link</Button>
    </form>
    <div className="auth-switch"><Link to="/login"><ArrowLeft size={15} /> Back to sign in</Link></div>
  </AuthFrame>
}

export function UpdatePasswordPage() {
  const navigate = useNavigate()
  const [form, setForm] = useState({ password: '', confirmPassword: '' })
  const [error, setError] = useState('')
  const [busy, setBusy] = useState(false)
  const [hasSession, setHasSession] = useState(null)

  useEffect(() => {
    let active = true
    if (!supabase) {
      setHasSession(false)
      return () => { active = false }
    }
    supabase.auth.getSession().then(({ data }) => {
      if (active) setHasSession(Boolean(data.session))
    })
    return () => { active = false }
  }, [])

  const submit = async (event) => {
    event.preventDefault()
    setError('')
    if (form.password.length < 6) {
      setError('Password must be at least 6 characters.')
      return
    }
    if (form.password !== form.confirmPassword) {
      setError('Passwords do not match.')
      return
    }
    if (!supabase) {
      setError('Supabase is not configured in this environment.')
      return
    }
    setBusy(true)
    const { error: updateError } = await supabase.auth.updateUser({ password: form.password })
    if (updateError) {
      setError(updateError.message)
      setBusy(false)
      return
    }
    await supabase.auth.signOut()
    setBusy(false)
    navigate('/login', { replace: true, state: { message: 'Your password has been updated. Sign in with your new password.' } })
  }
  return <AuthFrame title="Choose a new password" subtitle="Set a new secure password for your BloodBridge account.">
    {hasSession === false && <InlineAlert kind="warning">This reset link is invalid or has expired. Request a new link to continue.</InlineAlert>}
    {error && <InlineAlert kind="error">{error}</InlineAlert>}
    {hasSession === null ? <p className="field-hint">Checking your reset link…</p> : hasSession ? <form className="form-stack" onSubmit={submit} noValidate>
      <FormField id="password" label="New password" type="password" autoComplete="new-password" value={form.password} onChange={(e) => setForm({ ...form, password: e.target.value })} hint="Use at least 6 characters." />
      <FormField id="confirmPassword" label="Confirm new password" type="password" autoComplete="new-password" value={form.confirmPassword} onChange={(e) => setForm({ ...form, confirmPassword: e.target.value })} />
      <Button type="submit" className="button-full" loading={busy}>Update password <ArrowRight size={17} /></Button>
    </form> : <Link className="button button-outline button-full" to="/reset-password">Request a new reset link</Link>}
    <div className="auth-switch"><Link to="/login"><ArrowLeft size={15} /> Back to sign in</Link></div>
  </AuthFrame>
}
