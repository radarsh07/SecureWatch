import { useState } from 'react'
import { api } from '../lib/api.js'
import { EVENT_STATUSES, label, SEVERITIES } from '../lib/format.js'
import { useToast } from './Toast.jsx'
import { Field, Ip, Modal, Options, Time } from './ui.jsx'

export default function EventDrawer({ event, onClose, onSaved }) {
  const toast = useToast()
  const [form, setForm] = useState({ severity: event.severity, status: event.status, notes: event.notes || '' })
  const [error, setError] = useState(null)
  const [busy, setBusy] = useState(false)
  const set = (key) => (e) => setForm({ ...form, [key]: e.target.value })
  const changed = form.severity !== event.severity || form.status !== event.status || form.notes !== (event.notes || '')

  const save = async (e) => {
    e.preventDefault()
    setBusy(true)
    try {
      onSaved(await api.patch(`/events/${event.id}`, { ...form, version: event.version }))
      toast(`Event ${event.id} updated`)
      onClose()
    } catch (failure) {
      setError(failure)
      setBusy(false)
    }
  }

  return (
    <Modal side title={`Event ${event.id}`} onClose={onClose}>
      <p className="event-description">{event.description}</p>
      <dl className="facts">
        <dt>Time</dt><dd><Time value={event.eventTime} /></dd>
        <dt>Source IP</dt><dd><Ip value={event.sourceIp} /></dd>
        <dt>Type</dt><dd>{label(event.eventType)}</dd>
        {event.username && <><dt>Account</dt><dd className="mono">{event.username}</dd></>}
        {event.endpoint && <><dt>Endpoint</dt><dd className="mono">{event.endpoint}</dd></>}
      </dl>
      <form className="form" onSubmit={save}>
        <div className="form-row">
          <Field label="Severity">
            <select value={form.severity} onChange={set('severity')}><Options values={SEVERITIES} /></select>
          </Field>
          <Field label="Status">
            <select value={form.status} onChange={set('status')}><Options values={EVENT_STATUSES} /></select>
          </Field>
        </div>
        <Field label="Notes" error={error?.fields.notes}>
          <textarea rows={4} maxLength={1000} value={form.notes} onChange={set('notes')}
            placeholder="What did you check, and what did you find?" />
        </Field>
        {error && <p className="form-error" role="alert">{error.message}</p>}
        <div className="form-actions">
          <button type="button" className="button" onClick={onClose}>Cancel</button>
          <button className="button primary" disabled={busy || !changed}>Save changes</button>
        </div>
      </form>
    </Modal>
  )
}
