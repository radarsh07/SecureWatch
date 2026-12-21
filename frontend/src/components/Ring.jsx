/** A ring chart. parts: [{ key, value, className }]. Whatever is left of the total stays an empty track. */
export default function Ring({ parts, total, children }) {
  let start = 0
  const filled = parts.filter((p) => p.value > 0)
  const gap = filled.length > 1 ? 1.2 : 0
  return (
    <div className="ring">
      <svg viewBox="0 0 120 120" aria-hidden="true">
        <circle className="ring-track" cx="60" cy="60" r="50" />
        {filled.map((p) => {
          const size = (p.value / Math.max(1, total)) * 100
          const from = start
          start += size
          return (
            <circle key={p.key} className={`ring-part ${p.className}`} cx="60" cy="60" r="50" pathLength="100"
              strokeDasharray={`${Math.max(size - gap, 0.8)} 100`} strokeDashoffset={-from} />
          )
        })}
      </svg>
      <div className="ring-centre">{children}</div>
    </div>
  )
}
