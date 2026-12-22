import { useEffect, useRef, useState } from 'react'
import { Link, NavLink, Outlet, useLocation } from 'react-router-dom'
import { Activity, Bell, ChevronDown, HeartHandshake, LayoutDashboard, LogOut, Menu, Plus, Search, Settings, Users, X, Award } from 'lucide-react'
import { useAuth } from '../auth/AuthContext'
import { api } from '../api/client'
import { useQuery } from '../lib/useQuery'

const seekerNav = [
  { to: '/dashboard', label: 'Overview', icon: LayoutDashboard, end: true },
  { to: '/requests/new', label: 'Request blood', icon: Plus },
  { to: '/donate', label: 'Donate blood', icon: HeartHandshake },
  { to: '/requests', label: 'My requests', icon: Activity },
  { to: '/donor', label: 'Donor profile', icon: HeartHandshake },
  { to: '/donations', label: 'My donations', icon: Award },
  { to: '/connections', label: 'Connections', icon: Users },
  { to: '/notifications', label: 'Notifications', icon: Bell, count: true },
  { to: '/profile', label: 'My profile', icon: Settings },
]
const adminNav = [
  { to: '/admin/overview', label: 'Admin console', icon: LayoutDashboard, end: true },
  { to: '/admin/requests', label: 'Blood requests', icon: Activity },
  { to: '/admin/donors', label: 'Donors', icon: Users },
  { to: '/notifications', label: 'Notifications', icon: Bell, count: true },
  { to: '/profile', label: 'My profile', icon: Settings },
]

export default function AppLayout() {
  const { profile, signOut } = useAuth()
  const location = useLocation()
  const [open, setOpen] = useState(false)
  const menuButtonRef = useRef(null)
  const { data: unreadCount, error: unreadError, reload: reloadUnread } = useQuery(async () => {
    const { data } = await api.get('/api/notifications/unread-count')
    return data
  }, [location.pathname], { initialValue: 0 })
  useEffect(() => {
    const refresh = () => reloadUnread()
    window.addEventListener('bloodbridge:notifications-changed', refresh)
    return () => window.removeEventListener('bloodbridge:notifications-changed', refresh)
  }, [reloadUnread])
  useEffect(() => {
    if (!open) return undefined
    const closeOnEscape = (event) => {
      if (event.key === 'Escape') {
        setOpen(false)
        menuButtonRef.current?.focus()
      }
    }
    window.addEventListener('keydown', closeOnEscape)
    return () => window.removeEventListener('keydown', closeOnEscape)
  }, [open])
  const closeNavigation = () => {
    setOpen(false)
    menuButtonRef.current?.focus()
  }
  const nav = profile?.role?.toLowerCase() === 'admin' ? adminNav : seekerNav

  return (
    <div className="app-shell">
      {open && <button className="mobile-backdrop" aria-label="Close navigation" onClick={closeNavigation} />}
      <aside id="workspace-sidebar" className={`sidebar ${open ? 'sidebar-open' : ''}`}>
        <div className="sidebar-brand">
          <NavLink to={profile?.role?.toLowerCase() === 'admin' ? '/admin' : '/dashboard'} className="brand-link" onClick={closeNavigation}>
            <span className="brand-mark"><HeartHandshake size={23} /></span><span>BloodBridge<small>CARE, CONNECTED</small></span>
          </NavLink>
          <button className="icon-button sidebar-close" aria-label="Close navigation" onClick={closeNavigation}><X size={20} /></button>
        </div>
        <div className="workspace-label">WORKSPACE</div>
        <nav className="side-nav" aria-label="Main navigation">
          {nav.map(({ to, label, icon: Icon, end, count }) => (
            <NavLink key={to} to={to} end={end} onClick={closeNavigation} className={({ isActive }) => `side-link ${isActive ? 'active' : ''}`}>
              <Icon size={19} strokeWidth={1.8} /><span>{label}</span>{count && unreadCount > 0 && <span className="nav-count">{unreadCount}</span>}
            </NavLink>
          ))}
          <button type="button" className="side-link logout-link" onClick={signOut}><LogOut size={18} /><span>Log out</span></button>
        </nav>
        <div className="sidebar-footer">
          <div className="sidebar-help"><span className="help-dot" /><span><b>Need help?</b><small>Your local community is here.</small></span></div>
        </div>
      </aside>
      <main className="main-panel">
        <header className="topbar">
          <button ref={menuButtonRef} className="icon-button menu-button" aria-label="Toggle navigation" aria-controls="workspace-sidebar" aria-expanded={open} onClick={() => setOpen((current) => !current)}><Menu size={21} /></button>
          <div className="breadcrumb"><span>Workspace</span><ChevronDown size={14} /><b>{pageLabel(location.pathname)}</b></div>
          <div className="topbar-right">
            <NavLink to="/notifications" className="icon-button topbar-bell" aria-label={unreadError ? 'Notifications, count unavailable' : `Notifications${unreadCount > 0 ? `, ${unreadCount} unread` : ''}`}><Bell size={19} />{!unreadError && unreadCount > 0 && <span className="notification-dot" />}</NavLink>
            {unreadError && <span className="notification-api-status" role="status">
              <span>Notification count unavailable</span>
              <button type="button" aria-label="Retry notification count" onClick={reloadUnread}>Retry</button>
            </span>}
            <Link to="/profile" className="user-chip" aria-label="Open my profile">
              <span className="avatar">{(profile?.fullName || profile?.email || 'U').slice(0, 1).toUpperCase()}</span>
              <span className="user-chip-info"><b>{profile?.fullName || profile?.email}</b><small>{profile?.role?.toLowerCase() === 'admin' ? 'Administrator' : 'Requester / donor'}</small></span>
            </Link>
          </div>
        </header>
        <section className="content-panel"><Outlet /></section>
        <footer className="app-footer" aria-label="Important safety information">BloodBridge is a community connection service, not a medical provider or emergency service. For urgent care, contact your healthcare provider or local emergency services.</footer>
      </main>
    </div>
  )
}

function pageLabel(path) {
  if (path.startsWith('/admin/requests')) return 'Blood requests'
  if (path.startsWith('/admin/donors')) return 'Donor directory'
  if (path.startsWith('/requests/new')) return 'New request'
  if (path.endsWith('/matches')) return 'Find donors'
  if (/^\/requests\/[^/]+$/.test(path)) return 'Request details'
  if (path.startsWith('/requests/')) return 'Find donors'
  if (path.startsWith('/requests')) return 'My requests'
  if (path.startsWith('/donate')) return 'Donate blood'
  if (path.startsWith('/donor')) return 'Donor profile'
  if (path.startsWith('/donations')) return 'My donations'
  if (path.startsWith('/connections')) return 'Connections'
  if (path.startsWith('/notifications')) return 'Notifications'
  if (path.startsWith('/profile')) return 'My profile'
  if (path.startsWith('/admin')) return 'Overview'
  return 'Overview'
}
