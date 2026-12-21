import { ArrowLeft, ExternalLink } from 'lucide-react'
import { useState } from 'react'
import { Link, useParams } from 'react-router-dom'
import EventDrawer from '../components/EventDrawer.jsx'
import EventTable from '../components/EventTable.jsx'
import { useToast } from '../components/Toast.jsx'
import { Field, Ip, LoadError, Modal, PageHeader, Severity, Skeleton, Status, Time } from '../components/ui.jsx'
import { api } from '../lib/api.js'
import { useAuth } from '../lib/auth.jsx'
import { formatDateTime, plural } from '../lib/format.js'
import { useApi } from '../lib/useApi.js'

/** What can be done next, by current status. The first one is the main button. */
const NEXT = {
  OPEN: [['INVESTIGATING', 'Start investigating'], ['RESOLVED', 'Resolve'], ['FALSE_POSITIVE', 'Mark as false positive']],
  INVESTIGATING: [['RESOLVED', 'Resolve'], ['FALSE_POSITIVE', 'Mark as false positive'], ['OPEN', 'Back to open']],
  RESOLVED: [['INVESTIGATING', 'Reopen']],
  FALSE_POSITIVE: [['INVESTIGATING', 'Reopen']],
}

export default function AlertDetail() {
  const { id } = useParams()
  const { user } = useAuth()
  const toast = useToast()
  const { data, error, stale, reload, setData } = useApi(`/alerts/${encodeURIComponent(id)}`)
  const { data: people } = useApi('/users/assignees')
  const [closing, setClosing] = useState(null)
  const [selected, setSelected] = useState(null)
  const [note, setNote] = useState('')
  const [busy, setBusy] = useState(false)

  if (!data || stale) return error && !stale ? <LoadError error={error} onRetry={reload} /> : <Skeleton rows={10} />
  const { alert, events, notes, history } = data

  /** Runs a change, shows the updated alert, and says whether it worked. */
  const run = async (action, message) => {
    setBusy(true)
    try {
      setData(await action())
      toast(message)
      return true
    } catch (failure) {
      toast(failure.message, 'error')
      return false
    } finally {
      setBusy(false)
    }
  }
  const changeStatus = (status, text) => {
    if (status === 'RESOLVED' || status === 'FALSE_POSITIVE') setClosing({ status, text })
    else run(() => api.put(`/alerts/${id}/status`, { status }), 'Alert status updated')
  }
  const addNote = async (e) => {
    e.preventDefault()
    if (await run(() => api.post(`/alerts/${id}/notes`, { body: note }), 'Note added')) setNote('')
  }

  const activity = [
    ...notes.map((n) => ({ key: `n${n.id}`, at: n.createdAt, who: n.author, text: n.body, isNote: true })),
    ...history.filter((h) => h.action !== 'ALERT_NOTE_ADDED').map((h) => ({
      key: `h${h.id}`, at: h.createdAt, who: h.actor,
      text: h.action === 'ALERT_CREATED' ? 'Alert raised by detection'
        : h.details.replaceAll('_', ' ').replace(/[A-Z]{2,}(?: [A-Z]{2,})*/g, (w) => w[0] + w.slice(1).toLowerCase()),
    })),
  ].sort((a, b) => new Date(a.at) - new Date(b.at))

  return (
    <>
      <Link className="back" to="/alerts"><ArrowLeft size={15} /> Alerts</Link>
      <PageHeader title={alert.title}>
        {NEXT[alert.status].map(([status, text], i) => (
          <button key={status} className={i === 0 ? 'button primary' : 'button'} disabled={busy}
            onClick={() => changeStatus(status, text)}>{text}</button>
        ))}
      </PageHeader>

      <div className="detail">
        <div className="detail-main">
          <section className="panel">
            <div className="tags"><Severity value={alert.severity} /><Status value={alert.status} /></div>
            <p className="lead">{alert.description}</p>
          </section>
          <section className="panel flush">
            <div className="panel-head padded">
              <h2>Evidence</h2>
              <span className="quiet">{events.length < alert.eventCount
                ? `Latest ${events.length} of ${alert.eventCount} events` : plural(alert.eventCount, 'event')}</span>
            </div>
            <EventTable events={events} onSelect={setSelected} hideIp />
          </section>
        </div>

        <aside className="detail-side">
          <section className="panel">
            <h2>Details</h2>
            <dl className="facts">
              <dt>Source IP</dt><dd><Ip value={alert.sourceIp} /></dd>
              <dt>First seen</dt><dd><Time value={alert.firstSeen} /></dd>
              <dt>Last seen</dt><dd><Time value={alert.lastSeen} /></dd>
              <dt>Technique</dt>
              <dd>
                <a href={`https://attack.mitre.org/techniques/${alert.mitreId.replace('.', '/')}/`} target="_blank" rel="noreferrer">
                  {alert.mitreId} {alert.mitreName} <ExternalLink size={12} aria-label="(opens MITRE ATT&CK)" />
                </a>
              </dd>
            </dl>
            <Field label="Assigned to">
              <select value={alert.assignee?.id ?? ''} disabled={busy || !people}
                onChange={(e) => run(() => api.put(`/alerts/${id}/assignee`, { userId: e.target.value ? Number(e.target.value) : null }), 'Assignment updated')}>
                <option value="">Nobody</option>
                {people?.map((p) => <option key={p.id} value={p.id}>{p.fullName}{p.id === user.id ? ' (you)' : ''}</option>)}
              </select>
            </Field>
          </section>
          <section className="panel">
            <h2>Activity</h2>
            <ol className="activity">
              {activity.map((a) => (
                <li key={a.key} className={a.isNote ? 'is-note' : undefined}>
                  <p>{a.text}</p>
                  <small>{a.who}, {formatDateTime(a.at)}</small>
                </li>
              ))}
            </ol>
            <form className="form" onSubmit={addNote}>
              <Field label="Add a note">
                <textarea rows={3} value={note} maxLength={1000} onChange={(e) => setNote(e.target.value)} />
              </Field>
              <button className="button" disabled={busy || !note.trim()}>Add note</button>
            </form>
          </section>
        </aside>
      </div>

      {closing && (
        <CloseAlert title={closing.text} busy={busy} onClose={() => setClosing(null)}
          onSubmit={async (text) => {
            const ok = await run(() => api.put(`/alerts/${id}/status`, { status: closing.status, note: text }), 'Alert closed')
            if (ok) setClosing(null)
          }} />
      )}
      {selected && <EventDrawer event={selected} onClose={() => setSelected(null)} onSaved={reload} />}
    </>
  )
}

function CloseAlert({ title, busy, onClose, onSubmit }) {
  const [text, setText] = useState('')
  return (
    <Modal title={title} onClose={onClose}>
      <form className="form" onSubmit={(e) => { e.preventDefault(); onSubmit(text) }}>
        <Field label="Why is this alert being closed?" hint="Saved with the alert, so the next person understands the decision.">
          <textarea rows={4} maxLength={1000} required value={text} onChange={(e) => setText(e.target.value)} />
        </Field>
        <div className="form-actions">
          <button type="button" className="button" onClick={onClose}>Cancel</button>
          <button className="button primary" disabled={busy || !text.trim()}>{title}</button>
        </div>
      </form>
    </Modal>
  )
}
