import { useCallback, useEffect, useMemo, useRef, useState } from 'react'
import { Link, useNavigate } from 'react-router-dom'
import {
  BadgeCheck,
  ShieldAlert,
  Phone,
  CalendarDays,
  Clock,
  Timer,
  XCircle,
  CheckCircle2,
  Hourglass,
  Ban,
  CalendarClock,
  CalendarPlus,
  UserCog,
  KeyRound,
  LogOut,
  ListChecks,
} from 'lucide-react'
import SectionHeading from '../components/SectionHeading.jsx'
import { getMyBookings, cancelMyBooking } from '../services/bookingService.js'
import { getTurfById, slotRangeLabel, TIME_SLOTS } from '../data/turfs'
import { formatDate } from '../lib/whatsapp.js'
import { useAuth } from '../context/AuthContext.jsx'
import { useToast } from '../context/ToastContext.jsx'
import { ApiError } from '../lib/api.js'

const POLL_MS = 15000
const CANCEL_LEAD_MS = 2 * 60 * 60 * 1000 // 2 hours

const todayISO = () => new Date().toLocaleDateString('en-CA') // YYYY-MM-DD, local

// Real slot start (local) = 06:00 + slot index hours on the booking date.
const slotStartMs = (booking) => {
  const idx = TIME_SLOTS.indexOf(booking.time)
  const d = new Date(`${booking.date}T00:00:00`)
  d.setHours(6 + (idx < 0 ? 0 : idx), 0, 0, 0)
  return d.getTime()
}

export default function Dashboard() {
  const { user, token, logout } = useAuth()
  const toast = useToast()
  const navigate = useNavigate()

  const [bookings, setBookings] = useState([])
  const [loading, setLoading] = useState(true)
  const [cancellingId, setCancellingId] = useState(null)
  const activeRef = useRef(true)

  const load = useCallback(
    async (showSpinner) => {
      if (!token) return
      if (showSpinner) setLoading(true)
      try {
        const data = await getMyBookings(token)
        if (activeRef.current) setBookings(Array.isArray(data) ? data : [])
      } catch {
        /* keep last-known data on transient poll errors */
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
    const onVisible = () => document.visibilityState === 'visible' && load(false)
    document.addEventListener('visibilitychange', onVisible)
    return () => {
      activeRef.current = false
      clearInterval(id)
      document.removeEventListener('visibilitychange', onVisible)
    }
  }, [load])

  const stats = useMemo(() => {
    const today = todayISO()
    const total = bookings.length
    const upcoming = bookings.filter(
      (b) => b.date >= today && (b.status === 'Pending' || b.status === 'Confirmed'),
    ).length
    const hours = bookings
      .filter((b) => b.status === 'Confirmed')
      .reduce((sum, b) => sum + (b.hours || 0), 0)
    const cancelled = bookings.filter((b) => b.status === 'Cancelled').length
    return { total, upcoming, hours, cancelled }
  }, [bookings])

  const recent = useMemo(() => bookings.slice(0, 5), [bookings])

  const nextConfirmed = useMemo(() => {
    const today = todayISO()
    return bookings
      .filter((b) => b.status === 'Confirmed' && b.date >= today)
      .sort((a, b) => slotStartMs(a) - slotStartMs(b))[0]
  }, [bookings])

  const handleCancel = async (booking) => {
    setCancellingId(booking.id)
    try {
      await cancelMyBooking(token, booking.id)
      toast.success('Booking cancelled.')
      await load(false)
    } catch (err) {
      toast.error(err instanceof ApiError ? err.message : 'Could not cancel booking.')
    } finally {
      setCancellingId(null)
    }
  }

  const handleLogout = () => {
    logout()
    toast.success('You have been logged out.')
    navigate('/', { replace: true })
  }

  if (!user) return null

  const memberSince = user.memberSince
    ? new Date(user.memberSince).toLocaleDateString('en-IN', { month: 'short', year: 'numeric' })
    : '—'

  const statCards = [
    { label: 'Total Bookings', value: stats.total, Icon: ListChecks, tint: 'from-royal-600 to-sky-accent' },
    { label: 'Upcoming', value: stats.upcoming, Icon: CalendarClock, tint: 'from-emerald-500 to-teal-400' },
    { label: 'Hours Played', value: stats.hours, Icon: Timer, tint: 'from-amber-500 to-orange-400' },
    { label: 'Cancelled', value: stats.cancelled, Icon: Ban, tint: 'from-rose-500 to-red-400' },
  ]

  const actions = [
    { label: 'Book New Slot', to: '/booking', Icon: CalendarPlus, primary: true },
    { label: 'My Bookings', to: '/my-bookings', Icon: CalendarClock },
    { label: 'Edit Profile', to: '/profile', Icon: UserCog },
    { label: 'Change Password', to: '/forgot-password', Icon: KeyRound },
  ]

  return (
    <div className="pt-28 section-pad">
      <div className="container-max max-w-2xl">
        <SectionHeading
          eyebrow="My Account"
          title={`Hi, ${(user.fullName || 'Player').split(' ')[0]} 👋`}
          subtitle="Your turf dashboard — bookings, stats and quick actions."
        />

        {/* 1. Welcome card */}
        <div className="glass-strong rounded-3xl p-6 sm:p-7">
          <div className="flex items-center gap-4">
            <span className="grid h-16 w-16 shrink-0 place-items-center rounded-2xl bg-gradient-to-br from-royal-600 to-sky-accent text-white font-display text-2xl font-extrabold shadow-neon">
              {(user.fullName || 'U').charAt(0).toUpperCase()}
            </span>
            <div className="min-w-0">
              <h3 className="font-display text-xl font-bold truncate">{user.fullName}</h3>
              <p className="flex items-center gap-1.5 text-sm text-slate-500 dark:text-slate-400">
                <Phone className="h-3.5 w-3.5" /> {user.mobileNumber}
              </p>
            </div>
          </div>
          <div className="mt-5 flex flex-wrap items-center gap-2">
            <span
              className={`inline-flex items-center gap-1.5 rounded-full px-3 py-1 text-xs font-medium ${
                user.mobileVerified
                  ? 'bg-green-500/15 text-green-600 dark:text-green-400'
                  : 'bg-amber-500/15 text-amber-600 dark:text-amber-400'
              }`}
            >
              {user.mobileVerified ? (
                <><BadgeCheck className="h-3.5 w-3.5" /> Mobile Verified</>
              ) : (
                <><ShieldAlert className="h-3.5 w-3.5" /> Not Verified</>
              )}
            </span>
            <span className="inline-flex items-center gap-1.5 rounded-full bg-slate-500/10 px-3 py-1 text-xs font-medium text-slate-500 dark:text-slate-400">
              <CalendarDays className="h-3.5 w-3.5" /> Member since {memberSince}
            </span>
          </div>
        </div>

        {/* 2. Quick stats */}
        <div className="mt-6 grid grid-cols-2 gap-3 sm:grid-cols-4">
          {statCards.map((c) => (
            <div key={c.label} className="glass rounded-2xl p-4">
              <span className={`grid h-10 w-10 place-items-center rounded-xl bg-gradient-to-br ${c.tint} text-white`}>
                <c.Icon className="h-5 w-5" />
              </span>
              <p className="mt-3 font-display text-2xl font-extrabold leading-none">{c.value}</p>
              <p className="mt-1 text-xs text-slate-500 dark:text-slate-400">{c.label}</p>
            </div>
          ))}
        </div>

        {/* 4. Upcoming booking card */}
        <div className="mt-6">
          <h4 className="mb-3 font-display text-lg font-bold">Next Confirmed Booking</h4>
          {nextConfirmed ? (
            <UpcomingCard
              booking={nextConfirmed}
              onCancel={handleCancel}
              cancelling={cancellingId === nextConfirmed.id}
            />
          ) : (
            <div className="glass rounded-2xl p-5 text-sm text-slate-500 dark:text-slate-400">
              No confirmed bookings coming up.{' '}
              <Link to="/booking" className="font-semibold text-royal-600 dark:text-sky-accent">
                Book a slot →
              </Link>
            </div>
          )}
        </div>

        {/* 3. Recent bookings */}
        <div className="mt-6">
          <div className="mb-3 flex items-center justify-between">
            <h4 className="font-display text-lg font-bold">Recent Bookings</h4>
            <Link to="/my-bookings" className="text-sm font-semibold text-royal-600 dark:text-sky-accent">
              View all
            </Link>
          </div>
          {loading && recent.length === 0 ? (
            <div className="space-y-3">
              {[0, 1, 2].map((i) => <div key={i} className="glass rounded-2xl h-16 animate-pulse" />)}
            </div>
          ) : recent.length === 0 ? (
            <div className="glass rounded-2xl p-5 text-sm text-slate-500 dark:text-slate-400">
              You have no bookings yet.
            </div>
          ) : (
            <ul className="space-y-3">
              {recent.map((b) => <RecentRow key={b.id} booking={b} />)}
            </ul>
          )}
        </div>

        {/* 5. Quick actions */}
        <div className="mt-8">
          <h4 className="mb-3 font-display text-lg font-bold">Quick Actions</h4>
          <div className="grid grid-cols-1 gap-3 sm:grid-cols-2">
            {actions.map((a) => (
              <Link
                key={a.label}
                to={a.to}
                className={
                  a.primary
                    ? 'btn-neon w-full justify-start text-base'
                    : 'flex items-center gap-3 rounded-2xl border border-slate-200 bg-white/60 px-4 py-4 font-semibold transition-all hover:border-royal-400 active:scale-[0.99] dark:border-white/10 dark:bg-white/5'
                }
              >
                <a.Icon className="h-5 w-5" /> {a.label}
              </Link>
            ))}
            <button
              onClick={handleLogout}
              className="flex items-center gap-3 rounded-2xl border border-red-300/60 bg-red-500/10 px-4 py-4 font-semibold text-red-600 transition-all hover:border-red-400 active:scale-[0.99] dark:text-red-400 sm:col-span-2"
            >
              <LogOut className="h-5 w-5" /> Logout
            </button>
          </div>
        </div>
      </div>
    </div>
  )
}

const STATUS_STYLES = {
  Pending: { cls: 'bg-amber-500/15 text-amber-600 dark:text-amber-400', Icon: Hourglass },
  Confirmed: { cls: 'bg-green-500/15 text-green-600 dark:text-green-400', Icon: CheckCircle2 },
  Rejected: { cls: 'bg-orange-500/15 text-orange-600 dark:text-orange-400', Icon: Ban },
  Cancelled: { cls: 'bg-slate-500/15 text-slate-500 dark:text-slate-400', Icon: XCircle },
}

function StatusBadge({ status }) {
  const s = STATUS_STYLES[status] || STATUS_STYLES.Pending
  const { Icon } = s
  return (
    <span className={`inline-flex shrink-0 items-center gap-1 rounded-full px-2.5 py-1 text-xs font-semibold ${s.cls}`}>
      <Icon className="h-3.5 w-3.5" /> {status}
    </span>
  )
}

function UpcomingCard({ booking, onCancel, cancelling }) {
  const turf = getTurfById(booking.turfId)
  const canCancel = slotStartMs(booking) - Date.now() > CANCEL_LEAD_MS

  return (
    <div className="glass-strong rounded-3xl p-5 sm:p-6">
      <div className="flex items-start justify-between gap-3">
        <span className="chip">{turf?.name || booking.turfId}</span>
        <StatusBadge status={booking.status} />
      </div>
      <div className="mt-4 grid grid-cols-2 gap-y-3 gap-x-4 text-sm">
        <Detail icon={CalendarDays} label="Date" value={formatDate(booking.date)} />
        <Detail icon={Clock} label="Time" value={slotRangeLabel(booking.time, booking.hours || 1)} />
      </div>
      <div className="mt-5">
        {canCancel ? (
          <button
            onClick={() => onCancel(booking)}
            disabled={cancelling}
            className="btn-outline w-full text-red-600 disabled:opacity-60 dark:text-red-400"
          >
            <XCircle className="h-5 w-5" /> {cancelling ? 'Cancelling…' : 'Cancel Booking'}
          </button>
        ) : (
          <p className="rounded-xl bg-slate-500/10 px-4 py-3 text-center text-xs text-slate-500 dark:text-slate-400">
            Cancellation closed — less than 2 hours to start time.
          </p>
        )}
      </div>
    </div>
  )
}

function RecentRow({ booking }) {
  const turf = getTurfById(booking.turfId)
  return (
    <li className="glass flex items-center justify-between gap-3 rounded-2xl p-4">
      <div className="min-w-0">
        <p className="truncate font-semibold">{turf?.name || booking.turfId}</p>
        <p className="mt-0.5 flex items-center gap-2 text-xs text-slate-500 dark:text-slate-400">
          <span className="inline-flex items-center gap-1">
            <CalendarDays className="h-3.5 w-3.5" /> {formatDate(booking.date)}
          </span>
          <span className="inline-flex items-center gap-1">
            <Clock className="h-3.5 w-3.5" /> {slotRangeLabel(booking.time, booking.hours || 1)}
          </span>
        </p>
      </div>
      <StatusBadge status={booking.status} />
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
