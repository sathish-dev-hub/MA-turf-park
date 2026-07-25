import { createContext, useCallback, useContext, useMemo, useState } from 'react'
import { CheckCircle2, AlertCircle, Info, X } from 'lucide-react'

const ToastContext = createContext(null)

let idSeq = 0

const styles = {
  success: { icon: CheckCircle2, accent: 'text-green-500', bar: 'bg-green-500' },
  error: { icon: AlertCircle, accent: 'text-red-500', bar: 'bg-red-500' },
  info: { icon: Info, accent: 'text-royal-600 dark:text-sky-accent', bar: 'bg-royal-500' },
}

export function ToastProvider({ children }) {
  const [toasts, setToasts] = useState([])

  const dismiss = useCallback((id) => {
    setToasts((prev) => prev.filter((t) => t.id !== id))
  }, [])

  const toast = useCallback(
    (message, type = 'info', duration = 3500) => {
      const id = ++idSeq
      setToasts((prev) => [...prev, { id, message, type }])
      if (duration) setTimeout(() => dismiss(id), duration)
      return id
    },
    [dismiss],
  )

  // Stable API reference: consumers list `toast` in useCallback/useEffect deps,
  // so a new object each render would trigger infinite re-fetch loops.
  const success = useCallback((m, d) => toast(m, 'success', d), [toast])
  const error = useCallback((m, d) => toast(m, 'error', d), [toast])
  const info = useCallback((m, d) => toast(m, 'info', d), [toast])
  const api = useMemo(() => ({ toast, success, error, info, dismiss }), [toast, success, error, info, dismiss])

  return (
    <ToastContext.Provider value={api}>
      {children}
      <div className="pointer-events-none fixed inset-x-0 top-4 z-[100] flex flex-col items-center gap-2.5 px-4 sm:top-6">
        {toasts.map((t) => {
          const s = styles[t.type] || styles.info
          const Icon = s.icon
          return (
            <div
              key={t.id}
              role="status"
              className="pointer-events-auto relative flex w-full max-w-sm items-start gap-3 overflow-hidden rounded-2xl glass-strong px-4 py-3 animate-fadeUp"
            >
              <span className={`absolute left-0 top-0 h-full w-1 ${s.bar}`} />
              <Icon className={`mt-0.5 h-5 w-5 shrink-0 ${s.accent}`} />
              <p className="flex-1 text-sm font-medium text-navy-900 dark:text-slate-100">
                {t.message}
              </p>
              <button
                onClick={() => dismiss(t.id)}
                className="shrink-0 text-slate-400 transition hover:text-navy-900 dark:hover:text-white"
                aria-label="Dismiss"
              >
                <X className="h-4 w-4" />
              </button>
            </div>
          )
        })}
      </div>
    </ToastContext.Provider>
  )
}

export function useToast() {
  const ctx = useContext(ToastContext)
  if (!ctx) throw new Error('useToast must be used within ToastProvider')
  return ctx
}
