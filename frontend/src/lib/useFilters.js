import { useCallback } from 'react'
import { useSearchParams } from 'react-router-dom'

/** Keeps filters in the address bar, so a filtered view can be shared and Back works. */
export function useFilters() {
  const [params, setParams] = useSearchParams()
  const setFilters = useCallback(
    (changes) => {
      setParams(
        (old) => {
          const next = new URLSearchParams(old)
          if (!('page' in changes)) next.delete('page') // a new filter starts at page one
          for (const [key, value] of Object.entries(changes)) {
            if (value === '' || value === null || value === undefined || value === 0) next.delete(key)
            else next.set(key, value)
          }
          return next
        },
        { replace: true },
      )
    },
    [setParams],
  )
  const clear = useCallback(() => setParams({}, { replace: true }), [setParams])
  return { get: (key) => params.get(key) || '', page: Number(params.get('page')) || 0, setFilters, clear, search: params.toString() }
}
