import { useRef } from 'react'

// 6-digit segmented OTP input. `value` is the full string; `onChange(next)` fires
// with the updated string. Handles paste, backspace and auto-advance.
export default function OtpInput({ value = '', onChange, length = 6 }) {
  const refs = useRef([])
  const digits = value.split('').concat(Array(length).fill('')).slice(0, length)

  const setDigit = (i, d) => {
    const next = digits.slice()
    next[i] = d
    onChange(next.join('').slice(0, length))
  }

  const handleChange = (i, raw) => {
    const d = raw.replace(/\D/g, '')
    if (!d) {
      setDigit(i, '')
      return
    }
    // Support pasting multiple digits into one box.
    if (d.length > 1) {
      const chars = d.split('')
      const next = digits.slice()
      let cursor = i
      for (const c of chars) {
        if (cursor >= length) break
        next[cursor] = c
        cursor += 1
      }
      onChange(next.join('').slice(0, length))
      refs.current[Math.min(cursor, length - 1)]?.focus()
      return
    }
    setDigit(i, d)
    if (i < length - 1) refs.current[i + 1]?.focus()
  }

  const handleKeyDown = (i, e) => {
    if (e.key === 'Backspace' && !digits[i] && i > 0) {
      refs.current[i - 1]?.focus()
    }
  }

  return (
    // flex-1 boxes with a max cap keep 6 digits inside a 320px screen without
    // horizontal scroll, while staying comfortably tappable on larger phones.
    <div className="flex justify-center gap-1.5 sm:gap-3">
      {Array.from({ length }, (_, i) => (
        <input
          key={i}
          ref={(el) => (refs.current[i] = el)}
          type="text"
          inputMode="numeric"
          autoComplete="one-time-code"
          maxLength={i === 0 ? length : 1}
          value={digits[i]}
          onChange={(e) => handleChange(i, e.target.value)}
          onKeyDown={(e) => handleKeyDown(i, e)}
          className="h-12 sm:h-14 w-full min-w-0 max-w-[3.25rem] flex-1 rounded-xl border border-slate-200 dark:border-white/10 bg-white/70 dark:bg-white/5 text-center font-display text-xl sm:text-2xl font-bold outline-none transition-all focus:ring-2 focus:ring-royal-500 focus:border-royal-400"
        />
      ))}
    </div>
  )
}
