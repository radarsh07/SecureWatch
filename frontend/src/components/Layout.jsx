import {
  BellRing, KeyRound, LayoutDashboard, List, LogOut, Menu, Moon, Radar, ScrollText, Sun, Users, X,
} from 'lucide-react'
import { useEffect, useRef, useState } from 'react'
import { Link, NavLink, Outlet, useLocation } from 'react-router-dom'
import { useAuth } from '../lib/auth.jsx'
import { label, plural } from '../lib/format.js'
import { useApi } from '../lib/useApi.js'
import Logo from './Logo.jsx'
import PasswordModal from './PasswordModal.jsx'
import { useToast } from './Toast.jsx'

function useTheme() {
  const [theme, setTheme] = useState(document.documentElement.dataset.theme)
  const toggle = () => {
    const next = theme === 'dark' ? 'light' : 'dark'
    document.documentElement.dataset.theme = next
    try {
      localStorage.setItem('securewatch-theme', next)
    } catch {
      /* storage is blocked: the choice lasts until reload */
    }
    setTheme(next)
  }
  return [theme, toggle]
}

export default function Layout() {
  const { user, isAdmin, logout } = useAuth()
  const toast = useToast()
  const location = useLocation()
  const [theme, toggleTheme] = useTheme()
  const [menuOpen, setMenuOpen] = useState(false)
  const [changingPassword, setChangingPassword] = useState(false)
  const { data: open } = useApi('/alerts?status=OPEN&size=1', { poll: 15000 })
  const openCount = open?.total ?? 0

  // Tell the user when something new comes in, whichever page they are on.
  const known = useRef(null)
  useEffect(() => {
    if (!open) return
    if (known.current !== null && open.total > known.current) {
      toast(`${plural(open.total - known.current, 'new alert')} raised`, 'error')
    }
    known.current = open.total
  }, [open, toast])

  useEffect(() => {
    setMenuOpen(false)
    window.scrollTo(0, 0)
  }, [location.pathname])

  const signOut = () => logout().catch((e) => toast(e.message, 'error'))

  const links = [
    { to: '/', text: 'Dashboard', icon: LayoutDashboard, end: true },
    { to: '/events', text: 'Events', icon: List },
    { to: '/alerts', text: 'Alerts', icon: BellRing, count: openCount },
    { to: '/detection', text: 'Detection', icon: Radar },
    ...(isAdmin
      ? [{ to: '/audit', text: 'Audit trail', icon: ScrollText }, { to: '/users', text: 'Users', icon: Users }]
      : []),
  ]

  return (
    <div className="shell">
      <a className="skip-link" href="#main">Skip to content</a>
      <aside className={menuOpen ? 'sidebar is-open' : 'sidebar'}>
        <div className="sidebar-top">
          <Link to="/" className="brand"><Logo /> SecureWatch</Link>
          <button className="icon-button menu-button" onClick={() => setMenuOpen((o) => !o)}
            aria-expanded={menuOpen} aria-label="Menu">{menuOpen ? <X size={20} /> : <Menu size={20} />}</button>
        </div>
        <div className="sidebar-content">
          <nav aria-label="Main">
            {links.map(({ to, text, icon: Icon, count, end }) => (
              <NavLink key={to} to={to} end={end}>
                <Icon size={18} aria-hidden="true" />
                {text}
                {count > 0 && <span className="nav-count" title={`${count} open`}>{count}</span>}
              </NavLink>
            ))}
          </nav>
          <div className="account">
            <div className="account-who">
              <span className="avatar" aria-hidden="true">{user.fullName.split(' ').map((w) => w[0]).slice(0, 2).join('')}</span>
              <div className="account-name">
                <strong>{user.fullName}</strong>
                <span>{label(user.role)}</span>
              </div>
            </div>
            <div className="account-actions">
              <button className="icon-button" onClick={toggleTheme}
                aria-label={`Use ${theme === 'dark' ? 'light' : 'dark'} theme`}
                title={`Use ${theme === 'dark' ? 'light' : 'dark'} theme`}>
                {theme === 'dark' ? <Sun size={18} /> : <Moon size={18} />}
              </button>
              <button className="icon-button" onClick={() => setChangingPassword(true)} aria-label="Change password"
                title="Change password"><KeyRound size={18} /></button>
              <button className="icon-button" onClick={signOut} aria-label="Sign out" title="Sign out">
                <LogOut size={18} />
              </button>
            </div>
          </div>
        </div>
      </aside>
      <main id="main" tabIndex={-1}><div className="page" key={location.pathname}><Outlet /></div></main>
      {changingPassword && <PasswordModal onClose={() => setChangingPassword(false)} />}
    </div>
  )
}
