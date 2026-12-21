import { useCallback, useEffect, useRef, useState } from 'react'
import { api } from './api.js'

/**
 * Loads a path and keeps it fresh. While a new path loads, the previous data stays on
 * screen (stale = true) so the page does not jump. Polling pauses in background tabs.
 */
export function useApi(path, { poll = 0 } = {}) {
  const [state, setState] = useState({ data: null, error: null, path: null })
  const [version, setVersion] = useState(0)
  const latest = useRef(path)
  latest.current = path

  useEffect(() => {
    if (!path) return undefined
    const controller = new AbortController()
    const load = async () => {
      try {
        const data = await api.get(path, controller.signal)
        setState({ data, error: null, path })
      } catch (error) {
        if (error.name === 'AbortError') return
        setState((old) => ({ data: old.path === path ? old.data : null, error, path }))
      }
    }
    load()
    const timer = poll ? setInterval(() => !document.hidden && load(), poll) : 0
    return () => {
      controller.abort()
      clearInterval(timer)
    }
  }, [path, poll, version])

  const reload = useCallback(() => setVersion((v) => v + 1), [])
  const setData = useCallback((data) => setState({ data, error: null, path: latest.current }), [])
  return { data: state.data, error: state.error, stale: state.path !== path, reload, setData }
}
