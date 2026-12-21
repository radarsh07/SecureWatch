import { CircleCheck, OctagonAlert, X } from 'lucide-react'
import { createContext, useCallback, useContext, useRef, useState } from 'react'

const ToastContext = createContext(() => {})
/** toast('Saved') or toast('It failed', 'error') */
export const useToast = () => useContext(ToastContext)

export function ToastProvider({ children }) {
  const [toasts, setToasts] = useState([])
  const nextId = useRef(1)
  const remove = useCallback((id) => setToasts((all) => all.filter((t) => t.id !== id)), [])
  const show = useCallback(
    (message, kind = 'success') => {
      const id = nextId.current++
      setToasts((all) => [...all.slice(-2), { id, message, kind }])
      setTimeout(() => remove(id), kind === 'error' ? 8000 : 5000)
    },
    [remove],
  )
  return (
    <ToastContext.Provider value={show}>
      {children}
      <div className="toasts" role="status" aria-live="polite">
        {toasts.map((t) => (
          <div key={t.id} className={`toast toast-${t.kind}`}>
            {t.kind === 'error' ? <OctagonAlert size={18} /> : <CircleCheck size={18} />}
            <span>{t.message}</span>
            <button className="icon-button" onClick={() => remove(t.id)} aria-label="Dismiss"><X size={16} /></button>
          </div>
        ))}
      </div>
    </ToastContext.Provider>
  )
}
