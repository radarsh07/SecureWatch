import { DoorOpen, Hammer, ScanSearch, SprayCan, Syringe, UserX } from 'lucide-react'
import { useState } from 'react'
import { Link } from 'react-router-dom'
import { useToast } from '../components/Toast.jsx'
import { Field, LoadError, Modal, Options, PageHeader, Severity, Skeleton } from '../components/ui.jsx'
import { api } from '../lib/api.js'
import { useAuth } from '../lib/auth.jsx'
import { label, plural, SEVERITIES } from '../lib/format.js'
import { useApi } from '../lib/useApi.js'

const SCENARIOS = [
  ['BRUTE_FORCE', 'Brute force', '8 failed logins for one account', Hammer],
  ['PASSWORD_SPRAYING', 'Password spraying', '6 accounts tried from one address', SprayCan],
  ['ACCOUNT_TAKEOVER', 'Account takeover', 'Failures, then a successful login', UserX],
  ['ENDPOINT_PROBE', 'Endpoint probing', '7 protected paths requested', DoorOpen],
  ['INJECTION', 'Injection', 'SQL injection and XSS payloads', Syringe],
]

export default function Detection() {
  const { isAdmin } = useAuth()
  const toast = useToast()
  const { data: rules, error, reload } = useApi('/detection/rules')
  const [editing, setEditing] = useState(null)
  const [busy, setBusy] = useState(false)
  const [result, setResult] = useState(null)

  const run = async (action) => {
    setBusy(true)
    try {
      await action()
    } catch (failure) {
      toast(failure.message, 'error')
    } finally {
      setBusy(false)
    }
  }
  const scan = () => run(async () => {
    const { newAlertIds } = await api.post('/detection/scan')
    toast(newAlertIds.length ? `${plural(newAlertIds.length, 'new alert')} found` : 'Scan finished. Nothing new found.')
  })
  const simulate = (scenario, name) => run(async () => setResult({ name, ...(await api.post('/detection/simulate', { scenario })) }))

  return (
    <>
      <PageHeader title="Detection" text="Rules check every new event as it arrives and raise an alert when a pattern matches.">
        {isAdmin && <button className="button" onClick={scan} disabled={busy}><ScanSearch size={16} /> Scan last 30 days</button>}
      </PageHeader>

      {isAdmin && (
        <section className="panel">
          <h2>Try it: simulate an attack</h2>
          <p className="panel-note">Adds realistic events from a made-up address. Nothing is sent over the network.</p>
          <div className="scenarios">
            {SCENARIOS.map(([key, name, text, Icon]) => (
              <button key={key} onClick={() => simulate(key, name)} disabled={busy}>
                <Icon size={20} aria-hidden="true" /><strong>{name}</strong><span>{text}</span>
              </button>
            ))}
          </div>
          {result && (
            <p className="sim-result" role="status">
              {result.name}: {plural(result.events, 'event')} added from <Link className="mono" to={`/ip/${result.sourceIp}`}>{result.sourceIp}</Link>.{' '}
              {result.newAlertIds.length ? <>Raised {result.newAlertIds.map((id, i) => (
                <span key={id}>{i > 0 && ', '}<Link to={`/alerts/${id}`}>alert {id}</Link></span>
              ))}.</> : 'No new alert was raised. The matching rule may be off, or its alert is already open.'}
            </p>
          )}
        </section>
      )}

      <section className="panel flush">
        <div className="panel-head padded"><h2>Rules</h2>{!isAdmin && <span className="quiet">Only admins can change rules</span>}</div>
        {!rules ? (error ? <LoadError error={error} onRetry={reload} /> : <Skeleton rows={8} />) : (
          <div className="table-wrap">
            <table>
              <thead><tr><th>Rule</th><th>Fires at</th><th>Alert severity</th><th>MITRE ATT&amp;CK</th><th>State</th>{isAdmin && <th><span className="sr-only">Edit</span></th>}</tr></thead>
              <tbody>
                {rules.map((r) => (
                  <tr key={r.code} className={r.enabled ? undefined : 'is-off'}>
                    <td className="rule-cell"><strong>{r.title}</strong><small>{r.description}</small></td>
                    <td className="nowrap">{r.threshold} {r.code === 'PASSWORD_SPRAYING' ? 'accounts' : r.code === 'LOGIN_AFTER_FAILURES' ? 'failures' : 'events'} in {r.windowMinutes} min</td>
                    <td><Severity value={r.severity} /></td>
                    <td className="nowrap"><span className="mono">{r.mitreId}</span></td>
                    <td>{r.enabled ? 'On' : 'Off'}</td>
                    {isAdmin && <td><button className="button small" onClick={() => setEditing(r)} aria-label={`Edit ${r.title}`}>Edit</button></td>}
                  </tr>
                ))}
              </tbody>
            </table>
          </div>
        )}
      </section>
      {editing && <EditRule rule={editing} onClose={() => setEditing(null)} onSaved={reload} />}
    </>
  )
}

function EditRule({ rule, onClose, onSaved }) {
  const toast = useToast()
  const [error, setError] = useState(null)
  const [busy, setBusy] = useState(false)

  const submit = async (e) => {
    e.preventDefault()
    const form = new FormData(e.currentTarget)
    setBusy(true)
    try {
      await api.put(`/detection/rules/${rule.code}`, {
        threshold: Number(form.get('threshold')), windowMinutes: Number(form.get('windowMinutes')),
        severity: form.get('severity'), enabled: form.get('enabled') === 'on',
      })
      toast(`${rule.title} updated`)
      onSaved()
      onClose()
    } catch (failure) {
      setError(failure)
      setBusy(false)
    }
  }

  return (
    <Modal title={rule.title} onClose={onClose}>
      <p>{rule.description} Watches: {rule.eventTypes.map(label).join(', ')}.</p>
      <form className="form" onSubmit={submit}>
        <div className="form-row">
          <Field label="Threshold" error={error?.fields.threshold}>
            <input name="threshold" type="number" min={2} max={1000} defaultValue={rule.threshold} required />
          </Field>
          <Field label="Window (minutes)" error={error?.fields.windowMinutes}>
            <input name="windowMinutes" type="number" min={1} max={1440} defaultValue={rule.windowMinutes} required />
          </Field>
        </div>
        <Field label="Alert severity">
          <select name="severity" defaultValue={rule.severity}><Options values={SEVERITIES} /></select>
        </Field>
        <label className="check"><input name="enabled" type="checkbox" defaultChecked={rule.enabled} /> Rule is on</label>
        {error && <p className="form-error" role="alert">{error.message}</p>}
        <div className="form-actions">
          <button type="button" className="button" onClick={onClose}>Cancel</button>
          <button className="button primary" disabled={busy}>Save rule</button>
        </div>
      </form>
    </Modal>
  )
}
