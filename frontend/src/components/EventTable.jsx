import { ArrowDown, ArrowUp } from 'lucide-react'
import { label } from '../lib/format.js'
import { Ip, Severity, Status, Time } from './ui.jsx'

const COLUMNS = [
  ['eventTime', 'Time'], ['sourceIp', 'Source IP'], ['eventType', 'Type'], [null, 'Description'],
  ['severity', 'Severity'], ['status', 'Status'],
]

/** Sorting headers appear only when onSort is given. hideIp is for lists where every event has the same address. */
export default function EventTable({ events, onSelect, sort, dir, onSort, hideIp = false }) {
  const columns = hideIp ? COLUMNS.filter(([key]) => key !== 'sourceIp') : COLUMNS
  return (
    <div className="table-wrap">
      <table>
        <thead>
          <tr>
            {columns.map(([key, text]) => {
              const active = onSort && key === sort
              return (
                <th key={text} aria-sort={active ? (dir === 'asc' ? 'ascending' : 'descending') : undefined}>
                  {onSort && key ? (
                    <button onClick={() => onSort(key, active && dir === 'desc' ? 'asc' : 'desc')}>
                      {text}{active && (dir === 'asc' ? <ArrowUp size={13} /> : <ArrowDown size={13} />)}
                    </button>
                  ) : text}
                </th>
              )
            })}
          </tr>
        </thead>
        <tbody>
          {events.map((e) => (
            <tr key={e.id} className="clickable" onClick={(x) => !x.target.closest('a, button') && onSelect(e)}>
              <td className="nowrap"><Time value={e.eventTime} /></td>
              {!hideIp && <td><Ip value={e.sourceIp} /></td>}
              <td className="nowrap">{label(e.eventType)}</td>
              <td className="description">
                <button className="row-button" onClick={() => onSelect(e)}>{e.description}</button>
              </td>
              <td><Severity value={e.severity} /></td>
              <td><Status value={e.status} /></td>
            </tr>
          ))}
        </tbody>
      </table>
    </div>
  )
}
