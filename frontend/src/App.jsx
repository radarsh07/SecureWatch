import { Navigate, Route, Routes } from 'react-router-dom'
import Layout from './components/Layout.jsx'
import { Empty } from './components/ui.jsx'
import { useAuth } from './lib/auth.jsx'
import AlertDetail from './pages/AlertDetail.jsx'
import Alerts from './pages/Alerts.jsx'
import Audit from './pages/Audit.jsx'
import Dashboard from './pages/Dashboard.jsx'
import Detection from './pages/Detection.jsx'
import Events from './pages/Events.jsx'
import IpProfile from './pages/IpProfile.jsx'
import Login from './pages/Login.jsx'
import Users from './pages/Users.jsx'

function AdminOnly({ children }) {
  const { isAdmin } = useAuth()
  return isAdmin ? children : <Empty title="Admins only" text="Your role does not have access to this page." />
}

export default function App() {
  const { user, loading } = useAuth()
  if (loading) return <div className="boot" role="status">Loading SecureWatch…</div>
  if (!user) return <Login />
  return (
    <Routes>
      <Route element={<Layout />}>
        <Route index element={<Dashboard />} />
        <Route path="events" element={<Events />} />
        <Route path="alerts" element={<Alerts />} />
        <Route path="alerts/:id" element={<AlertDetail />} />
        <Route path="ip/:ip" element={<IpProfile />} />
        <Route path="detection" element={<Detection />} />
        <Route path="audit" element={<AdminOnly><Audit /></AdminOnly>} />
        <Route path="users" element={<AdminOnly><Users /></AdminOnly>} />
        <Route path="login" element={<Navigate to="/" replace />} />
        <Route path="*" element={<Empty title="Page not found" text="Check the address, or pick a page from the menu." />} />
      </Route>
    </Routes>
  )
}
