import { ShieldCheck, ShieldX } from 'lucide-react'
import { useCallback, useState } from 'react'
import { useToast } from '../components/Toast.jsx'
import { Empty, FilterSelect, LoadError, PageHeader, Pagination, SearchBox, Skeleton, Time } from '../components/ui.jsx'
import { api, query } from '../lib/api.js'
import { formatNumber, label } from '../lib/format.js'
import { useApi } from '../lib/useApi.js'
import { useFilters } from '../lib/useFilters.js'

const ACTIONS = [
  'LOGIN_SUCCESS', 'LOGIN_FAILED', 'LOGIN_BLOCKED', 'LOGOUT', 'PASSWORD_CHANGED', 'ACCESS_DENIED',
  'EVENT_CREATED', 'EVENT_UPDATED', 'EVENTS_IMPORTED', 'EVENTS_EXPORTED',
  'ALERT_CREATED', 'ALERT_STATUS_CHANGED', 'ALERT_ASSIGNED', 'ALERT_NOTE_ADDED',
  'RULE_UPDATED', 'DETECTION_RUN', 'ATTACK_SIMULATED', 'USER_CREATED', 'USER_UPDATED', 'USER_PASSWORD_RESET',
]

export default function Audit() {
  const toast = useToast()
  const { get, page, setFilters } = useFilters()
  const [integrity, setIntegrity] = useState(null)
  const [checking, setChecking] = useState(false)
  const q = get('q')
  const action = get('action')
  const { data, error, stale, reload } = useApi('/audit' + query({ q, action, page: page || null }), { poll: 30000 })
  const onSearch = useCallback((text) => setFilters({ q: text }), [setFilters])

  const verify = async () => {
    setChecking(true)
    try {
      setIntegrity(await api.get('/audit/integrity'))
    } catch (failure) {
      toast(failure.message, 'error')
    } finally {
      setChecking(false)
    }
  }

  return (
    <>
      <PageHeader title="Audit trail" text="Who did what, and when. Entries cannot be edited or deleted here.">
        <button className="button" onClick={verify} disabled={checking}><ShieldCheck size={16} /> {checking ? 'Checking…' : 'Verify integrity'}</button>
      </PageHeader>
      {integrity && (
        <p className={integrity.intact ? 'banner good' : 'banner bad'} role="status">
          {integrity.intact ? <ShieldCheck size={18} /> : <ShieldX size={18} />}
          {integrity.intact
            ? `All ${formatNumber(integrity.checked)} entries are intact. Each one matches the hash chain.`
            : `The trail was changed outside SecureWatch. The first problem is at entry ${integrity.brokenAtId}.`}
        </p>
      )}
      <div className="filters">
        <SearchBox value={q} onChange={onSearch} placeholder="Search user, details or IP" />
        <FilterSelect name="Action" value={action} options={ACTIONS} onChange={(a) => setFilters({ action: a })} />
      </div>
      <section className={stale ? 'panel flush is-stale' : 'panel flush'}>
        {!data ? (error ? <LoadError error={error} onRetry={reload} /> : <Skeleton rows={12} />)
          : data.items.length === 0 ? <Empty title="No matching entries" text="Try a different search or action." />
            : (
              <>
                <div className="table-wrap">
                  <table>
                    <thead><tr><th>Time</th><th>User</th><th>Action</th><th>Details</th><th>IP address</th><th>Hash</th></tr></thead>
                    <tbody>
                      {data.items.map((a) => (
                        <tr key={a.id}>
                          <td className="nowrap"><Time value={a.createdAt} /></td>
                          <td className="mono">{a.actor}</td>
                          <td className={a.success ? 'nowrap' : 'nowrap failed'}>{label(a.action)}</td>
                          <td className="description">{a.targetId && <span className="quiet">{label(a.targetType)} {a.targetType === 'RULE' ? '' : a.targetId} </span>}{a.details}</td>
                          <td className="mono">{a.ipAddress || <span className="quiet">Internal</span>}</td>
                          <td className="mono quiet" title={a.hash}>{a.hash.slice(0, 8)}</td>
                        </tr>
                      ))}
                    </tbody>
                  </table>
                </div>
                <Pagination page={data} onPage={(p) => setFilters({ page: p })} />
              </>
            )}
      </section>
    </>
  )
}
