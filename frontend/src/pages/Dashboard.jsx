import { ArrowRight } from 'lucide-react'
import { useState } from 'react'
import { Link } from 'react-router-dom'
import Bars from '../components/Bars.jsx'
import CountUp from '../components/CountUp.jsx'
import Radar from '../components/Radar.jsx'
import Ring from '../components/Ring.jsx'
import Timeline from '../components/Timeline.jsx'
import { Ip, LoadError, PageHeader, Severity, Skeleton, Status } from '../components/ui.jsx'
import { ALERT_STATUSES, formatNumber, label, plural, SEVERITIES, timeAgo } from '../lib/format.js'
import { useApi } from '../lib/useApi.js'

const RANGES = [['DAY', '24 hours'], ['WEEK', '7 days'], ['MONTH', '30 days']]
const RANGE_TEXT = { DAY: 'last 24 hours', WEEK: 'last 7 days', MONTH: 'last 30 days' }
const DISTANCE = { CRITICAL: 0.3, HIGH: 0.52, MEDIUM: 0.73, LOW: 0.92 }

/** Every active alert on a radar: the more severe, the closer to the centre. */
function ThreatRadar({ total }) {
  const { data } = useApi('/alerts?status=OPEN,INVESTIGATING&size=24', { poll: 15000 })
  const blips = (data?.items ?? []).map((a, i) => ({
    key: a.id, severity: a.severity, radius: DISTANCE[a.severity], to: `/alerts/${a.id}`,
    angle: (i * 137.5 + 40) % 360, // the golden angle spreads the dots out evenly
    name: `${label(a.severity)}: ${a.title}`,
  }))
  return (
    <section className="panel threat on-dark">
      <div className="threat-text">
        <h2>Active threats</h2>
        <strong className="threat-count"><CountUp value={total} /></strong>
        <p>{total ? `${plural(total, 'alert').replace(/^\S+ /, '')} waiting for a decision. Closer to the centre is more severe. Select a dot to open it.${total > 24 ? ' Showing the first 24.' : ''}`
          : 'All clear. Every alert found so far is closed.'}</p>
      </div>
      <Radar blips={blips} rings={Object.values(DISTANCE).concat(1)} />
    </section>
  )
}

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
          <div className="hero">
            <ThreatRadar total={data.activeAlerts} />
            <div className="tiles">
              <Link to="/events" className="panel figure">
                <span>Total events</span>
                <strong><CountUp value={data.totalEvents} /></strong>
                <small>{formatNumber(data.newEvents)} not reviewed yet</small>
              </Link>
              <div className="panel figure">
                <span>Events, {RANGE_TEXT[range]}</span>
                <strong><CountUp value={data.eventsInRange} /></strong>
                <small><Trend now={data.eventsInRange} before={data.eventsInPreviousRange} /></small>
              </div>
              {SEVERITIES.map((s) => {
                const active = data.activeAlertsBySeverity[s]
                const all = data.alertsBySeverity[s]
                return (
                  <Link key={s} to={`/alerts?severity=${s}`}
                    className={`panel figure severity-tile sev-${s.toLowerCase()}${active ? '' : ' is-zero'}`}>
                    <Severity value={s} />
                    <strong><CountUp value={active} /></strong>
                    <small>active, {all} in total</small>
                    <span className="meter" aria-hidden="true"><span style={{ width: `${all ? (active / all) * 100 : 0}%` }} /></span>
                  </Link>
                )
              })}
            </div>
          </div>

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
              <Ring total={ALERT_STATUSES.reduce((sum, s) => sum + data.alertsByStatus[s], 0)}
                parts={ALERT_STATUSES.map((s) => ({ key: s, value: data.alertsByStatus[s], className: `fill-${s.toLowerCase()}` }))}>
                <strong><CountUp value={ALERT_STATUSES.reduce((sum, s) => sum + data.alertsByStatus[s], 0)} /></strong>
                <span>alerts</span>
              </Ring>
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
