import { Link } from 'react-router-dom'
import { formatNumber } from '../lib/format.js'

/** Ranked horizontal bars. Each row: { key, name, total, to } */
export default function Bars({ rows, mono = false }) {
  const max = Math.max(1, ...rows.map((r) => r.total))
  return (
    <ul className="bars">
      {rows.map((r) => (
        <li key={r.key}>
          <Link to={r.to}>
            <span className={mono ? 'mono' : undefined}>{r.name}</span>
            <span className="bar-value">{formatNumber(r.total)}</span>
            <span className="bar-track"><span style={{ width: `${(r.total / max) * 100}%` }} /></span>
          </Link>
        </li>
      ))}
    </ul>
  )
}
