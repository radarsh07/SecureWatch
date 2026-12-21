import { useCallback } from 'react'
import { useNavigate } from 'react-router-dom'
import {
  Empty, FilterSelect, LoadError, PageHeader, Pagination, SearchBox, Skeleton,
} from '../components/ui.jsx'
import AlertList from '../components/AlertList.jsx'
import { query } from '../lib/api.js'
import { ALERT_STATUSES, label, SEVERITIES } from '../lib/format.js'
import { useApi } from '../lib/useApi.js'
import { useFilters } from '../lib/useFilters.js'

const VIEWS = [['', 'Active'], ...ALERT_STATUSES.map((s) => [s, label(s)]), ['ALL', 'All']]
const STATUS_FOR_VIEW = { '': 'OPEN,INVESTIGATING', ALL: '' }

export default function Alerts() {
  const navigate = useNavigate()
  const { get, page, setFilters } = useFilters()
  const view = get('view')
  const q = get('q')
  const severity = get('severity')
  const mine = get('mine')
  const { data, error, stale, reload } = useApi(
    '/alerts' + query({ status: STATUS_FOR_VIEW[view] ?? view, severity, q, mine, page: page || null }), { poll: 15000 })
  const onSearch = useCallback((text) => setFilters({ q: text }), [setFilters])

  return (
    <>
      <PageHeader title="Alerts" text="Suspicious patterns found by the detection rules, most severe first." />
      <div className="filters">
        <div className="segmented" role="group" aria-label="Alert status">
          {VIEWS.map(([key, text]) => (
            <button key={text} aria-pressed={view === key} onClick={() => setFilters({ view: key })}>{text}</button>
          ))}
        </div>
        <SearchBox value={q} onChange={onSearch} placeholder="Search title or IP" />
        <FilterSelect name="Severity" value={severity} options={SEVERITIES} onChange={(s) => setFilters({ severity: s })} />
        <label className="check">
          <input type="checkbox" checked={mine === 'true'} onChange={(e) => setFilters({ mine: e.target.checked ? 'true' : '' })} />
          Assigned to me
        </label>
      </div>
      <section className={stale ? 'panel flush is-stale' : 'panel flush'}>
        {!data ? (error ? <LoadError error={error} onRetry={reload} /> : <Skeleton rows={8} />)
          : data.items.length === 0 ? <Empty title="No alerts here" text="Nothing matches this view. Try another status or remove a filter." />
            : (
              <>
                <AlertList alerts={data.items} onOpen={(id) => navigate(`/alerts/${id}`)} />
                <Pagination page={data} onPage={(p) => setFilters({ page: p })} />
              </>
            )}
      </section>
    </>
  )
}
