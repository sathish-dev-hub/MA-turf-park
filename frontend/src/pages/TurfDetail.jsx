import { useEffect, useState } from 'react'
import { Link, useParams } from 'react-router-dom'
import {
  Star,
  Users,
  Ruler,
  Layers,
  Clock,
  ArrowLeft,
  CalendarCheck,
  Check,
  ChevronRight,
} from 'lucide-react'
import {
  getTurfBySlug,
  turfs,
  TIME_SLOTS,
  slotLabel,
  PRICE_WEEKDAY,
  PRICE_WEEKEND,
} from '../data/turfs'
import { useBookings } from '../context/BookingContext.jsx'
import Reveal from '../components/Reveal.jsx'
import NotFound from './NotFound.jsx'

const todayISO = () => new Date().toISOString().slice(0, 10)

export default function TurfDetail() {
  const { slug } = useParams()
  const turf = getTurfBySlug(slug)
  const { fetchAvailability } = useBookings()
  const [activeImg, setActiveImg] = useState(0)
  const [selectedSlot, setSelectedSlot] = useState(null)
  const [bookedSlots, setBookedSlots] = useState([])

  const today = todayISO()
  useEffect(() => {
    if (!turf) return undefined
    let active = true
    fetchAvailability(turf.slug, today)
      .then((data) => {
        if (active) setBookedSlots(data?.bookedSlots || [])
      })
      .catch(() => {
        if (active) setBookedSlots([])
      })
    return () => {
      active = false
    }
  }, [fetchAvailability, turf, today])

  const otherTurfs = turfs.filter((t) => t.id !== turf?.id)

  if (!turf) return <NotFound />

  const bookingHref = `/booking?turf=${turf.id}${
    selectedSlot ? `&time=${encodeURIComponent(selectedSlot)}` : ''
  }`

  return (
    <div className="pt-28 section-pad">
      <div className="container-max">
        <Link to="/#turfs" className="inline-flex items-center gap-2 text-sm text-slate-500 dark:text-slate-400 hover:text-royal-600 dark:hover:text-sky-accent">
          <ArrowLeft className="h-4 w-4" /> Back to all turfs
        </Link>

        <section className="mt-6 grid gap-10 lg:grid-cols-[1.2fr_1fr]">
          {/* Gallery */}
          <Reveal>
            <div>
              <div className="relative aspect-[16/10] overflow-hidden rounded-3xl glass">
                <img
                  src={turf.gallery[activeImg]}
                  alt={turf.name}
                  className="h-full w-full object-cover transition-all duration-500"
                />
                <span className="absolute left-4 top-4 chip">{turf.sport}</span>
              </div>
              <div className="mt-4 grid grid-cols-4 gap-3">
                {turf.gallery.map((img, i) => (
                  <button
                    key={img}
                    onClick={() => setActiveImg(i)}
                    className={`relative aspect-[4/3] overflow-hidden rounded-xl border-2 transition ${
                      activeImg === i ? 'border-royal-500' : 'border-slate-200 dark:border-white/10 opacity-70 hover:opacity-100'
                    }`}
                  >
                    <img src={img} alt={`${turf.name} ${i + 1}`} loading="lazy" className="h-full w-full object-cover" />
                  </button>
                ))}
              </div>
            </div>
          </Reveal>

          {/* Info */}
          <Reveal delay={120}>
            <div className="glass rounded-3xl p-6 sm:p-7">
              <div className="flex items-center justify-between gap-3">
                <span className="chip">{turf.tagline}</span>
                <span className="inline-flex items-center gap-1 text-sm font-semibold">
                  <Star className="h-4 w-4 fill-yellow-400 text-yellow-400" /> {turf.rating}
                  <span className="font-normal text-slate-400">({turf.reviews})</span>
                </span>
              </div>

              <h1 className="mt-4 font-display text-3xl font-extrabold sm:text-4xl">{turf.name}</h1>
              <p className="mt-3 text-sm leading-relaxed text-slate-500 dark:text-slate-400">{turf.description}</p>

              <div className="mt-6 grid grid-cols-2 gap-3 text-sm">
                <Spec icon={Users} label="Capacity" value={turf.capacity} />
                <Spec icon={Ruler} label="Pitch size" value={turf.size} />
                <Spec icon={Layers} label="Surface" value={turf.surface} />
                <Spec icon={Clock} label="Timing" value="6 AM – 10 PM" />
              </div>

              <div className="mt-6 flex flex-wrap gap-2">
                {turf.highlights.map((h) => (
                  <span key={h} className="chip">
                    <Check className="h-3.5 w-3.5 text-royal-500" /> {h}
                  </span>
                ))}
              </div>

              <div className="mt-7 flex items-end justify-between border-t border-slate-200/60 dark:border-white/10 pt-5">
                <div>
                  <p className="text-[11px] uppercase tracking-wider text-slate-400">Price (per hour)</p>
                  <p className="font-display text-3xl font-extrabold text-royal-600 dark:text-sky-accent">
                    ₹{PRICE_WEEKDAY}
                    <span className="text-base font-medium text-slate-500 dark:text-slate-400"> weekday</span>
                  </p>
                  <p className="mt-0.5 text-sm font-semibold text-royal-600 dark:text-sky-accent">
                    ₹{PRICE_WEEKEND} <span className="font-medium text-slate-500 dark:text-slate-400">on weekends</span>
                  </p>
                </div>
                <Link to={bookingHref} className="btn-neon">
                  <CalendarCheck className="h-5 w-5" /> Book Now
                </Link>
              </div>
            </div>
          </Reveal>
        </section>

        {/* Slots */}
        <section className="mt-14">
          <Reveal>
            <div className="glass rounded-3xl p-6 sm:p-8">
              <div className="flex flex-wrap items-center justify-between gap-3">
                <div>
                  <h2 className="font-display text-2xl font-bold">Available Slots</h2>
                  <p className="mt-1 text-sm text-slate-500 dark:text-slate-400">Tap a slot to select, then continue to booking. (Today)</p>
                </div>
                <div className="flex items-center gap-4 text-xs text-slate-500 dark:text-slate-400">
                  <span className="inline-flex items-center gap-1.5"><span className="h-3 w-3 rounded bg-royal-500" /> Available</span>
                  <span className="inline-flex items-center gap-1.5"><span className="h-3 w-3 rounded border border-slate-300 dark:border-white/20" /> Booked</span>
                </div>
              </div>

              <div className="mt-6 grid grid-cols-2 gap-2.5 sm:grid-cols-3 md:grid-cols-4">
                {TIME_SLOTS.map((slot) => {
                  const isBooked = bookedSlots.includes(slot)
                  const isSelected = selectedSlot === slot
                  return (
                    <button
                      key={slot}
                      disabled={isBooked}
                      onClick={() => setSelectedSlot(isSelected ? null : slot)}
                      className={`rounded-xl border px-2 py-2.5 text-xs font-semibold transition-all ${
                        isBooked
                          ? 'cursor-not-allowed border-slate-200 dark:border-white/10 bg-slate-100/60 dark:bg-white/5 text-slate-400 line-through'
                          : isSelected
                            ? 'border-transparent bg-gradient-to-r from-royal-600 to-sky-accent text-white shadow-neon'
                            : 'border-slate-200 dark:border-white/10 bg-white/60 dark:bg-white/5 hover:border-royal-400'
                      }`}
                    >
                      {slotLabel(slot)}
                    </button>
                  )
                })}
              </div>

              <div className="mt-6 flex flex-wrap items-center justify-between gap-3 border-t border-slate-200/60 dark:border-white/10 pt-5">
                <p className="text-sm text-slate-500 dark:text-slate-400">
                  {selectedSlot ? (
                    <>Selected: <span className="font-semibold text-royal-600 dark:text-sky-accent">{slotLabel(selectedSlot)}</span></>
                  ) : (
                    'No slot selected yet.'
                  )}
                </p>
                <Link to={bookingHref} className="btn-neon">
                  Continue to Booking <ChevronRight className="h-4 w-4" />
                </Link>
              </div>
            </div>
          </Reveal>
        </section>

        {/* Other turfs */}
        <section className="mt-16">
          <h2 className="font-display text-2xl font-bold">Other arenas</h2>
          <div className="mt-6 grid gap-6 sm:grid-cols-2">
            {otherTurfs.map((t) => (
              <Link
                key={t.id}
                to={`/turf/${t.slug}`}
                className="group flex items-center gap-4 overflow-hidden glass rounded-2xl p-3 transition hover:-translate-y-0.5 hover:shadow-neon"
              >
                <img src={t.gallery[0]} alt={t.name} className="h-24 w-32 shrink-0 rounded-xl object-cover" />
                <div className="min-w-0">
                  <span className="chip mb-1">{t.sport}</span>
                  <h3 className="font-display text-lg font-bold">{t.name}</h3>
                  <p className="text-sm text-slate-500 dark:text-slate-400">₹{t.price}/hour</p>
                </div>
                <ChevronRight className="ml-auto h-5 w-5 shrink-0 text-slate-400 transition group-hover:translate-x-1 group-hover:text-royal-500" />
              </Link>
            ))}
          </div>
        </section>
      </div>
    </div>
  )
}

function Spec({ icon: Icon, label, value }) {
  return (
    <div className="flex items-center gap-3 rounded-xl border border-slate-200 dark:border-white/10 bg-white/60 dark:bg-white/5 p-3">
      <span className="grid h-9 w-9 shrink-0 place-items-center rounded-lg bg-gradient-to-br from-royal-600 to-sky-accent text-white">
        <Icon className="h-4 w-4" />
      </span>
      <div className="min-w-0">
        <p className="text-[10px] uppercase tracking-wider text-slate-400">{label}</p>
        <p className="truncate text-sm font-medium">{value}</p>
      </div>
    </div>
  )
}
