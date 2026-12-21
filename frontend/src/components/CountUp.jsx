import { useEffect, useRef, useState } from 'react'
import { formatNumber } from '../lib/format.js'

const still = () => document.hidden || matchMedia('(prefers-reduced-motion: reduce)').matches

/** A number that counts to its value when it first appears and whenever it changes. */
export default function CountUp({ value }) {
  const [shown, setShown] = useState(() => (still() ? value : 0))
  const current = useRef(shown)
  useEffect(() => {
    const from = current.current
    const show = (n) => {
      current.current = n
      setShown(n)
    }
    if (from === value) return undefined
    if (still()) {
      show(value)
      return undefined
    }
    const start = performance.now()
    let frame = requestAnimationFrame(function step(now) {
      const t = Math.min(1, Math.max(0, now - start) / 800)
      show(Math.round(from + (value - from) * (1 - (1 - t) ** 3)))
      if (t < 1) frame = requestAnimationFrame(step)
    })
    return () => cancelAnimationFrame(frame)
  }, [value])
  return formatNumber(shown)
}
