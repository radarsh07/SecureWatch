import {
  ChevronLeft, ChevronRight, CircleAlert, Info, OctagonAlert, Search, TriangleAlert, X,
} from 'lucide-react'
import { useEffect, useId, useRef, useState } from 'react'
import { Link } from 'react-router-dom'
import { formatDateTime, formatFull, formatNumber, label } from '../lib/format.js'

const SEVERITY_ICONS = { CRITICAL: OctagonAlert, HIGH: TriangleAlert, MEDIUM: CircleAlert, LOW: Info }

export function Severity({ value }) {
  const Icon = SEVERITY_ICONS[value]
  return (
    <span className={`severity sev-${value.toLowerCase()}`}>
      <Icon size={15} aria-hidden="true" />
      {label(value)}
    </span>
  )
}

export const Status = ({ value }) => <span className={`status st-${value.toLowerCase()}`}>{label(value)}</span>

export const Ip = ({ value }) => (
  <Link className="mono ip" to={`/ip/${encodeURIComponent(value)}`} title={`Investigate ${value}`}>{value}</Link>
)

export const Time = ({ value }) => (
  <time className="mono" dateTime={value} title={formatFull(value)}>{formatDateTime(value)}</time>
)

export function PageHeader({ title, text, children }) {
  useEffect(() => {
    document.title = `${title} · SecureWatch`
  }, [title])
  return (
    <header className="page-header">
      <div>
        <h1>{title}</h1>
        {text && <p>{text}</p>}
      </div>
      {children && <div className="actions">{children}</div>}
    </header>
  )
}

export function Empty({ title, text, children }) {
  return (
    <div className="empty">
      <h2>{title}</h2>
      {text && <p>{text}</p>}
      {children}
    </div>
  )
}

export const LoadError = ({ error, onRetry }) => (
  <Empty title="This could not be loaded" text={error.message}>
    {onRetry && <button className="button" onClick={onRetry}>Try again</button>}
  </Empty>
)

export const Skeleton = ({ rows = 6 }) => (
  <div className="skeleton" role="status" aria-label="Loading">
    {Array.from({ length: rows }, (_, i) => <span key={i} />)}
  </div>
)

/** Search box that waits until typing stops before it reports a value. */
export function SearchBox({ value, onChange, placeholder }) {
  const [text, setText] = useState(value)
  const reported = useRef(value)
  useEffect(() => {
    if (value !== reported.current) {
      reported.current = value
      setText(value)
    }
  }, [value])
  useEffect(() => {
    if (text === reported.current) return undefined
    const timer = setTimeout(() => {
      reported.current = text
      onChange(text)
    }, 300)
    return () => clearTimeout(timer)
  }, [text, onChange])
  return (
    <label className="search">
      <Search size={16} aria-hidden="true" />
      <input type="search" value={text} maxLength={100} onChange={(e) => setText(e.target.value)}
        placeholder={placeholder} aria-label={placeholder} />
    </label>
  )
}

export function FilterSelect({ name, value, options, onChange }) {
  return (
    <select className={value ? 'select is-set' : 'select'} value={value} aria-label={name}
      onChange={(e) => onChange(e.target.value)}>
      <option value="">{name}: all</option>
      {options.map((o) => <option key={o} value={o}>{label(o)}</option>)}
    </select>
  )
}

export function Pagination({ page, onPage }) {
  if (!page.total) return null
  const first = page.page * page.size + 1
  return (
    <nav className="pagination" aria-label="Pages">
      <span>{formatNumber(first)}–{formatNumber(first + page.items.length - 1)} of {formatNumber(page.total)}</span>
      <button className="icon-button" disabled={page.page === 0} onClick={() => onPage(page.page - 1)}
        aria-label="Previous page"><ChevronLeft size={18} /></button>
      <button className="icon-button" disabled={page.page + 1 >= page.totalPages} onClick={() => onPage(page.page + 1)}
        aria-label="Next page"><ChevronRight size={18} /></button>
    </nav>
  )
}

/** A native dialog: focus stays inside and Escape closes it. side = true makes it a drawer. */
export function Modal({ title, onClose, side = false, children }) {
  const ref = useRef(null)
  const titleId = useId()
  useEffect(() => {
    const dialog = ref.current
    dialog.showModal()
    return () => dialog.close()
  }, [])
  return (
    <dialog ref={ref} className={side ? 'modal drawer' : 'modal'} aria-labelledby={titleId}
      onCancel={(e) => { e.preventDefault(); onClose() }}
      onMouseDown={(e) => e.target === ref.current && onClose()}>
      <div className="modal-body">
        <header className="modal-header">
          <h2 id={titleId}>{title}</h2>
          <button className="icon-button" onClick={onClose} aria-label="Close"><X size={18} /></button>
        </header>
        {children}
      </div>
    </dialog>
  )
}

export function Field({ label: text, error, hint, children }) {
  return (
    <label className={error ? 'field has-error' : 'field'}>
      <span>{text}</span>
      {children}
      {error ? <small className="field-error">{text} {error}</small> : hint && <small>{hint}</small>}
    </label>
  )
}

export const Options = ({ values }) => values.map((v) => <option key={v} value={v}>{label(v)}</option>)
