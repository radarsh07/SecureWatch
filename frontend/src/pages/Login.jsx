import { useEffect, useState } from 'react'
import Logo from '../components/Logo.jsx'
import Radar from '../components/Radar.jsx'
import { Field } from '../components/ui.jsx'
import { useAuth } from '../lib/auth.jsx'

const SHOW_DEMO = import.meta.env.VITE_SHOW_DEMO_LOGINS !== 'false'
const DEMO = [
  { name: 'Admin', username: 'admin', password: 'Admin@12345' },
  { name: 'Security analyst', username: 'analyst', password: 'Analyst@12345' },
]

/** What the detection rules look for, shown as contacts on the radar. */
const THREATS = [
  ['Brute-force login', 'HIGH', 34, 0.7],
  ['Password spraying', 'CRITICAL', 76, 0.42],
  ['Port scan', 'MEDIUM', 144, 0.72],
  ['Injection attack', 'CRITICAL', 340, 0.36],
  ['Bulk data export', 'MEDIUM', 107, 0.6],
  ['Rate-limit abuse', 'LOW', 312, 0.7],
].map(([name, severity, angle, radius]) => ({ key: name, name, severity, angle, radius }))

export default function Login() {
  const { login, expired } = useAuth()
  const [username, setUsername] = useState('')
  const [password, setPassword] = useState('')
  const [error, setError] = useState(null)
  const [busy, setBusy] = useState(false)

  useEffect(() => {
    document.title = 'Sign in · SecureWatch'
  }, [])

  const submit = async (e) => {
    e.preventDefault()
    setBusy(true)
    setError(null)
    try {
      await login(username, password)
    } catch (failure) {
      setError(failure.message)
      setBusy(false)
    }
  }

  return (
    <div className="login on-dark">
      <div className="login-radar" aria-hidden="true"><Radar blips={THREATS} /></div>
      <section className="login-intro">
        <div className="brand"><Logo size={34} /> SecureWatch</div>
        <div>
          <h1>See the attack while it is still an attempt.</h1>
          <p>Review security events, let the detection rules find the suspicious ones, and follow every alert to a decision.</p>
        </div>
      </section>
      <main className="login-form">
        <form className="form" onSubmit={submit}>
          <h2>Sign in</h2>
          {expired && !error && <p className="form-note" role="status">Your session ended. Sign in again to continue.</p>}
          <Field label="Username">
            <input value={username} onChange={(e) => setUsername(e.target.value)} autoComplete="username"
              autoCapitalize="none" spellCheck={false} maxLength={50} required autoFocus />
          </Field>
          <Field label="Password">
            <input type="password" value={password} onChange={(e) => setPassword(e.target.value)}
              autoComplete="current-password" maxLength={200} required />
          </Field>
          {error && <p className="form-error" role="alert">{error}</p>}
          <button className="button primary wide" disabled={busy}>{busy ? 'Signing in…' : 'Sign in'}</button>
          {SHOW_DEMO && (
            <div className="demo-logins">
              <span>Fill in a demo account:</span>
              {DEMO.map((d) => (
                <button key={d.username} type="button" className="button"
                  onClick={() => { setUsername(d.username); setPassword(d.password); setError(null) }}>{d.name}</button>
              ))}
            </div>
          )}
        </form>
      </main>
    </div>
  )
}
