// Reusable form primitives for the admin panel. Consistent labels, focus rings
// and dark-theme styling so every admin form looks the same.

const baseControl =
  'w-full rounded-xl border border-slate-200 dark:border-white/10 bg-white/70 dark:bg-white/5 px-4 py-2.5 text-sm outline-none transition-colors focus:ring-2 focus:ring-royal-500'

export function Field({ label, htmlFor, required, error, hint, children }) {
  return (
    <div>
      {label && (
        <label htmlFor={htmlFor} className="mb-1.5 block text-sm font-medium">
          {label} {required && <span className="text-red-500">*</span>}
        </label>
      )}
      {children}
      {hint && !error && <p className="mt-1 text-xs text-slate-400">{hint}</p>}
      {error && <p className="mt-1 text-xs text-red-500">{error}</p>}
    </div>
  )
}

export function Input({ className = '', ...props }) {
  return <input className={`${baseControl} ${className}`} {...props} />
}

export function Textarea({ className = '', ...props }) {
  return <textarea className={`${baseControl} ${className}`} {...props} />
}

export function Select({ className = '', children, ...props }) {
  return (
    <select className={`${baseControl} ${className}`} {...props}>
      {children}
    </select>
  )
}
