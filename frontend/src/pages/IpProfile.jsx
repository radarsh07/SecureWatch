import { useNavigate, useParams, Link } from 'react-router-dom'
import AlertList from '../components/AlertList.jsx'
import Bars from '../components/Bars.jsx'
import CountUp from '../components/CountUp.jsx'
import Ring from '../components/Ring.jsx'
import { Empty, LoadError, PageHeader, Skeleton, Time } from '../components/ui.jsx'
import { query } from '../lib/api.js'
import { formatNumber, label } from '../lib/format.js'
import { useApi } from '../lib/useApi.js'

const verdict = (score) => (score >= 60 ? ['High risk', 'critical'] : score >= 30 ? ['Suspicious', 'high'] : score > 0 ? ['Watch', 'medium'] : ['No active alerts', 'none'])

export default function IpProfile() {
  const { ip } = useParams()
  const navigate = useNavigate()
  const { data, error, stale, reload } = useApi(`/ips/${encodeURIComponent(ip)}`)
  if (!data || stale) return error && !stale ? <LoadError error={error} onRetry={reload} /> : <Skeleton rows={8} />
  const [text, level] = verdict(data.riskScore)
  return (
    <>
      <PageHeader title={data.ip} text="Everything SecureWatch knows about this address.">
        <Link className="button" to={'/events' + query({ ip: data.ip })}>Show all events</Link>
      </PageHeader>
      <div className="ip-grid">
        <section className="panel risk">
          <h2>Risk score</h2>
          <Ring total={100} parts={[{ key: 'risk', value: data.riskScore, className: `risk-${level}` }]}>
            <strong className="risk-score"><CountUp value={data.riskScore} /></strong>
            <span>of 100</span>
          </Ring>
          <p><strong>{text}.</strong> The score adds up this address's active alerts by severity.</p>
        </section>
        <section className="panel">
          <h2>Activity</h2>
          <dl className="facts">
            <dt>Events</dt><dd>{formatNumber(data.totalEvents)}</dd>
            <dt>First seen</dt><dd><Time value={data.firstSeen} /></dd>
            <dt>Last seen</dt><dd><Time value={data.lastSeen} /></dd>
            <dt>Accounts</dt><dd>{data.usernames.length ? <span className="mono">{data.usernames.join(', ')}</span> : 'None'}</dd>
          </dl>
        </section>
        <section className="panel">
          <h2>Event types</h2>
          <Bars rows={data.eventTypes.map((t) => ({ key: t.name, name: label(t.name), total: t.total, to: '/events' + query({ ip: data.ip, type: t.name }) }))} />
        </section>
      </div>
      <section className="panel flush">
        <div className="panel-head padded"><h2>Alerts</h2></div>
        {data.alerts.length ? <AlertList alerts={data.alerts} onOpen={(id) => navigate(`/alerts/${id}`)} />
          : <Empty title="No alerts" text="No detection rule has matched this address." />}
      </section>
    </>
  )
}
