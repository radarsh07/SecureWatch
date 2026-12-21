import { Link } from 'react-router-dom'

const TURN = 7 // seconds for one sweep

/**
 * A radar screen. Each blip lights up as the sweep passes over it.
 * blip: { key, severity, angle (degrees, clockwise from the top), radius (0 to 1), name, to?, showName? }
 */
export default function Radar({ blips, rings = [0.25, 0.5, 0.75, 1], children }) {
  // A new set of blips restarts the screen, which keeps every blip in step with the sweep.
  return (
    <div className="radar" key={blips.map((b) => b.key).join()} style={{ '--turn': `${TURN}s` }}>
      <svg viewBox="-101 -101 202 202" aria-hidden="true">
        {rings.map((r) => <circle key={r} r={r * 100} />)}
        <path d="M-100 0H100M0-100V100" />
        {Array.from({ length: 72 }, (_, i) => (
          <path key={i} className="radar-mark" d={`M0-100V${i % 6 ? -97 : -94}`} transform={`rotate(${i * 5})`} />
        ))}
      </svg>
      <span className="radar-sweep" aria-hidden="true" />
      {children}
      {blips.map((b) => {
        const turn = (b.angle * Math.PI) / 180
        const props = {
          className: `blip sev-${b.severity.toLowerCase()}${b.angle % 360 > 180 ? ' is-left' : ''}${b.radius < 0.4 ? ' is-near' : ''}${b.radius * Math.cos(turn) > 0.6 ? ' is-top' : ''}`,
          style: {
            left: `${50 + 50 * b.radius * Math.sin(turn)}%`,
            top: `${50 - 50 * b.radius * Math.cos(turn)}%`,
            '--delay': `${((b.angle % 360) / 360 - 1) * TURN}s`,
          },
        }
        return b.to
          ? <Link key={b.key} {...props} to={b.to} aria-label={b.name}><span className="blip-tip">{b.name}</span></Link>
          : <span key={b.key} {...props}><span className="blip-name">{b.name}</span></span>
      })}
    </div>
  )
}
