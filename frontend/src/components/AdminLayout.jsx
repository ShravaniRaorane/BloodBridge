import { useEffect, useRef, useState } from 'react'
import { Link, NavLink, Outlet } from 'react-router-dom'
import { Activity, ArrowLeft, ClipboardList, Flag, LayoutDashboard, LogOut, Menu, Users, X } from 'lucide-react'
import { useAuth } from '../auth/AuthContext'

const links = [
  { to: '/admin/overview', label: 'Overview', icon: LayoutDashboard },
  { to: '/admin/donors', label: 'Donors', icon: Users },
  { to: '/admin/requests', label: 'Blood Requests', icon: Activity },
  { to: '/admin/flagged', label: 'Flagged Items', icon: Flag },
  { to: '/admin/audit-log', label: 'Audit Log', icon: ClipboardList },
]

export default function AdminLayout() {
  const { profile, signOut } = useAuth()
  const [open, setOpen] = useState(false)
  const menuButtonRef = useRef(null)
  const closeNavigation = () => {
    setOpen(false)
    menuButtonRef.current?.focus()
  }

  useEffect(() => {
    if (!open) return undefined
    const closeOnEscape = (event) => {
      if (event.key === 'Escape') closeNavigation()
    }
    window.addEventListener('keydown', closeOnEscape)
    return () => window.removeEventListener('keydown', closeOnEscape)
  }, [open])

  return (
    <div className="admin-shell">
      {open && <button className="admin-backdrop" aria-label="Close admin navigation" onClick={closeNavigation} />}
      <aside className={`admin-sidebar ${open ? 'admin-sidebar-open' : ''}`} id="admin-sidebar">
        <div className="admin-sidebar-header">
          <Link to="/admin/overview" className="admin-brand" onClick={closeNavigation}>
            <span className="admin-brand-mark">B</span><span>BloodBridge<small>Admin console</small></span>
          </Link>
          <button type="button" className="admin-menu-toggle admin-sidebar-close" aria-label="Close admin navigation" onClick={closeNavigation}><X size={20} /></button>
        </div>
        <nav className="admin-nav" aria-label="Admin navigation">
          {links.map(({ to, label, icon: Icon }) => <NavLink key={to} to={to} onClick={closeNavigation} className={({ isActive }) => `admin-nav-link${isActive ? ' active' : ''}`}><Icon size={19} /><span>{label}</span></NavLink>)}
          <button type="button" className="admin-nav-link admin-logout" onClick={signOut}><LogOut size={19} /><span>Log out</span></button>
        </nav>
        <div className="admin-sidebar-bottom">
          <Link className="admin-nav-link" to="/" onClick={closeNavigation}><ArrowLeft size={19} /><span>Back to site</span></Link>
          <div className="admin-user-card"><span className="admin-user-avatar">{(profile?.email || 'A').slice(0, 1).toUpperCase()}</span><span className="admin-user-info"><b>{profile?.email || 'Administrator'}</b><small>Approved administrator</small></span></div>
        </div>
      </aside>
      <main className="admin-main">
        <header className="admin-mobile-header">
          <button ref={menuButtonRef} type="button" className="admin-menu-toggle" aria-label="Toggle admin navigation" aria-controls="admin-sidebar" aria-expanded={open} onClick={() => setOpen((value) => !value)}><Menu size={21} /></button>
          <span>BloodBridge <b>Admin</b></span>
        </header>
        <div className="admin-content"><Outlet /></div>
      </main>
    </div>
  )
}
