import { ArrowRight } from 'lucide-react'
import { useState } from 'react'
import { Link } from 'react-router-dom'
import Bars from '../components/Bars.jsx'
import Timeline from '../components/Timeline.jsx'
import { Ip, LoadError, PageHeader, Severity, Skeleton, Status } from '../components/ui.jsx'
import { ALERT_STATUSES, formatNumber, label, SEVERITIES, timeAgo } from '../lib/format.js'
import { useApi } from '../lib/useApi.js'

const RANGES = [['DAY', '24 hours'], ['WEEK', '7 days'], ['MONTH', '30 days']]
const RANGE_TEXT = { DAY: 'last 24 hours', WEEK: 'last 7 days', MONTH: 'last 30 days' }

function Trend({ now, before }) {
  if (!before) return <>No events in the period before</>
  const change = Math.round(((now - before) / before) * 100)
  if (change === 0) return <>Same as the period before</>
  return <>{Math.abs(change)}% {change > 0 ? 'more' : 'fewer'} than the period before</>
}

export default function Dashboard() {
  const [range, setRange] = useState('DAY')
  const { data, error, stale, reload } = useApi(`/dashboard?range=${range}`, { poll: 15000 })

  return (
    <>
      <PageHeader title="Dashboard" text="Updates every 15 seconds.">
        <div className="segmented" role="group" aria-label="Time range">
          {RANGES.map(([key, text]) => (
            <button key={key} aria-pressed={range === key} onClick={() => setRange(key)}>{text}</button>
          ))}
        </div>
      </PageHeader>
      {!data ? (error ? <LoadError error={error} onRetry={reload} /> : <Skeleton rows={10} />) : (
        <div className={stale ? 'dashboard is-stale' : 'dashboard'}>
          <section className="panel summary" aria-label="Summary">
            <Link to="/events" className="figure">
              <span>Total events</span>
              <strong>{formatNumber(data.totalEvents)}</strong>
              <small>{formatNumber(data.newEvents)} not reviewed yet</small>
            </Link>
            <div className="figure">
              <span>Events, {RANGE_TEXT[range]}</span>
              <strong>{formatNumber(data.eventsInRange)}</strong>
              <small><Trend now={data.eventsInRange} before={data.eventsInPreviousRange} /></small>
            </div>
            <div className="severity-figures">
              <span>Active alerts by severity</span>
              <div>
                {SEVERITIES.map((s) => (
                  <Link key={s} to={`/alerts?severity=${s}`} className={data.activeAlertsBySeverity[s] ? undefined : 'is-zero'}>
                    <strong>{data.activeAlertsBySeverity[s]}</strong>
                    <Severity value={s} />
                    <small>{data.alertsBySeverity[s]} in total</small>
                  </Link>
                ))}
              </div>
            </div>
          </section>

          <section className="panel">
            <h2>Events over time</h2>
            <p className="panel-note">Stronger colour means more events. Select a block to see them.</p>
            <Timeline buckets={data.timeline} range={range} />
          </section>

          <div className="dashboard-columns">
            <section className="panel">
              <div className="panel-head"><h2>Most urgent alerts</h2><Link to="/alerts">All alerts <ArrowRight size={14} /></Link></div>
              {data.urgentAlerts.length === 0 && <p className="quiet">No active alerts. Everything found so far is closed.</p>}
              <ul className="feed">
                {data.urgentAlerts.map((a) => (
                  <li key={a.id}>
                    <Link to={`/alerts/${a.id}`}>
                      <Severity value={a.severity} />
                      <span className="feed-main">{a.title}</span>
                      <Status value={a.status} />
                      <time dateTime={a.lastSeen}>{timeAgo(a.lastSeen)}</time>
                    </Link>
                  </li>
                ))}
              </ul>
            </section>

            <section className="panel">
              <h2>Alert status</h2>
              <div className="split-bar" aria-hidden="true">
                {ALERT_STATUSES.filter((s) => data.alertsByStatus[s]).map((s) => (
                  <span key={s} className={`fill-${s.toLowerCase()}`} style={{ flexGrow: data.alertsByStatus[s] }} />
                ))}
              </div>
              <ul className="legend">
                {ALERT_STATUSES.map((s) => (
                  <li key={s}>
                    <Link to={`/alerts?view=${s}`}>
                      <span className={`swatch fill-${s.toLowerCase()}`} />{label(s)}
                      <strong>{data.alertsByStatus[s]}</strong>
                    </Link>
                  </li>
                ))}
              </ul>
            </section>

            <section className="panel">
              <div className="panel-head"><h2>Recent activity</h2><Link to="/events">All events <ArrowRight size={14} /></Link></div>
              <ul className="feed">
                {data.recentEvents.map((e) => (
                  <li key={e.id} className="feed-row">
                    <Severity value={e.severity} />
                    <span className="feed-main">{e.description}</span>
                    <Ip value={e.sourceIp} />
                    <time dateTime={e.eventTime}>{timeAgo(e.eventTime)}</time>
                  </li>
                ))}
              </ul>
            </section>

            <section className="panel">
              <h2>Busiest source addresses</h2>
              <p className="panel-note">{RANGE_TEXT[range]}, without successful logins</p>
              {data.topSources.length === 0 && <p className="quiet">No events in this period.</p>}
              <Bars mono rows={data.topSources.map((c) => ({ key: c.name, name: c.name, total: c.total, to: `/ip/${encodeURIComponent(c.name)}` }))} />
            </section>
          </div>
        </div>
      )}
    </>
  )
}
