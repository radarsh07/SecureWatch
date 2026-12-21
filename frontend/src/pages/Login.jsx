import { useEffect, useState } from 'react'
import Logo from '../components/Logo.jsx'
import { Field } from '../components/ui.jsx'
import { useAuth } from '../lib/auth.jsx'

const SHOW_DEMO = import.meta.env.VITE_SHOW_DEMO_LOGINS !== 'false'
const DEMO = [
  { name: 'Admin', username: 'admin', password: 'Admin@12345' },
  { name: 'Security analyst', username: 'analyst', password: 'Analyst@12345' },
]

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
    <div className="login">
      <section className="login-intro">
        <div className="brand"><Logo size={34} /> SecureWatch</div>
        <div>
          <h1>See the attack while it is still an attempt.</h1>
          <p>Review security events, let the detection rules find the suspicious ones, and follow every alert to a decision.</p>
        </div>
        <svg className="login-dial" viewBox="0 0 400 400" aria-hidden="true">
          {[60, 110, 160, 195].map((r) => <circle key={r} cx="200" cy="200" r={r} />)}
          <path d="M200 200 338 62" />
          <circle className="dot hot" cx="292" cy="139" r="7" />
          <circle className="dot" cx="118" cy="126" r="5" />
          <circle className="dot" cx="246" cy="300" r="5" />
          <circle className="dot" cx="80" cy="240" r="4" />
        </svg>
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
