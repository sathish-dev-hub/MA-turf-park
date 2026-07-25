import { useEffect } from 'react'
import { X } from 'lucide-react'

// Shared modal shell. Extracted from the repeated inline pattern used across
// Booking / TurfCard / Gallery so every dialog (block-slot, tournament, etc.)
// shares one accessible, theme-consistent container.
export default function Modal({ open, onClose, title, subtitle, children, footer, maxWidth = 'max-w-lg' }) {
  useEffect(() => {
    if (!open) return undefined
    const onKey = (e) => {
      if (e.key === 'Escape') onClose?.()
    }
    document.addEventListener('keydown', onKey)
    document.body.style.overflow = 'hidden'
    return () => {
      document.removeEventListener('keydown', onKey)
      document.body.style.overflow = ''
    }
  }, [open, onClose])

  if (!open) return null

  return (
    <div
      className="fixed inset-0 z-[70] grid place-items-center p-4 bg-navy-950/70 backdrop-blur-sm animate-fadeIn"
      onMouseDown={(e) => {
        if (e.target === e.currentTarget) onClose?.()
      }}
    >
      <div className={`glass-strong relative w-full ${maxWidth} rounded-3xl p-6 sm:p-8 animate-fadeUp max-h-[90vh] overflow-y-auto`}>
        <button
          type="button"
          onClick={onClose}
          aria-label="Close"
          className="absolute right-4 top-4 grid h-9 w-9 place-items-center rounded-full text-slate-400 hover:bg-slate-500/10 hover:text-slate-600 dark:hover:text-slate-200"
        >
          <X className="h-5 w-5" />
        </button>
        {title && (
          <div className="mb-6 pr-10">
            <h2 className="font-display text-2xl font-bold">{title}</h2>
            {subtitle && <p className="mt-1 text-sm text-slate-500 dark:text-slate-400">{subtitle}</p>}
          </div>
        )}
        {children}
        {footer && <div className="mt-8 flex flex-wrap items-center justify-end gap-3">{footer}</div>}
      </div>
    </div>
  )
}
