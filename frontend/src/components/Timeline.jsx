import { Fragment, useState } from 'react'
import { useNavigate } from 'react-router-dom'
import { query } from '../lib/api.js'
import { formatDate, formatTime, label, plural, SEVERITIES } from '../lib/format.js'
import { Severity } from './ui.jsx'

/** One lane per severity; a stronger cell means more events in that slice of time. */
export default function Timeline({ buckets, range }) {
  const navigate = useNavigate()
  const [tip, setTip] = useState(null)
  const max = Math.max(1, ...buckets.flatMap((b) => Object.values(b.counts)))
  const tickEvery = range === 'DAY' ? 4 : range === 'WEEK' ? 4 : 5
  const tick = (iso) => (range === 'DAY' ? formatTime(iso) : formatDate(iso))
  const span = (b) => (range === 'MONTH' ? `${formatDate(b.from)}, ${formatTime(b.from)} to ${formatDate(b.to)}, ${formatTime(b.to)}`
    : `${formatDate(b.from)}, ${formatTime(b.from)} to ${formatTime(b.to)}`)

  const showTip = (element, text) => {
    const cell = element.getBoundingClientRect()
    const box = element.closest('.timeline').getBoundingClientRect()
    const x = cell.left - box.left + cell.width / 2
    setTip({ text, x: Math.min(Math.max(x, 110), box.width - 110), y: cell.top - box.top })
  }

  return (
    <div className="timeline" onMouseLeave={() => setTip(null)}>
      <div className="lanes" style={{ '--columns': buckets.length }}>
        {SEVERITIES.map((severity) => (
          <Fragment key={severity}>
            <div className="lane-label"><Severity value={severity} /></div>
            {buckets.map((b, i) => {
              const count = b.counts[severity]
              const text = `${plural(count, `${label(severity).toLowerCase()} event`)}, ${span(b)}`
              if (!count) {
                return <span key={b.from} className="cell" onMouseEnter={(e) => showTip(e.currentTarget, text)} />
              }
              return (
                <button key={b.from} className={`cell sev-${severity.toLowerCase()}`} aria-label={`${text}. Show events`}
                  style={{ '--strength': 0.3 + 0.7 * Math.sqrt(count / max), '--i': i }}
                  onMouseEnter={(e) => showTip(e.currentTarget, text)} onFocus={(e) => showTip(e.currentTarget, text)}
                  onBlur={() => setTip(null)}
                  onClick={() => navigate('/events' + query({ severity, from: b.from, to: b.to }))} />
              )
            })}
          </Fragment>
        ))}
        <span />
        {buckets.map((b, i) => (
          <span key={b.from} className="tick">{i % tickEvery === 0 && <span>{tick(b.from)}</span>}</span>
        ))}
      </div>
      {tip && <div className="tooltip" style={{ left: tip.x, top: tip.y }}>{tip.text}</div>}
    </div>
  )
}
