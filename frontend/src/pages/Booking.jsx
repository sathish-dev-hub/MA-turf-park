import { useState, useMemo, useEffect } from 'react'
import { useSearchParams, Link } from 'react-router-dom'
import {
  CalendarDays,
  Clock,
  Timer,
  Trophy,
  CheckCircle2,
  AlertCircle,
  MessageCircle,
  ArrowRight,
  Check,
  X,
} from 'lucide-react'
import SectionHeading from '../components/SectionHeading.jsx'
import {
  turfs,
  TIME_SLOTS,
  MAX_BOOKING_HOURS,
  getTurfById,
  slotRangeLabel,
  priceForDate,
  isWeekend,
} from '../data/turfs'
import { useBookings, timeToSlotIndex } from '../context/BookingContext.jsx'
import { useToast } from '../context/ToastContext.jsx'
import { useAuth } from '../context/AuthContext.jsx'
import { ApiError } from '../lib/api.js'
import { formatDate } from '../lib/whatsapp.js'
import useActiveEvents from '../hooks/useActiveEvents.js'

const todayISO = () => new Date().toISOString().slice(0, 10)
const maxDateISO = () => {
  const d = new Date()
  d.setDate(d.getDate() + 7)
  return d.toISOString().slice(0, 10)
}

export default function Booking() {
  const { fetchAvailability, createBooking } = useBookings()
  const toast = useToast()
  const { user } = useAuth()
  const [params] = useSearchParams()
  const { at: eventsAt } = useActiveEvents()
  const bookingEvents = eventsAt('BOOKING_PAGE')

  const [form, setForm] = useState({
    name: user?.fullName || '',
    mobile: user?.mobileNumber || '',
    turfId: params.get('turf') || turfs[0].id,
    date: todayISO(),
    hours: 1,
    time: params.get('time') || '',
  })
  const [errors, setErrors] = useState({})
  const [confirmed, setConfirmed] = useState(null)
  const [period, setPeriod] = useState('all') // 'all' | 'AM' | 'PM'
  const [availability, setAvailability] = useState(null)
  const [availLoading, setAvailLoading] = useState(false)
  const [submitting, setSubmitting] = useState(false)

  useEffect(() => {
    const t = params.get('turf')
    const time = params.get('time')
    setForm((f) => ({ ...f, ...(t ? { turfId: t } : {}), ...(time ? { time } : {}) }))
  }, [params])

  // Identity comes from the logged-in account (this route is auth-guarded), so
  // the customer only chooses turf, date and slot.
  useEffect(() => {
    if (user) {
      setForm((f) => ({
        ...f,
        name: user.fullName || f.name,
        mobile: user.mobileNumber || f.mobile,
      }))
    }
  }, [user])

  // Fetch live availability whenever the turf or date changes, then keep it
  // fresh with a 30s poll (paused while the tab is hidden) so users always see
  // the latest open slots without refreshing.
  useEffect(() => {
    if (!form.turfId || !form.date) return undefined
    let active = true

    const load = (showSpinner) => {
      if (showSpinner) setAvailLoading(true)
      return fetchAvailability(form.turfId, form.date)
        .then((data) => {
          if (active) setAvailability(data)
        })
        .catch(() => {
          if (active && showSpinner) setAvailability(null)
        })
        .finally(() => {
          if (active && showSpinner) setAvailLoading(false)
        })
    }

    load(true)

    const id = setInterval(() => {
      if (document.visibilityState === 'visible') load(false)
    }, 30000)
    const onVisible = () => {
      if (document.visibilityState === 'visible') load(false)
    }
    document.addEventListener('visibilitychange', onVisible)

    return () => {
      active = false
      clearInterval(id)
      document.removeEventListener('visibilitychange', onVisible)
    }
  }, [fetchAvailability, form.turfId, form.date])

  const selectedTurf = useMemo(() => getTurfById(form.turfId) || turfs[0], [form.turfId])

  const validStarts = useMemo(
    () => availability?.availableStarts?.[String(form.hours)] || [],
    [availability, form.hours],
  )

  // Map of blocked start-label -> reason (Maintenance, Rain, Tournament, ...).
  const blockedSlots = useMemo(() => availability?.blockedSlots || {}, [availability])

  // For today, slots whose start hour has already passed are read-only. Slot
  // index i starts at (6 + i):00 (arena opens 6 AM). Re-evaluated on each render
  // (availability polls every 30s, keeping this reasonably fresh).
  const isToday = form.date === todayISO()
  const currentHour = new Date().getHours()

  const candidateStarts = useMemo(
    () =>
      TIME_SLOTS.filter((_, i) => i + form.hours <= TIME_SLOTS.length).filter((slot) =>
        period === 'all' ? true : slot.endsWith(period),
      ),
    [form.hours, period],
  )

  const pricePerHour = availability?.pricePerHour ?? priceForDate(form.date)
  const totalPrice = pricePerHour * form.hours
  const weekend = availability?.weekend ?? isWeekend(form.date)

  const update = (key, value) => {
    setForm((f) => ({ ...f, [key]: value }))
    setErrors((e) => ({ ...e, [key]: undefined }))
  }

  // Clear the chosen start if it is no longer valid for the current turf/date/duration.
  useEffect(() => {
    if (form.time && !validStarts.includes(form.time)) {
      setForm((f) => ({ ...f, time: '' }))
    }
  }, [validStarts, form.time])

  const validate = () => {
    const e = {}
    if (!form.name.trim()) e.name = 'Customer name is required.'
    else if (form.name.trim().length < 3) e.name = 'Enter a valid name.'

    if (!form.mobile.trim()) e.mobile = 'Mobile number is required.'
    else if (!/^\d{10}$/.test(form.mobile.trim()))
      e.mobile = 'Mobile must be exactly 10 digits.'

    if (!form.turfId) e.turfId = 'Please select a turf.'

    if (!form.date) e.date = 'Please choose a date.'
    else if (form.date < todayISO()) e.date = 'Past dates are not allowed.'
    else if (form.date > maxDateISO())
      e.date = 'Bookings allowed only up to 7 days in advance.'

    if (!form.time) e.time = `Select an available ${form.hours}-hour slot.`
    else if (!validStarts.includes(form.time))
      e.time = 'That slot is already booked — pick another.'

    setErrors(e)
    return Object.keys(e).length === 0
  }

  const handleSubmit = async (ev) => {
    ev.preventDefault()
    if (!validate()) return
    setSubmitting(true)
    try {
      const res = await createBooking({
        turfId: form.turfId,
        date: form.date,
        startSlotIndex: timeToSlotIndex(form.time),
        hours: form.hours,
        name: form.name.trim(),
        mobile: form.mobile.trim(),
      })
      const booking = {
        id: res.id,
        name: res.name,
        mobile: res.mobile,
        turfId: form.turfId,
        date: res.date,
        time: res.time,
        hours: res.hours,
        amount: res.totalAmount,
      }
      setConfirmed({ booking, url: res.whatsappUrl })
      toast.success(`Booking ${res.id} requested! Opening WhatsApp…`)
      if (res.whatsappUrl) window.open(res.whatsappUrl, '_blank', 'noopener')
      // Refresh availability so the just-booked slot shows as taken.
      fetchAvailability(form.turfId, form.date).then(setAvailability).catch(() => {})
    } catch (err) {
      const msg = err instanceof ApiError ? err.message : 'Could not create booking. Please try again.'
      toast.error(msg)
    } finally {
      setSubmitting(false)
    }
  }

  const resetForm = () => {
    setConfirmed(null)
    setForm({
      name: user?.fullName || '',
      mobile: user?.mobileNumber || '',
      turfId: turfs[0].id,
      date: todayISO(),
      hours: 1,
      time: '',
    })
    setPeriod('all')
  }

  const inputCls = (key) =>
    `w-full rounded-xl border bg-white/70 dark:bg-white/5 px-4 py-3 pl-11 outline-none transition-all
     focus:ring-2 focus:ring-royal-500 placeholder:text-slate-400
     ${errors[key] ? 'border-red-400 ring-1 ring-red-300' : 'border-slate-200 dark:border-white/10'}`

  return (
    <div className="pt-28 section-pad">
      <div className="container-max max-w-5xl">
        <SectionHeading
          eyebrow="Book a Slot"
          title="Reserve Your Game"
          subtitle="Pick your turf, choose how many hours you want, then select an available slot. We'll confirm instantly on WhatsApp."
        />

        {bookingEvents.map((ev) => (
          <div key={ev.id} className="mb-6 flex items-start gap-3 rounded-2xl border-l-4 border-sky-accent glass p-4">
            <Trophy className="mt-0.5 h-5 w-5 shrink-0 text-royal-600 dark:text-sky-accent" />
            <div className="flex-1">
              <p className="text-sm font-semibold">
                {ev.title} on {formatDate(ev.eventDate)}
              </p>
              <p className="text-xs text-slate-500 dark:text-slate-400">Some slots may be unavailable around this event.</p>
            </div>
            <Link to={`/events/${ev.id}`} className="shrink-0 text-xs font-semibold text-royal-600 hover:underline dark:text-sky-accent">
              View Event
            </Link>
          </div>
        ))}

        <div className="grid lg:grid-cols-5 gap-8">
          {/* Form */}
          <form
            onSubmit={handleSubmit}
            className="lg:col-span-3 glass-strong rounded-3xl p-6 sm:p-8 space-y-6"
            noValidate
          >
            {/* Identity from the signed-in account — no need to re-enter it. */}
            <div className="flex items-center gap-3 rounded-2xl border border-slate-200 dark:border-white/10 bg-white/60 dark:bg-white/5 p-4">
              <span className="grid h-11 w-11 shrink-0 place-items-center rounded-xl bg-gradient-to-br from-royal-600 to-sky-accent text-white font-display font-extrabold">
                {(form.name || 'U').charAt(0).toUpperCase()}
              </span>
              <div className="min-w-0">
                <p className="text-[11px] uppercase tracking-wider text-slate-400">Booking as</p>
                <p className="truncate font-semibold">
                  {form.name || 'Player'}
                  {form.mobile ? <span className="text-slate-400"> · {form.mobile}</span> : null}
                </p>
              </div>
            </div>

            <div className="grid sm:grid-cols-2 gap-5">
              <Field label="Turf Selection" error={errors.turfId} icon={Trophy}>
                <select
                  value={form.turfId}
                  onChange={(e) => update('turfId', e.target.value)}
                  className={inputCls('turfId')}
                >
                  {turfs.map((t) => (
                    <option key={t.id} value={t.id} className="bg-white text-navy-900">
                      {t.name}
                    </option>
                  ))}
                </select>
              </Field>

              <Field label="Date" error={errors.date} icon={CalendarDays}>
                <input
                  type="date"
                  min={todayISO()}
                  max={maxDateISO()}
                  value={form.date}
                  onChange={(e) => update('date', e.target.value)}
                  className={inputCls('date')}
                />
              </Field>
            </div>

            {/* Duration */}
            <div>
              <label className="flex items-center gap-2 text-sm font-medium mb-2">
                <Timer className="h-4 w-4 text-royal-500" /> How many hours?
              </label>
              <div className="flex flex-wrap gap-2.5">
                {Array.from({ length: MAX_BOOKING_HOURS }, (_, i) => i + 1).map((h) => {
                  const active = form.hours === h
                  return (
                    <button
                      type="button"
                      key={h}
                      onClick={() => update('hours', h)}
                      className={`min-w-[84px] rounded-xl border px-4 py-2.5 text-sm font-semibold transition-all ${
                        active
                          ? 'border-transparent bg-gradient-to-r from-royal-600 to-sky-accent text-white shadow-neon'
                          : 'border-slate-200 dark:border-white/10 bg-white/60 dark:bg-white/5 hover:border-royal-400'
                      }`}
                    >
                      {h} {h > 1 ? 'hrs' : 'hr'}
                    </button>
                  )
                })}
              </div>
            </div>

            {/* Time slots */}
            <div>
              <div className="mb-3 flex flex-wrap items-center justify-between gap-2">
                <label className="flex items-center gap-2 text-sm font-medium">
                  <Clock className="h-4 w-4 text-royal-500" /> Available {form.hours}-hour slots
                </label>
                <div className="flex items-center gap-3 text-[11px] text-slate-500 dark:text-slate-400">
                  <span className="inline-flex items-center gap-1.5">
                    <span className="h-2.5 w-2.5 rounded bg-royal-500" /> Available
                  </span>
                  <span className="inline-flex items-center gap-1.5">
                    <span className="h-2.5 w-2.5 rounded bg-red-400" /> Booked
                  </span>
                  <span className="inline-flex items-center gap-1.5">
                    <span className="h-2.5 w-2.5 rounded bg-slate-400" /> Blocked
                  </span>
                </div>
              </div>

              {/* AM / PM filter — full-width segmented on phones (no overflow),
                  compact inline on larger screens. */}
              <div className="mb-3 grid grid-cols-3 gap-1 rounded-xl border border-slate-200 dark:border-white/10 bg-white/60 dark:bg-white/5 p-1 sm:inline-flex">
                {[
                  { key: 'all', label: 'All' },
                  { key: 'AM', label: 'Morning' },
                  { key: 'PM', label: 'Evening' },
                ].map((p) => (
                  <button
                    type="button"
                    key={p.key}
                    onClick={() => setPeriod(p.key)}
                    className={`rounded-lg px-2 py-2 text-center text-xs font-semibold transition-all sm:px-3.5 sm:py-1.5 ${
                      period === p.key
                        ? 'bg-gradient-to-r from-royal-600 to-sky-accent text-white shadow-neon'
                        : 'text-slate-500 dark:text-slate-400 hover:text-royal-600 dark:hover:text-sky-accent'
                    }`}
                  >
                    {p.label}
                  </button>
                ))}
              </div>

              <div className="grid grid-cols-2 gap-2.5 sm:grid-cols-2 md:grid-cols-3">
                {candidateStarts.map((slot) => {
                  const active = form.time === slot
                  const startIdx = TIME_SLOTS.indexOf(slot)
                  const isPast = isToday && 6 + startIdx <= currentHour
                  const backendAvailable = validStarts.includes(slot)
                  const rangeLabels = TIME_SLOTS.slice(startIdx, startIdx + form.hours)
                  const blockedLabel = rangeLabels.find((l) => blockedSlots[l])
                  const available = backendAvailable && !isPast
                  const isBlocked = !isPast && !backendAvailable && !!blockedLabel
                  const isBooked = !isPast && !backendAvailable && !isBlocked
                  const onSlotClick = () => {
                    if (available) {
                      update('time', slot)
                    } else if (isPast) {
                      toast.info('This time has already passed. Please pick a later slot.')
                    } else if (isBlocked) {
                      toast.info(`This slot is unavailable due to ${blockedSlots[blockedLabel]}.`)
                    } else {
                      toast.info('This slot is already booked. Please pick another.')
                    }
                  }
                  return (
                    <button
                      type="button"
                      key={slot}
                      aria-disabled={!available}
                      onClick={onSlotClick}
                      className={`min-h-[46px] rounded-xl border px-2 py-3 text-xs font-semibold transition-all ${
                        isPast
                          ? 'cursor-not-allowed border-slate-200 bg-slate-100/60 text-slate-400 line-through dark:border-white/10 dark:bg-white/5'
                          : isBooked
                            ? 'cursor-not-allowed border-red-300/60 bg-red-500/10 text-red-500/80 line-through dark:border-red-500/20'
                            : isBlocked
                              ? 'cursor-not-allowed border-slate-300/60 bg-slate-400/15 text-slate-400 dark:border-white/10'
                              : active
                                ? 'border-transparent bg-gradient-to-r from-royal-600 to-sky-accent text-white shadow-neon'
                                : 'border-slate-200 dark:border-white/10 bg-white/60 dark:bg-white/5 hover:border-royal-400 active:scale-[0.98]'
                      }`}
                    >
                      {slotRangeLabel(slot, form.hours)}
                    </button>
                  )
                })}
              </div>
              {availLoading && (
                <p className="mt-3 text-xs text-slate-500 dark:text-slate-400">Checking live availability…</p>
              )}
              {!availLoading && validStarts.length === 0 && (
                <p className="mt-3 text-xs text-amber-500">
                  No {form.hours}-hour slot is free on this day. Try fewer hours or another date.
                </p>
              )}
              {errors.time && (
                <p className="mt-2 flex items-center gap-1 text-xs text-red-500">
                  <AlertCircle className="h-3.5 w-3.5" /> {errors.time}
                </p>
              )}
            </div>

            {/* Inline submit for tablet/desktop; phones use the sticky bottom bar. */}
            <button
              type="submit"
              disabled={submitting}
              className="btn-neon hidden w-full text-base disabled:opacity-60 sm:flex"
            >
              <MessageCircle className="h-5 w-5" />
              {submitting ? 'Submitting…' : 'Confirm & Send on WhatsApp'}
            </button>
            <p className="text-xs text-center text-slate-500 dark:text-slate-400">
              No past dates · Max 7 days advance · One booking per slot
            </p>
          </form>

          {/* Summary */}
          <aside className="lg:col-span-2 space-y-5 lg:sticky lg:top-24 lg:self-start">
            <div className="glass rounded-3xl overflow-hidden">
              <img
                src={selectedTurf.gallery[0]}
                alt={selectedTurf.name}
                className="h-40 w-full object-cover"
              />
              <div className="p-6">
                <span className="chip mb-2">{selectedTurf.name}</span>
                <h3 className="font-display text-lg font-bold mb-4">Booking Summary</h3>
                <SummaryRow label="Date" value={form.date ? formatDate(form.date) : '—'} />
                <SummaryRow label="Duration" value={`${form.hours} hour${form.hours > 1 ? 's' : ''}`} />
                <SummaryRow label="Time" value={form.time ? slotRangeLabel(form.time, form.hours) : '—'} />
                <SummaryRow
                  label="Rate"
                  value={`₹${pricePerHour} / hr · ${weekend ? 'Weekend' : 'Weekday'}`}
                  last
                />
                <div className="flex items-center justify-between border-t border-slate-200/60 dark:border-white/10 mt-3 pt-4">
                  <span className="text-sm text-slate-500 dark:text-slate-400">Estimated total</span>
                  <span className="font-display text-2xl font-extrabold text-royal-600 dark:text-sky-accent">
                    ₹{totalPrice}
                  </span>
                </div>
                <ul className="space-y-1.5 pt-4 text-xs text-slate-500 dark:text-slate-400">
                  {(selectedTurf.highlights || []).map((f) => (
                    <li key={f} className="flex items-center gap-2">
                      <Check className="h-3.5 w-3.5 text-royal-500" /> {f}
                    </li>
                  ))}
                </ul>
              </div>
            </div>
          </aside>
        </div>

        {/* Spacer so the last content clears the sticky mobile action bar. */}
        <div className="h-24 sm:hidden" />
      </div>

      {/* Sticky mobile action bar — big, thumb-friendly confirm button. */}
      {!confirmed && (
        <div className="fixed inset-x-0 bottom-0 z-40 border-t border-slate-200/60 bg-white/90 py-3 pl-4 pr-20 pb-[calc(0.75rem+env(safe-area-inset-bottom))] backdrop-blur-xl dark:border-white/10 dark:bg-navy-950/90 sm:hidden">
          <div className="flex items-center gap-3">
            <div className="leading-tight">
              <p className="text-[11px] text-slate-500 dark:text-slate-400">Total</p>
              <p className="font-display text-xl font-extrabold text-royal-600 dark:text-sky-accent">
                ₹{totalPrice}
              </p>
            </div>
            <button
              type="button"
              onClick={handleSubmit}
              disabled={submitting}
              className="btn-neon flex-1 py-3.5 disabled:opacity-60"
            >
              <MessageCircle className="h-5 w-5" />
              {submitting ? 'Submitting…' : 'Confirm Booking'}
            </button>
          </div>
        </div>
      )}

      {/* Confirmation modal */}
      {confirmed && (
        <div className="fixed inset-0 z-[70] grid place-items-center p-4 bg-navy-950/70 backdrop-blur-sm animate-fadeIn">
          <div className="glass-strong relative w-full max-w-md rounded-3xl p-8 text-center animate-fadeUp">
            <button
              onClick={resetForm}
              className="absolute top-4 right-4 h-9 w-9 grid place-items-center rounded-full bg-white/70 dark:bg-white/10"
            >
              <X className="h-5 w-5" />
            </button>
            <div className="mx-auto mb-4 grid h-16 w-16 place-items-center rounded-full bg-green-500/15 text-green-500">
              <CheckCircle2 className="h-9 w-9" />
            </div>
            <h3 className="font-display text-2xl font-bold">Booking Requested!</h3>
            <p className="mt-2 text-slate-500 dark:text-slate-400 text-sm">
              Booking <span className="font-semibold text-royal-600 dark:text-sky-accent">{confirmed.booking.id}</span> is
              pending confirmation. We've opened WhatsApp with your details — send it to finalize.
            </p>
            <div className="mt-5 text-left glass rounded-2xl p-4 text-sm space-y-1">
              <p>
                <strong>{getTurfById(confirmed.booking.turfId)?.name}</strong>
              </p>
              <p>{formatDate(confirmed.booking.date)}</p>
              <p>
                {slotRangeLabel(confirmed.booking.time, confirmed.booking.hours)} ·{' '}
                {confirmed.booking.hours} hr{confirmed.booking.hours > 1 ? 's' : ''}
              </p>
              <p>₹{confirmed.booking.amount}</p>
            </div>
            <div className="mt-6 flex gap-3">
              <a
                href={confirmed.url}
                target="_blank"
                rel="noopener noreferrer"
                className="btn-neon flex-1"
              >
                <MessageCircle className="h-4 w-4" /> WhatsApp
              </a>
              <Link to="/dashboard" className="btn-outline flex-1">
                My Dashboard <ArrowRight className="h-4 w-4" />
              </Link>
            </div>
            <button
              onClick={resetForm}
              className="mt-4 text-sm text-slate-400 underline-offset-4 hover:underline"
            >
              Make another booking
            </button>
          </div>
        </div>
      )}
    </div>
  )
}

function Field({ label, error, icon: Icon, children }) {
  return (
    <div>
      <label className="block text-sm font-medium mb-1.5">{label}</label>
      <div className="relative">
        <Icon className="absolute left-3.5 top-1/2 -translate-y-1/2 h-5 w-5 text-royal-500 pointer-events-none" />
        {children}
      </div>
      {error && (
        <p className="mt-1.5 flex items-center gap-1 text-xs text-red-500">
          <AlertCircle className="h-3.5 w-3.5" /> {error}
        </p>
      )}
    </div>
  )
}

function SummaryRow({ label, value, last }) {
  return (
    <div
      className={`flex justify-between py-2 text-sm ${
        last ? '' : 'border-b border-slate-200/60 dark:border-white/5'
      }`}
    >
      <span className="text-slate-500 dark:text-slate-400">{label}</span>
      <span className="font-semibold text-right max-w-[60%] truncate">{value}</span>
    </div>
  )
}
