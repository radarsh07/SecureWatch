import { Download, Plus, Upload, X } from 'lucide-react'
import { useCallback, useRef, useState } from 'react'
import EventDrawer from '../components/EventDrawer.jsx'
import EventTable from '../components/EventTable.jsx'
import { useToast } from '../components/Toast.jsx'
import {
  Empty, Field, FilterSelect, LoadError, Modal, Options, PageHeader, Pagination, SearchBox, Skeleton,
} from '../components/ui.jsx'
import { api, query } from '../lib/api.js'
import { useAuth } from '../lib/auth.jsx'
import { EVENT_STATUSES, EVENT_TYPES, formatDateTime, plural, SEVERITIES } from '../lib/format.js'
import { useApi } from '../lib/useApi.js'
import { useFilters } from '../lib/useFilters.js'

export default function Events() {
  const { isAdmin } = useAuth()
  const toast = useToast()
  const filters = useFilters()
  const { get, setFilters } = filters
  const [selected, setSelected] = useState(null)
  const [adding, setAdding] = useState(false)
  const [importResult, setImportResult] = useState(null)
  const [importing, setImporting] = useState(false)
  const fileInput = useRef(null)

  const active = {
    q: get('q'), severity: get('severity'), type: get('type'), status: get('status'), ip: get('ip'),
    from: get('from'), to: get('to'),
  }
  const sort = get('sort') || 'eventTime'
  const dir = get('dir') || 'desc'
  const { data, error, stale, reload } = useApi('/events' + query({ ...active, sort, dir, page: filters.page || null }), { poll: 30000 })
  const hasFilters = Object.values(active).some(Boolean)
  const onSearch = useCallback((q) => setFilters({ q }), [setFilters])

  const importFile = async (e) => {
    const file = e.target.files[0]
    e.target.value = ''
    if (!file) return
    const body = new FormData()
    body.append('file', file)
    setImporting(true)
    try {
      setImportResult(await api.post('/events/import', body))
      reload()
    } catch (failure) {
      toast(failure.message, 'error')
    } finally {
      setImporting(false)
    }
  }

  return (
    <>
      <PageHeader title="Events" text="Everything your systems reported. Select an event to review it.">
        <a className="button" href={'/api/events/export' + query(active)} download><Download size={16} /> Export CSV</a>
        {isAdmin && (
          <>
            <button className="button" onClick={() => fileInput.current.click()} disabled={importing}>
              <Upload size={16} /> {importing ? 'Importing…' : 'Import CSV'}
            </button>
            <input ref={fileInput} type="file" accept=".csv,text/csv" hidden onChange={importFile} />
          </>
        )}
        <button className="button primary" onClick={() => setAdding(true)}><Plus size={16} /> Add event</button>
      </PageHeader>

      <div className="filters">
        <SearchBox value={active.q} onChange={onSearch} placeholder="Search description, IP, account or endpoint" />
        <FilterSelect name="Severity" value={active.severity} options={SEVERITIES} onChange={(severity) => setFilters({ severity })} />
        <FilterSelect name="Type" value={active.type} options={EVENT_TYPES} onChange={(type) => setFilters({ type })} />
        <FilterSelect name="Status" value={active.status} options={EVENT_STATUSES} onChange={(status) => setFilters({ status })} />
        {active.ip && <button className="chip" onClick={() => setFilters({ ip: '' })}>IP {active.ip} <X size={14} /></button>}
        {(active.from || active.to) && (
          <button className="chip" onClick={() => setFilters({ from: '', to: '' })}>
            {active.from ? formatDateTime(active.from) : 'Start'} to {active.to ? formatDateTime(active.to) : 'now'} <X size={14} />
          </button>
        )}
        {hasFilters && <button className="link-button" onClick={filters.clear}>Clear all</button>}
      </div>

      <section className={stale ? 'panel flush is-stale' : 'panel flush'}>
        {!data ? (error ? <LoadError error={error} onRetry={reload} /> : <Skeleton rows={12} />)
          : data.items.length === 0 ? <Empty title="No matching events" text="Try a different search or remove a filter." />
            : (
              <>
                <EventTable events={data.items} onSelect={setSelected} sort={sort} dir={dir}
                  onSort={(key, direction) => setFilters({ sort: key, dir: direction })} />
                <Pagination page={data} onPage={(page) => setFilters({ page })} />
              </>
            )}
      </section>

      {selected && <EventDrawer event={selected} onClose={() => setSelected(null)} onSaved={reload} />}
      {adding && <AddEvent onClose={() => setAdding(false)} onAdded={reload} />}
      {importResult && (
        <Modal title="Import finished" onClose={() => setImportResult(null)}>
          <p>{plural(importResult.imported, 'event')} imported and {plural(importResult.newAlertIds.length, 'new alert')} raised.</p>
          {importResult.errors.length > 0 && (
            <>
              <p>These rows were skipped:</p>
              <ul className="plain-list">{importResult.errors.map((text) => <li key={text}>{text}</li>)}</ul>
            </>
          )}
          <div className="form-actions"><button className="button primary" onClick={() => setImportResult(null)}>Done</button></div>
        </Modal>
      )}
    </>
  )
}

function AddEvent({ onClose, onAdded }) {
  const toast = useToast()
  const [error, setError] = useState(null)
  const [busy, setBusy] = useState(false)

  const submit = async (e) => {
    e.preventDefault()
    const form = Object.fromEntries(new FormData(e.currentTarget))
    setBusy(true)
    try {
      const { event, newAlertIds } = await api.post('/events', {
        ...form, eventTime: form.eventTime ? new Date(form.eventTime).toISOString() : null,
      })
      toast(`Event ${event.id} added${newAlertIds.length ? `, ${plural(newAlertIds.length, 'alert')} raised` : ''}`)
      onAdded()
      onClose()
    } catch (failure) {
      setError(failure)
      setBusy(false)
    }
  }

  const fields = error?.fields || {}
  return (
    <Modal title="Add event" onClose={onClose}>
      <form className="form" onSubmit={submit}>
        <div className="form-row">
          <Field label="Source IP" error={fields.sourceIp}>
            <input name="sourceIp" className="mono" placeholder="203.0.113.10" required maxLength={45} />
          </Field>
          <Field label="Event time" error={fields.eventTime} hint="Leave empty for now.">
            <input name="eventTime" type="datetime-local" step="1" />
          </Field>
        </div>
        <div className="form-row">
          <Field label="Type" error={fields.eventType}>
            <select name="eventType"><Options values={EVENT_TYPES} /></select>
          </Field>
          <Field label="Severity" error={fields.severity}>
            <select name="severity" defaultValue="MEDIUM"><Options values={SEVERITIES} /></select>
          </Field>
        </div>
        <div className="form-row">
          <Field label="Account (optional)" error={fields.username}><input name="username" maxLength={100} /></Field>
          <Field label="Endpoint (optional)" error={fields.endpoint}><input name="endpoint" placeholder="/login" maxLength={255} /></Field>
        </div>
        <Field label="Description" error={fields.description}>
          <textarea name="description" rows={3} required maxLength={500} />
        </Field>
        {error && <p className="form-error" role="alert">{error.message}</p>}
        <div className="form-actions">
          <button type="button" className="button" onClick={onClose}>Cancel</button>
          <button className="button primary" disabled={busy}>Add event</button>
        </div>
      </form>
    </Modal>
  )
}
