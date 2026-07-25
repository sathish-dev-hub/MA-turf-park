import { useCallback, useEffect, useRef, useState } from 'react'
import { Link } from 'react-router-dom'
import {
  CalendarDays,
  Clock,
  Timer,
  IndianRupee,
  CheckCircle2,
  Hourglass,
  XCircle,
  Ban,
  CalendarPlus,
  Eye,
  MessageSquareWarning,
} from 'lucide-react'
import SectionHeading from '../components/SectionHeading.jsx'
import Modal from '../components/Modal.jsx'
import Badge from '../components/ui/Badge.jsx'
import { getMyBookings, cancelMyBooking } from '../services/bookingService.js'
import { getTurfById, slotRangeLabel, TIME_SLOTS } from '../data/turfs'
import { formatDate } from '../lib/whatsapp.js'
import { useAuth } from '../context/AuthContext.jsx'
import { useToast } from '../context/ToastContext.jsx'
import { ApiError } from '../lib/api.js'

const POLL_MS = 20000
const CANCEL_MIN_HOURS = 2
const todayISO = () => new Date().toLocaleDateString('en-CA')

const STATUS = {
  Pending: { tone: 'amber', Icon: Hourglass, note: 'Awaiting confirmation' },
  Confirmed: { tone: 'green', Icon: CheckCircle2, note: 'Your slot is confirmed' },
  Rejected: { tone: 'orange', Icon: Ban, note: 'Declined by the arena' },
  Cancelled: { tone: 'slate', Icon: XCircle, note: 'This booking was cancelled' },
}

// Local start time of a booking, from its date + slot start label.
function startDate(booking) {
  const idx = TIME_SLOTS.indexOf(booking.time)
  const d = new Date(`${booking.date}T00:00:00`)
  if (idx >= 0) d.setHours(6 + idx, 0, 0, 0)
  return d
}

function canCancel(booking) {
  if (booking.status !== 'Pending' && booking.status !== 'Confirmed') return false
  const cutoff = new Date(Date.now() + CANCEL_MIN_HOURS * 60 * 60 * 1000)
  return startDate(booking) > cutoff
}

export default function MyBookings({ mode = 'all' }) {
  const { token } = useAuth()
  const toast = useToast()
  const [bookings, setBookings] = useState([])
  const [loading, setLoading] = useState(true)
  const [error, setError] = useState(null)
  const [details, setDetails] = useState(null)
  const [cancelTarget, setCancelTarget] = useState(null)
  const [cancelling, setCancelling] = useState(false)
  const activeRef = useRef(true)

  const load = useCallback(
    async (showSpinner) => {
      if (!token) return
      if (showSpinner) setLoading(true)
      try {
        const data = await getMyBookings(token)
        if (!activeRef.current) return
        setBookings(Array.isArray(data) ? data : [])
        setError(null)
      } catch (err) {
        if (activeRef.current) setError(err instanceof ApiError ? err.message : 'Could not load your bookings.')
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
    return () => {
      activeRef.current = false
      clearInterval(id)
    }
  }, [load])

  const confirmCancel = async () => {
    if (!cancelTarget) return
    setCancelling(true)
    try {
      await cancelMyBooking(token, cancelTarget.id)
      toast.success('Booking cancelled')
      setCancelTarget(null)
      load(false)
    } catch (err) {
      toast.error(err instanceof ApiError ? err.message : 'Could not cancel booking')
    } finally {
      setCancelling(false)
    }
  }

  const isUpcoming = (b) => b.date >= todayISO() && (b.status === 'Pending' || b.status === 'Confirmed')
  const upcoming = bookings.filter(isUpcoming)
  const history = bookings.filter((b) => !isUpcoming(b))
  const showUpcoming = mode !== 'history'

  return (
    <div className="pt-28 section-pad">
      <div className="container-max max-w-4xl">
        <SectionHeading
          eyebrow="My Bookings"
          title={mode === 'history' ? 'Booking History' : 'My Bookings'}
          subtitle="View your turf bookings and their status. Cancel anytime up to 2 hours before your slot."
        />

        {error && (
          <div className="mb-6 rounded-2xl border border-red-300/60 bg-red-500/10 px-4 py-3 text-sm text-red-600 dark:text-red-400">
            {error}
          </div>
        )}

        {loading && bookings.length === 0 ? (
          <div className="space-y-4">
            {[0, 1, 2].map((i) => (
              <div key={i} className="glass h-40 animate-pulse rounded-3xl" />
            ))}
          </div>
        ) : bookings.length === 0 ? (
          <EmptyState />
        ) : (
          <div className="space-y-10">
            {showUpcoming && (
              <Section title="Upcoming Bookings" count={upcoming.length} empty="No upcoming bookings.">
                {upcoming.map((b) => (
                  <BookingCard key={b.id} booking={b} onView={setDetails} onCancel={setCancelTarget} />
                ))}
              </Section>
            )}
            <Section title="Booking History" count={history.length} empty="No past bookings yet.">
              {history.map((b) => (
                <BookingCard key={b.id} booking={b} onView={setDetails} onCancel={setCancelTarget} />
              ))}
            </Section>
          </div>
        )}
      </div>

      {/* View details */}
      <Modal open={!!details} onClose={() => setDetails(null)} title="Booking Details">
        {details && <DetailsBody booking={details} />}
      </Modal>

      {/* Cancel confirmation */}
      <Modal
        open={!!cancelTarget}
        onClose={() => setCancelTarget(null)}
        title="Cancel this booking?"
        subtitle="This can't be undone. The slot will be released for others."
        footer={
          <>
            <button type="button" onClick={() => setCancelTarget(null)} className="btn-outline py-2.5 px-6 text-sm">
              Keep Booking
            </button>
            <button type="button" onClick={confirmCancel} disabled={cancelling} className="btn-neon py-2.5 px-6 text-sm disabled:opacity-60">
              {cancelling ? 'Cancelling...' : 'Yes, Cancel'}
            </button>
          </>
        }
      >
        {cancelTarget && (
          <p className="text-sm text-slate-600 dark:text-slate-300">
            <strong>{getTurfById(cancelTarget.turfId)?.name || cancelTarget.turfId}</strong> on{' '}
            {formatDate(cancelTarget.date)} at {slotRangeLabel(cancelTarget.time, cancelTarget.hours)}.
          </p>
        )}
      </Modal>
    </div>
  )
}

function Section({ title, count, empty, children }) {
  return (
    <div>
      <h3 className="mb-4 font-display text-xl font-bold">
        {title} <span className="text-sm font-medium text-slate-400">({count})</span>
      </h3>
      {count === 0 ? (
        <p className="glass rounded-2xl px-4 py-6 text-center text-sm text-slate-400">{empty}</p>
      ) : (
        <div className="grid gap-4 sm:grid-cols-2">{children}</div>
      )}
    </div>
  )
}

function BookingCard({ booking, onView, onCancel }) {
  const turf = getTurfById(booking.turfId)
  const style = STATUS[booking.status] || STATUS.Pending
  const cancellable = canCancel(booking)

  return (
    <div className="glass-strong flex flex-col rounded-3xl p-5 sm:p-6">
      <div className="flex items-start justify-between gap-3">
        <span className="chip">{turf?.name || booking.turfId}</span>
        <Badge tone={style.tone} icon={style.Icon}>
          {booking.status}
        </Badge>
      </div>

      <div className="mt-4 grid grid-cols-2 gap-y-3 gap-x-4 text-sm">
        <Detail icon={CalendarDays} label="Date" value={booking.date ? formatDate(booking.date) : '\u2014'} />
        <Detail icon={Clock} label="Time" value={booking.time ? slotRangeLabel(booking.time, booking.hours || 1) : '\u2014'} />
        <Detail icon={Timer} label="Duration" value={`${booking.hours} hr${booking.hours > 1 ? 's' : ''}`} />
        <Detail icon={IndianRupee} label="Amount" value={`\u20B9${Number(booking.totalAmount || 0).toLocaleString('en-IN')}`} />
      </div>

      <p className="mt-4 text-xs text-slate-400">Booking ID: <span className="font-semibold text-royal-600 dark:text-sky-accent">{booking.id}</span></p>

      {booking.status === 'Rejected' && booking.adminComment && (
        <div className="mt-3 flex items-start gap-2 rounded-2xl border border-orange-300/50 bg-orange-500/10 p-3 text-xs text-orange-600 dark:text-orange-400">
          <MessageSquareWarning className="mt-0.5 h-4 w-4 shrink-0" />
          <span>{booking.adminComment}</span>
        </div>
      )}

      <div className="mt-5 flex items-center gap-2.5">
        <button
          onClick={() => onView(booking)}
          className="inline-flex flex-1 items-center justify-center gap-1.5 rounded-xl border border-slate-200 px-3 py-2.5 text-sm font-semibold text-slate-600 transition-all hover:border-royal-400 hover:text-royal-600 dark:border-white/10 dark:text-slate-300 dark:hover:text-sky-accent"
        >
          <Eye className="h-4 w-4" /> View Details
        </button>
        {cancellable && (
          <button
            onClick={() => onCancel(booking)}
            className="inline-flex items-center justify-center gap-1.5 rounded-xl border border-red-300/60 px-3 py-2.5 text-sm font-semibold text-red-600 transition-all hover:bg-red-500/10 dark:border-red-500/30 dark:text-red-400"
          >
            <XCircle className="h-4 w-4" /> Cancel
          </button>
        )}
      </div>
    </div>
  )
}

function DetailsBody({ booking }) {
  const turf = getTurfById(booking.turfId)
  const style = STATUS[booking.status] || STATUS.Pending
  return (
    <div className="space-y-4">
      <div className="flex items-center justify-between">
        <span className="chip">{turf?.name || booking.turfId}</span>
        <Badge tone={style.tone} icon={style.Icon}>
          {booking.status}
        </Badge>
      </div>
      <div className="glass rounded-2xl p-4 text-sm">
        <Row label="Booking ID" value={booking.id} />
        <Row label="Turf" value={turf?.name || booking.turfId} />
        <Row label="Date" value={formatDate(booking.date)} />
        <Row label="Time" value={slotRangeLabel(booking.time, booking.hours)} />
        <Row label="Duration" value={`${booking.hours} hour${booking.hours > 1 ? 's' : ''}`} />
        <Row label="Amount" value={`\u20B9${Number(booking.totalAmount || 0).toLocaleString('en-IN')}`} last />
      </div>
      <p className="text-center text-xs text-slate-500 dark:text-slate-400">{style.note}</p>
      {booking.status === 'Rejected' && booking.adminComment && (
        <div className="rounded-2xl border border-orange-300/50 bg-orange-500/10 p-3 text-sm text-orange-600 dark:text-orange-400">
          <p className="mb-1 font-semibold">Reason from the arena</p>
          {booking.adminComment}
        </div>
      )}
    </div>
  )
}

function Row({ label, value, last }) {
  return (
    <div className={`flex justify-between gap-4 py-2 ${last ? '' : 'border-b border-slate-200/60 dark:border-white/5'}`}>
      <span className="text-slate-500 dark:text-slate-400">{label}</span>
      <span className="text-right font-semibold">{value}</span>
    </div>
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

function EmptyState() {
  return (
    <div className="glass-strong rounded-3xl p-10 text-center">
      <div className="mx-auto mb-4 grid h-16 w-16 place-items-center rounded-full bg-royal-500/15 text-royal-600 dark:text-sky-accent">
        <CalendarDays className="h-8 w-8" />
      </div>
      <h3 className="font-display text-xl font-bold">No bookings yet</h3>
      <p className="mt-2 text-sm text-slate-500 dark:text-slate-400">Reserve a turf and it will show up here.</p>
      <Link to="/booking" className="btn-neon mt-6 inline-flex">
        <CalendarPlus className="h-5 w-5" /> Book a Slot
      </Link>
    </div>
  )
}
