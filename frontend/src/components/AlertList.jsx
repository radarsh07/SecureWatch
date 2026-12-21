import { Link } from 'react-router-dom'
import { timeAgo } from '../lib/format.js'
import { Severity, Status } from './ui.jsx'

export default function AlertList({ alerts, onOpen }) {
  return (
    <div className="table-wrap">
      <table>
        <thead><tr><th>Severity</th><th>Alert</th><th className="number">Events</th><th>Last seen</th><th>Status</th><th>Assigned to</th></tr></thead>
        <tbody>
          {alerts.map((a) => (
            <tr key={a.id} className="clickable" onClick={(e) => !e.target.closest('a') && onOpen(a.id)}>
              <td><Severity value={a.severity} /></td>
              <td className="alert-cell">
                <Link to={`/alerts/${a.id}`}>{a.title}</Link>
                <small>{a.mitreId} {a.mitreName}</small>
              </td>
              <td className="number">{a.eventCount}</td>
              <td className="nowrap"><time dateTime={a.lastSeen}>{timeAgo(a.lastSeen)}</time></td>
              <td><Status value={a.status} /></td>
              <td className="nowrap">{a.assignee?.fullName || <span className="quiet">Nobody</span>}</td>
            </tr>
          ))}
        </tbody>
      </table>
    </div>
  )
}
