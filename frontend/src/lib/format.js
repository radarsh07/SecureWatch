export const SEVERITIES = ['CRITICAL', 'HIGH', 'MEDIUM', 'LOW']
export const EVENT_STATUSES = ['NEW', 'IN_REVIEW', 'REVIEWED', 'DISMISSED']
export const ALERT_STATUSES = ['OPEN', 'INVESTIGATING', 'RESOLVED', 'FALSE_POSITIVE']
export const EVENT_TYPES = [
  'LOGIN_FAILED', 'LOGIN_SUCCESS', 'UNAUTHORIZED_ACCESS', 'SQL_INJECTION', 'XSS_ATTEMPT', 'PORT_SCAN',
  'MALWARE_DETECTED', 'DATA_EXPORT', 'RATE_LIMIT_EXCEEDED', 'PRIVILEGE_CHANGE', 'CONFIG_CHANGE',
]

const SPECIAL = { SQL_INJECTION: 'SQL injection', XSS_ATTEMPT: 'XSS attempt', ADMIN: 'Admin', ANALYST: 'Security analyst' }

/** LOGIN_FAILED becomes "Login failed". */
export function label(code) {
  if (!code) return ''
  if (SPECIAL[code]) return SPECIAL[code]
  const words = code.replaceAll('_', ' ').toLowerCase()
  return words[0].toUpperCase() + words.slice(1)
}

const dateTime = new Intl.DateTimeFormat(undefined, {
  day: '2-digit', month: 'short', hour: '2-digit', minute: '2-digit', second: '2-digit', hour12: false,
})
const shortTime = new Intl.DateTimeFormat(undefined, { hour: '2-digit', minute: '2-digit', hour12: false })
const shortDate = new Intl.DateTimeFormat(undefined, { day: 'numeric', month: 'short' })
const full = new Intl.DateTimeFormat(undefined, { dateStyle: 'full', timeStyle: 'long' })

export const formatDateTime = (iso) => (iso ? dateTime.format(new Date(iso)) : '')
export const formatTime = (iso) => shortTime.format(new Date(iso))
export const formatDate = (iso) => shortDate.format(new Date(iso))
export const formatFull = (iso) => full.format(new Date(iso))
export const formatNumber = (n) => new Intl.NumberFormat().format(n)
export const plural = (n, noun) => `${formatNumber(n)} ${noun}${n === 1 ? '' : 's'}`

export function timeAgo(iso) {
  if (!iso) return 'never'
  const minutes = Math.floor((Date.now() - new Date(iso)) / 60000)
  if (minutes < 1) return 'just now'
  if (minutes < 60) return `${minutes} min ago`
  const hours = Math.floor(minutes / 60)
  if (hours < 24) return `${hours} h ago`
  const days = Math.floor(hours / 24)
  return days === 1 ? 'yesterday' : `${days} days ago`
}
