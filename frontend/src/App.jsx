import { Link, Navigate, Route, Routes } from 'react-router-dom'
import { Activity, ArrowLeft } from 'lucide-react'
import ProtectedRoute from './components/ProtectedRoute'
import AppLayout from './components/AppLayout'
import AdminLayout from './components/AdminLayout'
import AdminRoute from './components/AdminRoute'
import { Button, PageTitle } from './components/UI'
import LandingPage from './pages/LandingPage'
import { LoginPage, RegisterPage, ResetPasswordPage, UpdatePasswordPage } from './pages/AuthPages'
import { DashboardPage, DonatePage, DonorPage, DonationsPage, MatchesPage, ConnectionsPage, NotificationsPage, ProfilePage, RequestDetailsPage, RequestFormPage, RequestsPage } from './pages/UserPages'
import { AdminAuditLogPage, AdminDashboardPage, AdminDonorsPage, AdminRequestsPage } from './pages/AdminPages'

export default function App() {
  return <Routes>
    <Route path="/" element={<LandingPage />} />
    <Route path="/login" element={<LoginPage />} />
    <Route path="/register" element={<RegisterPage />} />
    <Route path="/reset-password" element={<ResetPasswordPage />} />
    <Route path="/update-password" element={<UpdatePasswordPage />} />
    <Route path="/admin" element={<ProtectedRoute><AdminRoute /></ProtectedRoute>}>
      <Route element={<AdminLayout />}>
        <Route index element={<Navigate to="/admin/overview" replace />} />
        <Route path="overview" element={<AdminDashboardPage />} />
        <Route path="donors" element={<AdminDonorsPage />} />
        <Route path="requests" element={<AdminRequestsPage />} />
        <Route path="flagged" element={<AdminRequestsPage flaggedOnly />} />
        <Route path="audit-log" element={<AdminAuditLogPage />} />
      </Route>
    </Route>
    <Route element={<ProtectedRoute><AppLayout /></ProtectedRoute>}>
      <Route path="/dashboard" element={<ProtectedRoute requiredRole="seeker"><DashboardPage /></ProtectedRoute>} />
      <Route path="/requests/new" element={<ProtectedRoute requiredRole="seeker"><RequestFormPage /></ProtectedRoute>} />
      <Route path="/requests" element={<ProtectedRoute requiredRole="seeker"><RequestsPage /></ProtectedRoute>} />
      <Route path="/requests/:requestId" element={<ProtectedRoute requiredRole="seeker"><RequestDetailsPage /></ProtectedRoute>} />
      <Route path="/donate" element={<ProtectedRoute requiredRole="seeker"><DonatePage /></ProtectedRoute>} />
      <Route path="/requests/:requestId/matches" element={<ProtectedRoute requiredRole="seeker"><MatchesPage /></ProtectedRoute>} />
      <Route path="/donor" element={<ProtectedRoute requiredRole="seeker"><DonorPage /></ProtectedRoute>} />
      <Route path="/donations" element={<ProtectedRoute requiredRole="seeker"><DonationsPage /></ProtectedRoute>} />
      <Route path="/connections" element={<ProtectedRoute requiredRole="seeker"><ConnectionsPage /></ProtectedRoute>} />
      <Route path="/notifications" element={<NotificationsPage />} />
      <Route path="/profile" element={<ProfilePage />} />
      <Route path="*" element={<NotFound />} />
    </Route>
    <Route path="*" element={<LandingPage />} />
  </Routes>
}

function NotFound() {
  return <div className="not-found"><PageTitle eyebrow="NOT FOUND" title="We can’t find that page." description="It may have moved or the link may be incorrect." /><div className="not-found-actions"><Link className="button button-outline" to="/dashboard"><ArrowLeft size={16} /> Back to dashboard</Link><Link className="button button-primary" to="/requests"><Activity size={16} /> My requests</Link></div></div>
}
