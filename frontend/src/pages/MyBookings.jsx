import { useCallback, useEffect, useRef, useState } from 'react'
import { Link } from 'react-router-dom'
import {
  CalendarDays,
  Clock,
  Trophy,
  IndianRupee,
  CheckCircle2,
  Hourglass,
  XCircle,
  Ban,
  RefreshCw,
  CalendarPlus,
} from 'lucide-react'
import SectionHeading from '../components/SectionHeading.jsx'
import { getMyBookings } from '../services/bookingService.js'
import { getTurfById, slotRangeLabel } from '../data/turfs'
import { formatDate } from '../lib/whatsapp.js'
import { useAuth } from '../context/AuthContext.jsx'
import { ApiError } from '../lib/api.js'

// Live tracking refresh cadence (ms). Polling keeps the customer's status in
// sync (Pending → Confirmed / Rejected / Cancelled) without a manual refresh.
const POLL_MS = 15000

const STATUS_STYLES = {
  Pending: { cls: 'bg-amber-500/15 text-amber-600 dark:text-amber-400', Icon: Hourglass, note: 'Awaiting confirmation' },
  Confirmed: { cls: 'bg-green-500/15 text-green-600 dark:text-green-400', Icon: CheckCircle2, note: 'Your slot is confirmed' },
  Rejected: { cls: 'bg-red-500/15 text-red-600 dark:text-red-400', Icon: XCircle, note: 'Declined by the arena' },
  Cancelled: { cls: 'bg-slate-500/15 text-slate-500 dark:text-slate-400', Icon: Ban, note: 'This booking was cancelled' },
}

const todayISO = () => new Date().toLocaleDateString('en-CA') // YYYY-MM-DD, local

const VIEW = {
  upcoming: {
    eyebrow: 'Live Tracking',
    title: 'My Bookings',
    subtitle: 'Track your upcoming slot requests in real time. Statuses update automatically.',
    empty: 'No upcoming bookings.',
    filter: (b) => b.date >= todayISO(),
  },
  history: {
    eyebrow: 'History',
    title: 'Booking History',
    subtitle: 'Your past bookings and their final status.',
    empty: 'No past bookings yet.',
    filter: (b) => b.date < todayISO(),
  },
  all: {
    eyebrow: 'Live Tracking',
    title: 'My Bookings',
    subtitle: 'Track your slot requests in real time. Statuses update automatically — no need to refresh.',
    empty: 'No bookings yet',
    filter: () => true,
  },
}

export default function MyBookings({ mode = 'all' }) {
  const view = VIEW[mode] || VIEW.all
  const { token } = useAuth()
  const [bookings, setBookings] = useState([])
  const [loading, setLoading] = useState(true)
  const [error, setError] = useState(null)
  const [updatedAt, setUpdatedAt] = useState(null)
  const activeRef = useRef(true)

  const load = useCallback(
    async (showSpinner) => {
      if (!token) return
      if (showSpinner) setLoading(true)
      try {
        const data = await getMyBookings(token)
        if (!activeRef.current) return
        setBookings(Array.isArray(data) ? data : [])
        setUpdatedAt(new Date())
        setError(null)
      } catch (err) {
        if (!activeRef.current) return
        setError(err instanceof ApiError ? err.message : 'Could not load your bookings.')
      } finally {
        if (activeRef.current && showSpinner) setLoading(false)
      }
    },
    [token],
  )

  useEffect(() => {
    activeRef.current = true
    load(true)

    const id = setInterval(() => {
      if (document.visibilityState === 'visible') load(false)
    }, POLL_MS)

    // Refresh immediately when the user returns to the tab (mobile app switch).
    const onVisible = () => {
      if (document.visibilityState === 'visible') load(false)
    }
    document.addEventListener('visibilitychange', onVisible)

    return () => {
      activeRef.current = false
      clearInterval(id)
      document.removeEventListener('visibilitychange', onVisible)
    }
  }, [load])

  const visible = bookings.filter(view.filter)

  return (
    <div className="pt-28 section-pad">
      <div className="container-max max-w-3xl">
        <SectionHeading
          eyebrow={view.eyebrow}
          title={view.title}
          subtitle={view.subtitle}
        />

        {/* Live status bar */}
        <div className="mb-6 flex flex-wrap items-center justify-between gap-3">
          <span className="inline-flex items-center gap-2 text-sm text-slate-500 dark:text-slate-400">
            {mode !== 'history' && (
              <span className="relative flex h-2.5 w-2.5">
                <span className="absolute inline-flex h-full w-full animate-ping rounded-full bg-green-500 opacity-60" />
                <span className="relative inline-flex h-2.5 w-2.5 rounded-full bg-green-500" />
              </span>
            )}
            {mode !== 'history' && 'Live'}
            {updatedAt && (
              <span className="text-slate-400">
                · updated {updatedAt.toLocaleTimeString('en-IN', { hour: '2-digit', minute: '2-digit', second: '2-digit' })}
              </span>
            )}
          </span>
          <button
            type="button"
            onClick={() => load(true)}
            className="inline-flex items-center gap-1.5 rounded-full border border-slate-200 px-3.5 py-1.5 text-sm font-medium text-royal-700 transition-colors hover:border-royal-400 dark:border-white/10 dark:text-sky-accent"
          >
            <RefreshCw className={`h-4 w-4 ${loading ? 'animate-spin' : ''}`} /> Refresh
          </button>
        </div>

        {error && (
          <div className="mb-6 rounded-2xl border border-red-300/60 bg-red-500/10 px-4 py-3 text-sm text-red-600 dark:text-red-400">
            {error}
          </div>
        )}

        {loading && visible.length === 0 ? (
          <div className="space-y-4">
            {[0, 1, 2].map((i) => (
              <div key={i} className="glass rounded-3xl h-32 animate-pulse" />
            ))}
          </div>
        ) : visible.length === 0 ? (
          <div className="glass-strong rounded-3xl p-10 text-center">
            <div className="mx-auto mb-4 grid h-16 w-16 place-items-center rounded-full bg-royal-500/15 text-royal-600 dark:text-sky-accent">
              <CalendarDays className="h-8 w-8" />
            </div>
            <h3 className="font-display text-xl font-bold">{view.empty}</h3>
            <p className="mt-2 text-sm text-slate-500 dark:text-slate-400">
              Reserve a turf and it will show up here with live status updates.
            </p>
            <Link to="/booking" className="btn-neon mt-6 inline-flex">
              <CalendarPlus className="h-5 w-5" /> Book a Slot
            </Link>
          </div>
        ) : (
          <ul className="space-y-4">
            {visible.map((b) => (
              <BookingCard key={b.id} booking={b} />
            ))}
          </ul>
        )}
      </div>
    </div>
  )
}

function BookingCard({ booking }) {
  const turf = getTurfById(booking.turfId)
  const style = STATUS_STYLES[booking.status] || STATUS_STYLES.Pending
  const { Icon } = style

  return (
    <li className="glass-strong rounded-3xl p-5 sm:p-6">
      <div className="flex items-start justify-between gap-3">
        <div className="min-w-0">
          <span className="chip mb-2">{turf?.name || booking.turfId}</span>
          <p className="font-mono text-xs font-bold text-royal-600 dark:text-sky-accent">
            #{booking.id}
          </p>
        </div>
        <span className={`inline-flex shrink-0 items-center gap-1.5 rounded-full px-3 py-1 text-xs font-semibold ${style.cls}`}>
          <Icon className="h-3.5 w-3.5" /> {booking.status}
        </span>
      </div>

      <div className="mt-4 grid grid-cols-2 gap-y-3 gap-x-4 text-sm sm:grid-cols-4">
        <Detail icon={CalendarDays} label="Date" value={booking.date ? formatDate(booking.date) : '—'} />
        <Detail
          icon={Clock}
          label="Time"
          value={booking.time ? slotRangeLabel(booking.time, booking.hours || 1) : '—'}
        />
        <Detail icon={Trophy} label="Duration" value={`${booking.hours} hr${booking.hours > 1 ? 's' : ''}`} />
        <Detail icon={IndianRupee} label="Amount" value={`₹${Number(booking.totalAmount || 0).toLocaleString('en-IN')}`} />
      </div>

      <p className="mt-4 border-t border-slate-200/60 pt-3 text-xs text-slate-500 dark:border-white/10 dark:text-slate-400">
        {style.note}
      </p>
    </li>
  )
}

function Detail({ icon: Icon, label, value }) {
  return (
    <div className="min-w-0">
      <p className="flex items-center gap-1 text-[11px] uppercase tracking-wider text-slate-400">
        <Icon className="h-3.5 w-3.5" /> {label}
      </p>
      <p className="mt-0.5 truncate font-semibold">{value}</p>
    </div>
  )
}
